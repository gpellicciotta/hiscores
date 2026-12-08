import importlib.util
from pathlib import Path

import pytest

SPEC = importlib.util.spec_from_file_location("bootstrap", Path(__file__).resolve().parents[1] / "bootstrap-dev-environment.py")
bootstrap = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(bootstrap)


@pytest.mark.parametrize(
    ("text", "expected"),
    [
        ('openjdk version "25.0.4.1" 2026-08-18 LTS', 25),
        ('openjdk version "21.0.3" 2024-04-16', 21),
        ('java version "1.8.0_402"', 8),
        ("garbage", None),
    ],
)
def test_parse_java_major(text, expected):
    assert bootstrap.parse_java_major(text) == expected


@pytest.mark.parametrize(("text", "expected"), [("v22.14.0", (22, 14)), ("22.13.1", (22, 13)), ("nope", None)])
def test_parse_node_version(text, expected):
    assert bootstrap.parse_node_version(text) == expected


def test_github_credentials_come_from_gradle_properties_or_environment(tmp_path):
    props = tmp_path / "gradle.properties"
    props.write_text("github.username=me\ngithub.token=t\n", encoding="utf-8")

    assert bootstrap.has_github_credentials(props, {}) is True
    assert bootstrap.has_github_credentials(tmp_path / "missing.properties", {"GITHUB_USERNAME": "u", "GITHUB_TOKEN": "t"}) is True
    assert bootstrap.has_github_credentials(tmp_path / "missing.properties", {}) is False


def test_prerequisite_problems_name_each_missing_tool():
    problems = bootstrap.prerequisite_problems(java_major=21, node_version=(20, 0), has_npm=False, python_version=(3, 10))

    joined = " ".join(problems)
    assert "Java 25" in joined and "Node.js 22.13" in joined and "npm" in joined and "Python 3.11" in joined
    assert bootstrap.prerequisite_problems(java_major=25, node_version=(22, 13), has_npm=True, python_version=(3, 11)) == []


def test_every_node_project_has_a_package_file_to_install():
    assert bootstrap.NODE_PROJECTS == ("webapp", "admin")
    for name in bootstrap.NODE_PROJECTS:
        assert (bootstrap.ROOT / name / "package.json").is_file()
