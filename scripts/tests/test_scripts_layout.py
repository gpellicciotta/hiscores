from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def test_version_is_the_same_in_every_manifest_and_the_changelog():
    gradle = next(
        line.split("=", 1)[1].strip()
        for line in (ROOT / "gradle.properties").read_text().splitlines()
        if line.startswith("version=")
    )
    packages = {
        app: next(
            line.split(":", 1)[1].strip(' ",')
            for line in (ROOT / app / "package.json").read_text().splitlines()
            if line.strip().startswith('"version"')
        )
        for app in ("webapp", "admin")
    }
    changelog = next(line for line in (ROOT / "CHANGELOG.md").read_text().splitlines() if line.startswith("## v"))

    assert packages == {"webapp": gradle, "admin": gradle}
    assert changelog.split()[1] == f"v{gradle}"


def test_secrets_and_local_state_are_ignored_by_git():
    ignored = (ROOT / ".gitignore").read_text().splitlines()

    for pattern in (".env", "node_modules/", ".venv/"):
        assert any(line.strip("*/") == pattern.strip("*/") or line == pattern for line in ignored), pattern
