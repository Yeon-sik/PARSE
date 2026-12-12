"""Local, offline checks also run in the Android unit test job."""
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]


class AndroidChecks(unittest.TestCase):
    def test_bootstrap_preserves_existing_file(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / ".github").mkdir()
            script = root / ".github/prepare-ci-env.py"
            shutil.copyfile(ROOT / ".github/prepare-ci-env.py", script)
            template = (ROOT / ".env.example").read_text(encoding="utf-8")
            (root / ".env.example").write_text(
                template.replace("EMAIL=", "EMAIL=template-canary") + "\nEXTRA=template-canary\n",
                encoding="utf-8",
            )
            command = [sys.executable, str(script)]
            subprocess.run(command, cwd=root, check=True)
            env = root / ".env"
            self.assertNotIn(b"template-canary", env.read_bytes())
            self.assertIn(b"EMAIL=ci@example.invalid", env.read_bytes())
            sentinel = b"EMAIL=local-canary\r\n"
            env.write_bytes(sentinel)
            result = subprocess.run(command, cwd=root, capture_output=True)
            self.assertNotEqual(result.returncode, 0)
            self.assertEqual(env.read_bytes(), sentinel)
            self.assertNotIn(b"local-canary", result.stdout + result.stderr)

    def test_shared_light_dark_and_status_colors(self):
        # Compare both palettes and the status getters without depending on Compose.
        def tokens(module):
            path, = (ROOT / module / "src/main").rglob("OcrSemanticTokens.kt")
            return [line.strip() for line in path.read_text(encoding="utf-8").splitlines()
                    if line.strip() and not line.startswith(("package ", "import "))]

        mobile, desktop = tokens("app"), tokens("desktop-app")
        payment, = [line for line in desktop if line.startswith("val payment:")]
        desktop.remove(payment)
        self.assertEqual(mobile, desktop)
        for scheme in ("light", "dark"):
            self.assertIn(f"val {scheme} = {scheme}ColorScheme(", mobile)
        for state in ("success", "warning", "disabledContent", "disabledSurface"):
            getter, = [line for line in mobile if line.startswith(f"val {state}:")]
            self.assertIn("isSystemInDarkTheme()", getter)
            self.assertEqual(len(re.findall(r"Color\(0x[0-9A-Fa-f]{8}\)", getter)), 2)


if __name__ == "__main__":
    unittest.main()
