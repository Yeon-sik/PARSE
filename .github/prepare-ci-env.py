from pathlib import Path


root = Path(__file__).resolve().parent.parent
defaults = {
    "NUTRITION_SUPABASE_URL": "https://nutrition.invalid",
    "NUTRITION_SUPABASE_ANON_KEY": "ci-public-key-placeholder",
    "EMAIL": "ci@example.invalid",
    "PASSWORD": "ci-password-placeholder",
    "GEMINI_API_KEY": "ci-gemini-key-placeholder",
    "GEMINI_MODEL": "gemini-3.5-flash-lite",
}
found = {
    line.partition("=")[0].strip()
    for line in (root / ".env.example").read_text(encoding="utf-8").splitlines()
    if "=" in line and not line.lstrip().startswith("#")
}
if missing := defaults.keys() - found:
    raise RuntimeError(f"CI template is missing required keys: {sorted(missing)}")

# Never use developer credentials for CI or replace an existing file, even via a symlink.
try:
    with (root / ".env").open("x", encoding="utf-8") as output:
        for key, value in defaults.items():
            output.write(f"{key}={value}\n")
except FileExistsError:
    raise SystemExit("Existing .env preserved. Run CI setup in a clean checkout.")
print("Prepared synthetic CI configuration")
