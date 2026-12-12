import com.android.build.api.variant.BuildConfigField
import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.Base64

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

private val dotenvKeyPattern = Regex("[A-Za-z_][A-Za-z0-9_]*")

private fun readDotEnv(file: File): Map<String, String> {
    if (!file.isFile) return emptyMap()

    val values = linkedMapOf<String, String>()
    file.useLines { lines ->
        lines.forEachIndexed { index, rawLine ->
            val line = rawLine.removePrefix("\uFEFF").trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed

            val assignment = line.removePrefix("export ").trim()
            val separator = assignment.indexOf('=')
            require(separator > 0) {
                "${file.name}:${index + 1} must use KEY=VALUE syntax"
            }
            val key = assignment.substring(0, separator).trim()
            require(dotenvKeyPattern.matches(key)) {
                "${file.name}:${index + 1} has an invalid key"
            }
            check(key !in values) {
                "${file.name}:${index + 1} duplicates $key"
            }

            val rawValue = assignment.substring(separator + 1).trim()
            val value = when {
                rawValue.startsWith("\"") -> {
                    require(rawValue.length >= 2 && rawValue.endsWith("\"")) {
                        "${file.name}:${index + 1} has an unterminated double-quoted value"
                    }
                    rawValue.substring(1, rawValue.length - 1)
                        .replace("\\\\", "\\")
                        .replace("\\\"", "\"")
                        .replace("\\n", "\n")
                        .replace("\\r", "\r")
                }
                rawValue.startsWith("'") -> {
                    require(rawValue.length >= 2 && rawValue.endsWith("'")) {
                        "${file.name}:${index + 1} has an unterminated single-quoted value"
                    }
                    rawValue.substring(1, rawValue.length - 1)
                }
                else -> rawValue.replace(Regex("\\s+#.*$"), "").trimEnd()
            }
            values[key] = value
        }
    }
    return values
}

private fun buildConfigString(value: String): String =
    "\"${value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t")}\""

private fun looksLikeServiceRoleKey(key: String): Boolean {
    if (key.startsWith("sb_secret_", ignoreCase = true)) return true
    val payload = key.split('.').takeIf { it.size == 3 }?.get(1) ?: return false
    return runCatching {
        val padded = payload + "=".repeat((4 - payload.length % 4) % 4)
        String(Base64.getUrlDecoder().decode(padded), StandardCharsets.UTF_8)
            .contains(Regex("\"role\"\\s*:\\s*\"service_role\"", RegexOption.IGNORE_CASE))
    }.getOrDefault(false)
}

private fun validSupabaseUrl(rawUrl: String): Boolean {
    val uri = runCatching { URI(rawUrl.trim().trimEnd('/')) }.getOrNull() ?: return false
    return uri.scheme.equals("https", ignoreCase = true) &&
        !uri.host.isNullOrBlank() &&
        uri.userInfo == null &&
        uri.fragment == null &&
        uri.rawQuery == null
}

private val fallbackGeminiModel = "gemini-3.5-flash-lite"

private fun personalBuildFields(dotEnvFile: File): Map<String, BuildConfigField<String>> {
    val dotEnv = readDotEnv(dotEnvFile)
    val requiredDotEnvKeys = setOf(
        "NUTRITION_SUPABASE_URL",
        "NUTRITION_SUPABASE_ANON_KEY",
        "EMAIL",
        "PASSWORD",
        "GEMINI_API_KEY",
        "GEMINI_MODEL",
    )
    require(dotEnvFile.isFile) {
        "Root .env is required for personal debug builds. Copy .env.example and provide all required values."
    }
    require(requiredDotEnvKeys.all { it in dotEnv }) {
        "Root .env must define all required keys: ${requiredDotEnvKeys.joinToString()}."
    }
    require(requiredDotEnvKeys.all { !dotEnv[it].isNullOrEmpty() }) {
        "Root .env required values must not be empty."
    }
    val fields = mutableMapOf<String, String>()
    fun addConnection(name: String, keyName: String = "${name}_SUPABASE_PUBLISHABLE_KEY") {
        val urlName = "${name}_SUPABASE_URL"
        val url = dotEnv[urlName].orEmpty().trim().trimEnd('/')
        val key = dotEnv[keyName].orEmpty().trim()
        if (url.isBlank() || key.isBlank()) {
            require(name != "NUTRITION") { "Nutrition requires both a URL and an anon key." }
            if (url.isNotBlank() || key.isNotBlank()) {
                logger.warn("$urlName and $keyName must be provided together; ignoring both")
            }
            return
        }
        require(validSupabaseUrl(url)) {
            "$urlName must be an HTTPS URL without query, fragment, or user info"
        }
        require(key.length in 20..4096 && key.none(Char::isWhitespace)) {
            "$keyName must be a non-whitespace publishable/anon key"
        }
        require(!looksLikeServiceRoleKey(key)) { "$keyName must not be a service_role/secret key" }
        fields["DEFAULT_$urlName"] = url
        fields["DEFAULT_${name}_SUPABASE_PUBLISHABLE_KEY"] = key
    }

    // Explicit allowlist: never copy unrelated .env entries into either APK.
    addConnection("NUTRITION", "NUTRITION_SUPABASE_ANON_KEY")
    addConnection("PRICETRACE")
    addConnection("CASHOS")
    addConnection("EVIDENCE")
    fields["DEFAULT_NUTRITION_EMAIL"] = dotEnv.getValue("EMAIL")
    fields["DEFAULT_NUTRITION_PASSWORD"] = dotEnv.getValue("PASSWORD")
    fields["DEFAULT_GEMINI_API_KEY"] = dotEnv.getValue("GEMINI_API_KEY").trim()
    fields["DEFAULT_GEMINI_MODEL"] = dotEnv.getValue("GEMINI_MODEL").trim()
        .takeIf { it.matches(Regex("[A-Za-z0-9._:-]{1,128}")) }
        ?: fallbackGeminiModel
    return fields.mapValues { (_, value) -> BuildConfigField("String", buildConfigString(value), null) }
}

androidComponents.onVariants(androidComponents.selector().withBuildType("debug")) { variant ->
    val personalFile = rootProject.file(".env")
    checkNotNull(variant.buildConfigFields).putAll(providers.provider { personalBuildFields(personalFile) })
}

android {
    namespace = "com.pricetrace.receiptocr"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.pricetrace.receiptocr"
        minSdk = 24
        targetSdk = 37
        versionCode = 20
        versionName = "0.2.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Safe defaults for release and any future build type. Only debug reads .env.
        buildConfigField("String", "DEFAULT_NUTRITION_SUPABASE_URL", buildConfigString(""))
        buildConfigField("String", "DEFAULT_NUTRITION_SUPABASE_PUBLISHABLE_KEY", buildConfigString(""))
        buildConfigField("String", "DEFAULT_PRICETRACE_SUPABASE_URL", buildConfigString(""))
        buildConfigField("String", "DEFAULT_PRICETRACE_SUPABASE_PUBLISHABLE_KEY", buildConfigString(""))
        buildConfigField("String", "DEFAULT_CASHOS_SUPABASE_URL", buildConfigString(""))
        buildConfigField("String", "DEFAULT_CASHOS_SUPABASE_PUBLISHABLE_KEY", buildConfigString(""))
        buildConfigField("String", "DEFAULT_EVIDENCE_SUPABASE_URL", buildConfigString(""))
        buildConfigField("String", "DEFAULT_EVIDENCE_SUPABASE_PUBLISHABLE_KEY", buildConfigString(""))
        buildConfigField("String", "DEFAULT_GEMINI_MODEL", buildConfigString(fallbackGeminiModel))
        buildConfigField("String", "DEFAULT_GEMINI_API_KEY", buildConfigString(""))
        buildConfigField("String", "DEFAULT_NUTRITION_EMAIL", buildConfigString(""))
        buildConfigField("String", "DEFAULT_NUTRITION_PASSWORD", buildConfigString(""))
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(project(":core"))
    implementation(project(":receipt-scanner"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.ext.junit.ktx)
    androidTestImplementation(libs.androidx.test.core.ktx)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
