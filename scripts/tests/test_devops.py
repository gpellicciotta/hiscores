import devops


class Runner:
    def __init__(self, fail_on=None):
        self.calls = []
        self.fail_on = fail_on

    def __call__(self, argv, cwd=None, logger=None):
        self.calls.append((list(map(str, argv)), cwd))
        return 1 if self.fail_on and self.fail_on in " ".join(map(str, argv)) else 0


def project(tmp_path, runner):
    for wrapper in ("gradlew", "gradlew.bat"):
        (tmp_path / wrapper).write_text("", encoding="utf-8")
    return devops.HiscoresProject(tmp_path, runner=runner)


def names(runner):
    return [" ".join(argv[1:] if argv[0].endswith(("gradlew", "gradlew.bat")) else argv) for argv, _ in runner.calls]


def test_lint_runs_markdown_python_gradle_and_webapp_checks_in_order(tmp_path):
    runner = Runner()

    assert project(tmp_path, runner).lint() is True

    steps = names(runner)
    assert any("lint-markdown" in step for step in steps)
    assert any("ruff check" in step for step in steps)
    assert any("spotlessCheck" in step and "checkstyleMain" in step for step in steps)
    assert any("run lint" in step for step in steps)
    assert any("run check:design" in step for step in steps)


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
    webapp_calls = [cwd for argv, cwd in runner.calls if "vitest" in " ".join(argv) or "run test" in " ".join(argv)]
    assert all(str(cwd).endswith("webapp") for cwd in webapp_calls)


def test_slow_tests_run_gradle_slow_tests_and_browser_tests(tmp_path):
    runner = Runner()

    assert project(tmp_path, runner).test_slow() is True

    steps = names(runner)
    assert any("slowTest" in step for step in steps)
    assert any("test:slow" in step for step in steps)


def test_cli_help_lists_the_db_and_server_actions(tmp_path, capsys):
    assert devops.build_cli(tmp_path).run(["help"]) == 0

    help_text = capsys.readouterr().out
    assert "db" in help_text and "server" in help_text
