import logging
import re

import devops
import review_data
from local_services import LocalServices, server_script


class Runner:
    def __init__(self, fail_on=None, fail_in=None):
        self.calls = []
        self.fail_on = fail_on
        self.fail_in = fail_in

    def __call__(self, argv, cwd=None, logger=None):
        self.calls.append((list(map(str, argv)), cwd))
        failed_here = self.fail_in is not None and cwd is not None and cwd.name == self.fail_in
        return 1 if failed_here or (self.fail_on and self.fail_on in " ".join(map(str, argv))) else 0


def project(tmp_path, runner):
    for wrapper in ("gradlew", "gradlew.bat"):
        (tmp_path / wrapper).write_text("", encoding="utf-8")
    return devops.HiscoresProject(tmp_path, runner=runner)


def names(runner):
    return [" ".join(argv[1:] if argv[0].endswith(("gradlew", "gradlew.bat")) else argv) for argv, _ in runner.calls]


def npm_dirs(runner, script):
    """Return the names of the directories in which npm ran the script, in order."""
    return [cwd.name for argv, cwd in runner.calls if argv[1:] == ["run", script]]


def test_lint_runs_markdown_python_gradle_and_webapp_checks_in_order(tmp_path):
    runner = Runner()

    assert project(tmp_path, runner).lint() is True

    steps = names(runner)
    assert any("lint-markdown" in step for step in steps)
    assert any("ruff check" in step for step in steps)
    assert any("spotlessCheck" in step and "checkstyleMain" in step for step in steps)
    assert any("run lint" in step for step in steps)
    assert any("run check:design" in step for step in steps)
    assert npm_dirs(runner, "lint") == ["webapp", "admin"]
    assert npm_dirs(runner, "check:design") == ["webapp", "admin"]


def test_lint_stops_at_the_first_failing_step(tmp_path):
    runner = Runner(fail_on="ruff check")

    assert project(tmp_path, runner).lint() is False

    assert not any("spotlessCheck" in step for step in names(runner))


def test_test_runs_java_webapp_and_script_suites_in_their_directories(tmp_path):
    runner = Runner()

    assert project(tmp_path, runner).test() is True

    steps = names(runner)
    assert any(step.startswith("--console=plain test") for step in steps)
    assert any("run test" in step for step in steps)
    assert any("pytest" in step for step in steps)
    assert npm_dirs(runner, "test") == ["webapp", "admin"]


def test_lint_stops_when_the_admin_console_fails_its_lint(tmp_path):
    runner = Runner(fail_in="admin")

    assert project(tmp_path, runner).lint() is False

    assert npm_dirs(runner, "lint") == ["webapp", "admin"]
    assert npm_dirs(runner, "check:design") == []


def test_slow_tests_run_gradle_slow_tests_and_browser_tests(tmp_path):
    runner = Runner()

    assert project(tmp_path, runner).test_slow() is True

    steps = names(runner)
    assert any("slowTest" in step for step in steps)
    assert any("test:slow" in step for step in steps)
    assert npm_dirs(runner, "test:slow") == ["webapp", "admin"]


def test_cli_help_lists_the_db_and_server_actions(tmp_path, capsys):
    assert devops.build_cli(tmp_path).run(["help"]) == 0

    help_text = capsys.readouterr().out
    assert "db" in help_text and "server" in help_text


def test_cli_help_lists_the_deploy_and_gcp_setup_actions(tmp_path, capsys):
    assert devops.build_cli(tmp_path).run(["help"]) == 0

    help_text = capsys.readouterr().out
    assert "deploy" in help_text and "gcp-setup" in help_text


def test_gcp_setup_dry_run_runs_no_command(tmp_path, capsys):
    assert devops.build_cli(tmp_path).run(["gcp-setup", "--dry-run"]) == 0

    output = capsys.readouterr().out
    assert "[dry-run]" in output
    assert "secrets create HISCORES_DB_PASSWORD" in output


def write_versioned_files(tmp_path, version):
    release = version.removesuffix("-pre")
    for app, constants in (("webapp", "src/js/api.js"), ("admin", "js/main.js")):
        (tmp_path / app).mkdir(exist_ok=True)
        (tmp_path / app / "package.json").write_text(
            '{\n  "name": "hiscores-' + app + '",\n  "version": "' + version + '",\n  "private": true\n}\n', encoding="utf-8"
        )
        path = tmp_path / app / constants
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(f"import x from './x.js';\nexport const CLIENT_VERSION = '{release}';\n", encoding="utf-8")


def test_sync_versions_sets_every_manifest_and_client_version_constant(tmp_path):
    write_versioned_files(tmp_path, "0.1.0-pre")

    changed = project(tmp_path, Runner()).sync_versions("0.1.1-pre")

    assert changed == ["webapp/package.json", "admin/package.json", "webapp/src/js/api.js", "admin/js/main.js"]
    for app in ("webapp", "admin"):
        text = (tmp_path / app / "package.json").read_text(encoding="utf-8")
        assert '"version": "0.1.1-pre"' in text
        assert f'"name": "hiscores-{app}"' in text
    for constants in ("webapp/src/js/api.js", "admin/js/main.js"):
        assert "export const CLIENT_VERSION = '0.1.1';" in (tmp_path / constants).read_text(encoding="utf-8")


def test_sync_versions_keeps_the_released_version_without_pre_in_the_constants(tmp_path):
    write_versioned_files(tmp_path, "0.1.0-pre")

    project(tmp_path, Runner()).sync_versions("0.1.0")

    assert '"version": "0.1.0"' in (tmp_path / "admin" / "package.json").read_text(encoding="utf-8")
    assert "CLIENT_VERSION = '0.1.0';" in (tmp_path / "admin" / "js" / "main.js").read_text(encoding="utf-8")


def test_sync_versions_reports_only_the_files_that_changed(tmp_path):
    write_versioned_files(tmp_path, "0.1.1-pre")

    assert project(tmp_path, Runner()).sync_versions("0.1.1-pre") == []


def test_sync_versions_aborts_when_a_file_has_no_version_line(tmp_path):
    write_versioned_files(tmp_path, "0.1.0-pre")
    (tmp_path / "admin" / "js" / "main.js").write_text("export const OTHER = 1;\n", encoding="utf-8")

    try:
        project(tmp_path, Runner()).sync_versions("0.1.0")
    except RuntimeError as error:
        assert "admin/js/main.js" in str(error)
    else:
        raise AssertionError("expected RuntimeError")


def test_release_assets_hold_only_the_jars_of_the_version_being_released(tmp_path):
    (tmp_path / "gradle.properties").write_text("version=0.1.0\n", encoding="utf-8")
    libs = tmp_path / "server" / "build" / "libs"
    libs.mkdir(parents=True)
    for name in (
        "hiscores-server-0.1.0.jar",
        "hiscores-server-0.1.0-sources.jar",
        "hiscores-server-0.1.0-javadoc.jar",
        "hiscores-server-0.1.0-pre.jar",
        "hiscores-server-0.1.0-pre-sources.jar",
        "hiscores-server-0.0.9.jar",
    ):
        (libs / name).write_text("", encoding="utf-8")

    assets = [path.name for path in project(tmp_path, Runner()).release_assets()]

    assert assets == ["hiscores-server-0.1.0-javadoc.jar", "hiscores-server-0.1.0-sources.jar", "hiscores-server-0.1.0.jar"]


def write_project_versions(tmp_path, version):
    (tmp_path / "gradle.properties").write_text(f"group=x\nversion={version}\n", encoding="utf-8")
    (tmp_path / "CHANGELOG.md").write_text(f"# Versioned Changes\n\n---\n\n## v{version}\n- Docs: Example.\n", encoding="utf-8")
    write_versioned_files(tmp_path, version)


def test_set_version_also_sets_the_manifests_and_client_version_constants(tmp_path):
    write_project_versions(tmp_path, "0.1.2-pre")

    assert project(tmp_path, Runner()).set_version("0.2.0-pre") is True

    assert "version=0.2.0-pre" in (tmp_path / "gradle.properties").read_text(encoding="utf-8")
    assert '"version": "0.2.0-pre"' in (tmp_path / "webapp" / "package.json").read_text(encoding="utf-8")
    assert '"version": "0.2.0-pre"' in (tmp_path / "admin" / "package.json").read_text(encoding="utf-8")
    assert "CLIENT_VERSION = '0.2.0';" in (tmp_path / "webapp" / "src" / "js" / "api.js").read_text(encoding="utf-8")
    assert "CLIENT_VERSION = '0.2.0';" in (tmp_path / "admin" / "js" / "main.js").read_text(encoding="utf-8")


def test_set_version_dry_run_changes_no_file(tmp_path):
    write_project_versions(tmp_path, "0.1.2-pre")

    assert project(tmp_path, Runner()).set_version("0.2.0-pre", dry_run=True) is True

    assert '"version": "0.1.2-pre"' in (tmp_path / "webapp" / "package.json").read_text(encoding="utf-8")
    assert "CLIENT_VERSION = '0.1.2';" in (tmp_path / "admin" / "js" / "main.js").read_text(encoding="utf-8")


def test_set_version_leaves_the_manifests_alone_when_the_version_is_invalid(tmp_path):
    write_project_versions(tmp_path, "0.1.2-pre")

    assert project(tmp_path, Runner()).set_version("not-a-version") is False

    assert '"version": "0.1.2-pre"' in (tmp_path / "webapp" / "package.json").read_text(encoding="utf-8")


# The review instance


class ReviewRecorder:
    """Fake runner and query of the local services: the container runs, and every command succeeds."""

    def __init__(self, db_start_exit=0):
        self.commands = []
        self.db_start_exit = db_start_exit

    def run(self, argv, **kwargs):
        self.commands.append((list(map(str, argv)), kwargs))
        return 0

    def query(self, argv, **kwargs):
        if "healthcheck.sh" in argv:
            return self.db_start_exit, ""
        return 0, "running"


def review_services(tmp_path, recorder):
    return LocalServices(
        tmp_path, runner=recorder.run, query=recorder.query, which=lambda name: "docker", sleep=lambda seconds: None
    )


def start_review(tmp_path, recorder, launched, upgrades, *, background=True):
    return devops.start_review(
        tmp_path,
        review_services(tmp_path, recorder),
        port=8090,
        db_port=3306,
        dataset=review_data.DATASET_FILE,
        background=background,
        logger=logging.getLogger("test"),
        build=lambda: True,
        upgrade=lambda environment: upgrades.append(dict(environment)) or 0,
        launch=lambda environment, **options: launched.append((dict(environment), options)) or 0,
    )


def test_review_start_background_loads_the_dataset_and_launches_a_review_server(tmp_path):
    recorder, launched, upgrades = ReviewRecorder(), [], []

    assert start_review(tmp_path, recorder, launched, upgrades) == 0

    [(environment, options)] = launched
    assert options == {"background": True, "name": "review"}
    assert environment["HISCORES_PORT"] == "8090"
    assert environment["HISCORES_DB_JDBC_URL"] == "jdbc:mariadb://127.0.0.1:3306/hiscores_review"
    assert re.fullmatch(r"[A-Za-z0-9_-]{43}", environment["HISCORES_REVIEW_SESSION_TOKEN"])
    assert environment["HISCORES_WEBAPP_DIR"].endswith("src")
    assert [upgrade["HISCORES_DB_JDBC_URL"] for upgrade in upgrades] == [environment["HISCORES_DB_JDBC_URL"]]
    assert "HISCORES_REVIEW_SESSION_TOKEN" not in upgrades[0]
    loaded = [kwargs["input"].decode("utf-8") for argv, kwargs in recorder.commands if "exec" in argv and "input" in kwargs]
    assert any(environment["HISCORES_REVIEW_SESSION_TOKEN"] in sql for sql in loaded)


def test_review_start_uses_a_new_session_token_at_every_start(tmp_path):
    launched = []

    start_review(tmp_path, ReviewRecorder(), launched, [])
    start_review(tmp_path, ReviewRecorder(), launched, [])

    first, second = (environment["HISCORES_REVIEW_SESSION_TOKEN"] for environment, _ in launched)
    assert first != second


def test_review_start_fails_without_launching_when_the_database_does_not_start(tmp_path):
    launched = []

    assert start_review(tmp_path, ReviewRecorder(db_start_exit=1), launched, []) == 1

    assert launched == []


def test_review_start_fails_without_launching_when_the_schema_upgrade_fails(tmp_path):
    launched = []

    code = devops.start_review(
        tmp_path,
        review_services(tmp_path, ReviewRecorder()),
        port=8090,
        db_port=3306,
        dataset=review_data.DATASET_FILE,
        background=True,
        logger=logging.getLogger("test"),
        build=lambda: True,
        upgrade=lambda environment: 1,
        launch=lambda environment, **options: launched.append(environment) or 0,
    )

    assert code == 1
    assert launched == []


class FakePopen:
    calls = []

    def __init__(self, argv, **kwargs):
        FakePopen.calls.append((argv, kwargs))
        self.pid = 4242


def test_a_background_review_server_records_its_own_pid_and_log(tmp_path, monkeypatch):
    script = server_script(tmp_path)
    script.parent.mkdir(parents=True)
    script.write_text("", encoding="utf-8")
    FakePopen.calls = []
    monkeypatch.setattr(devops.subprocess, "Popen", FakePopen)
    environment = {"HISCORES_PORT": "8090", "HISCORES_REVIEW_SESSION_TOKEN": "review-secret"}

    assert devops.launch_server(tmp_path, environment, background=True, logger=logging.getLogger("test"), name="review") == 0

    assert (tmp_path / "output" / "review-server.pid").read_text(encoding="utf-8") == "4242"
    assert not (tmp_path / "output" / "server.pid").exists()
    assert (tmp_path / "output" / "review-server.log").is_file()
    [(argv, kwargs)] = FakePopen.calls
    assert argv == [str(script), "start"]
    assert kwargs["env"]["HISCORES_REVIEW_SESSION_TOKEN"] == "review-secret"


def test_review_stop_stops_the_review_server_and_leaves_the_dev_server(tmp_path, monkeypatch):
    output = tmp_path / "output"
    output.mkdir()
    (output / "review-server.pid").write_text("4242", encoding="utf-8")
    (output / "server.pid").write_text("1111", encoding="utf-8")
    stopped = []
    monkeypatch.setattr(devops, "terminate_process_tree", lambda pid: stopped.append(pid) or True)

    assert devops.build_cli(tmp_path).run(["review", "stop"]) == 0

    assert stopped == [4242]
    assert not (output / "review-server.pid").exists()
    assert (output / "server.pid").read_text(encoding="utf-8") == "1111"


def test_review_stop_fails_when_no_review_server_is_recorded(tmp_path):
    assert devops.build_cli(tmp_path).run(["review", "stop"]) == 1


def test_cli_help_lists_the_review_action(tmp_path, capsys):
    assert devops.build_cli(tmp_path).run(["help"]) == 0

    assert "review" in capsys.readouterr().out
