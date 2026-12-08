#!/usr/bin/env python3
# Copyright (c) Giovanni Pellicciotta
"""Bootstraps the local development environment of Hiscores and builds it.

Checks the prerequisites (Java 25, Python 3.11, Node.js 22.13 with npm, and GitHub Packages credentials for
com.pellicciotta:support.java), creates the project-local .venv from scripts/requirements.txt, installs the npm
packages of the web app and the Admin Console and the Playwright browser, then runs a full Gradle build. Docker is optional here; `devops.py db start`
needs it later. Works on Windows, Linux, and macOS.

Standard library only, so it runs on a bare checkout before support-python is installed.

Usage:
  python scripts/bootstrap-dev-environment.py [--skip-build] [--skip-browser]
"""

from __future__ import annotations

import argparse
import os
import re
import shutil
import subprocess
import sys
from collections.abc import Mapping, Sequence
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
NODE_PROJECTS = ("webapp", "admin")
VENV_DIR = ROOT / ".venv"
VENV_PYTHON = VENV_DIR / ("Scripts/python.exe" if sys.platform == "win32" else "bin/python")
REQUIRED_JAVA = 25
REQUIRED_NODE = (22, 13)
REQUIRED_PYTHON = (3, 11)


def parse_java_major(text: str) -> int | None:
    """Return the major Java version in `java -version` output, or None when it has none."""
    found = re.search(r'version "(\d+)(?:\.(\d+))?', text)
    if not found:
        return None
    major = int(found.group(1))
    return int(found.group(2)) if major == 1 and found.group(2) else major


def parse_node_version(text: str) -> tuple[int, int] | None:
    """Return the (major, minor) of `node --version` output such as `v22.14.0`, or None."""
    found = re.match(r"v?(\d+)\.(\d+)", text.strip())
    return (int(found.group(1)), int(found.group(2))) if found else None


def has_github_credentials(gradle_properties: Path, env: Mapping[str, str]) -> bool:
    """Return whether GitHub Packages credentials exist in the user's Gradle properties or the environment."""
    if env.get("GITHUB_USERNAME") and env.get("GITHUB_TOKEN"):
        return True
    try:
        text = gradle_properties.read_text(encoding="utf-8")
    except OSError:
        return False
    return bool(
        re.search(r"^github\.username\s*=\s*\S", text, re.MULTILINE) and re.search(r"^github\.token\s*=\s*\S", text, re.MULTILINE)
    )


def prerequisite_problems(
    *, java_major: int | None, node_version: tuple[int, int] | None, has_npm: bool, python_version: tuple[int, int]
) -> list[str]:
    """Return one message per missing or too old prerequisite."""
    problems = []
    if java_major is None or java_major < REQUIRED_JAVA:
        problems.append(f"Java {REQUIRED_JAVA} or later is required (found: {java_major or 'none'}).")
    if node_version is None or node_version < REQUIRED_NODE:
        problems.append(f"Node.js {REQUIRED_NODE[0]}.{REQUIRED_NODE[1]} or later is required (found: {node_version or 'none'}).")
    if not has_npm:
        problems.append("npm is required and was not found on PATH.")
    if python_version < REQUIRED_PYTHON:
        problems.append(
            f"Python {REQUIRED_PYTHON[0]}.{REQUIRED_PYTHON[1]} or later is required (found: {python_version[0]}.{python_version[1]})."
        )
    return problems


def capture(argv: Sequence[str]) -> str:
    """Return the combined output of a command, or an empty string when it cannot run."""
    try:
        result = subprocess.run(argv, capture_output=True, text=True, check=False)
    except OSError:
        return ""
    return result.stdout + result.stderr


def run(argv: Sequence[object], cwd: Path = ROOT) -> None:
    """Print and run one command, raising on a non-zero exit."""
    print(f"$ {' '.join(str(arg) for arg in argv)}", flush=True)
    subprocess.run([str(arg) for arg in argv], cwd=cwd, check=True)


def main(argv: Sequence[str] | None = None) -> int:
    """Check prerequisites, then prepare the Python, Node.js, and Java tooling and build."""
    parser = argparse.ArgumentParser(description="Bootstrap the Hiscores development environment.")
    parser.add_argument("--skip-build", action="store_true", help="skip the final Gradle build")
    parser.add_argument("--skip-browser", action="store_true", help="skip the Playwright Chromium download")
    args = parser.parse_args(argv)

    node = shutil.which("node")
    npm = shutil.which("npm")
    npx = shutil.which("npx")
    problems = prerequisite_problems(
        java_major=parse_java_major(capture(["java", "-version"])),
        node_version=parse_node_version(capture([node, "--version"])) if node else None,
        has_npm=bool(npm and npx),
        python_version=sys.version_info[:2],
    )
    for problem in problems:
        print(f"**[ERROR]** {problem}", file=sys.stderr)
    if problems:
        return 1
    if not has_github_credentials(Path.home() / ".gradle" / "gradle.properties", os.environ):
        print(
            "**[WARN]**  No GitHub Packages credentials found: set github.username and github.token in ~/.gradle/gradle.properties "
            "or GITHUB_USERNAME and GITHUB_TOKEN; Gradle cannot resolve support.java without them.",
            file=sys.stderr,
        )
    if not shutil.which("docker"):
        print("**[WARN]**  Docker was not found; `devops.py db start` and `server start` need it.", file=sys.stderr)

    if not VENV_PYTHON.is_file():
        run([sys.executable, "-m", "venv", VENV_DIR])
    run(
        [VENV_PYTHON, "-m", "pip", "install", "--quiet", "--disable-pip-version-check", "-r", ROOT / "scripts" / "requirements.txt"]
    )

    for project in NODE_PROJECTS:
        run([npm, "install", "--no-audit", "--no-fund"], cwd=ROOT / project)
    if not args.skip_browser:
        run([npx, "playwright", "install", "chromium"], cwd=ROOT / NODE_PROJECTS[0])

    if not args.skip_build:
        run([ROOT / ("gradlew.bat" if sys.platform == "win32" else "gradlew"), "--console=plain", "build"])
    print("Bootstrap complete. Next: python scripts/devops.py check")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except subprocess.CalledProcessError as exc:
        print(f"**[ERROR]** Bootstrap step failed with exit code {exc.returncode}: {' '.join(map(str, exc.cmd))}", file=sys.stderr)
        sys.exit(1)
