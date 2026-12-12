"""Build an isolated Android project using synthetic credentials only."""
import argparse
import os
from pathlib import Path
import re
import shutil
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZipFile


ROOT = Path(__file__).resolve().parents[1]
MARKER = "parsecanary71d91"
FIXTURE = {
    "EMAIL": f"{MARKER}@example.invalid",
    "PASSWORD": f"{MARKER}-password",
    "GEMINI_API_KEY": f"{MARKER}-gemini-key",
    "GEMINI_MODEL": f"{MARKER}-model",
    "UNRELATED_PRIVATE_SETTING": f"{MARKER}-unrelated",
}
for service in ("NUTRITION", "PRICETRACE", "CASHOS", "EVIDENCE"):
    key = "ANON_KEY" if service == "NUTRITION" else "PUBLISHABLE_KEY"
    FIXTURE[f"{service}_SUPABASE_URL"] = f"https://{service.lower()}.{MARKER}.invalid"
    FIXTURE[f"{service}_SUPABASE_{key}"] = f"{MARKER}-{service}-public"


def check_clean(data, location):
    if any(MARKER.encode(enc) in data for enc in ("ascii", "utf-16le", "utf-16be")):
        raise RuntimeError(f"Synthetic personal value detected in {location}")


def build(project, *tasks, offline=False):
    wrapper = "gradlew.bat" if os.name == "nt" else "gradlew"
    command = [str(project / wrapper), "--console=plain", "--no-parallel", "--max-workers=3"]
    if offline:
        command.append("--offline")
    print("Running", *tasks, flush=True)
    result = subprocess.run(command + list(tasks), cwd=project, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    check_clean(result.stdout, "Gradle output")
    if result.returncode:
        raise RuntimeError(result.stdout.decode("utf-8", errors="replace")[-4000:])


def config(project, variant):
    folder = project / "app/build/generated/source/buildConfig" / variant
    source = (folder / "com/pricetrace/receiptocr/BuildConfig.java").read_text(encoding="utf-8")
    if "ENV_" in source:
        raise RuntimeError(f"Unexpected raw .env fields in {variant}")
    if variant == "release":
        check_clean(source.encode(), "release BuildConfig")
        defaults = re.findall(r'public static final String (DEFAULT_\w+) = "(.*?)";', source)
        if len(defaults) != 12 or any(value for name, value in defaults if name != "DEFAULT_GEMINI_MODEL"):
            raise RuntimeError("Unexpected release configuration")
    return source


def verify(project, offline):
    build(project, ":app:generateReleaseBuildConfig", offline=offline)
    baseline = config(project, "release")
    fixture = "".join(f"{k}={v}\n" for k, v in FIXTURE.items())
    (project / ".env").write_text(fixture, encoding="utf-8")
    build(project, ":app:generateDebugBuildConfig", ":app:assembleRelease", offline=offline)
    debug = config(project, "debug")
    for name, value in FIXTURE.items():
        if (value in debug) != (name != "UNRELATED_PRIVATE_SETTING"):
            raise RuntimeError(f"Unexpected debug handling of {name}")
    if config(project, "release") != baseline:
        raise RuntimeError("Personal settings changed release BuildConfig")
    apks = list((project / "app/build/outputs/apk/release").glob("*.apk"))
    if len(apks) != 1:
        raise RuntimeError("Expected one release APK")
    with ZipFile(apks[0]) as apk:
        for entry in apk.infolist():
            check_clean(apk.read(entry), entry.filename)
        print(f"PASS: both variants, Gradle output and {len(apk.infolist())} release APK entries")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--offline", action="store_true")
    args = parser.parse_args()
    # Leave the caller's .env, local.properties and build outputs completely untouched.
    paths = subprocess.check_output(["git", "ls-files", "-z"], cwd=ROOT).decode().split("\0")
    with TemporaryDirectory(prefix="parse-android-") as tmp:
        project = Path(tmp)
        for path in filter(None, paths):
            if Path(path).name in {".env", "local.properties"}:
                continue
            dest = project / path
            dest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(ROOT / path, dest)
        (project / "gradlew").chmod(0o755)
        verify(project, args.offline)
