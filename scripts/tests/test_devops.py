import devops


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
