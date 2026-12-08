import re
from pathlib import Path

import pytest

from local_services import ENV_FILE_NAME, LocalServices, ServiceError


class Recorder:
    """Fake command runner and query that records argv lists and answers from a script."""

    def __init__(self, query_answers=None, run_exit=0):
        self.commands = []
        self.queries = []
        self.query_answers = list(query_answers or [])
        self.run_exit = run_exit

    def run(self, argv, **kwargs):
        self.commands.append(list(argv))
        return self.run_exit

    def query(self, argv, **kwargs):
        self.queries.append(list(argv))
        return self.query_answers.pop(0) if self.query_answers else (0, "")


def make(tmp_path, recorder, docker="docker"):
    return LocalServices(tmp_path, runner=recorder.run, query=recorder.query, which=lambda name: docker, sleep=lambda s: None)


def test_env_file_is_created_with_generated_secrets_and_reused(tmp_path):
    services = make(tmp_path, Recorder())

    values = services.ensure_env_file()

    env_file = tmp_path / ".env" / ENV_FILE_NAME
    assert env_file.is_file()
    assert values["MARIADB_DATABASE"] == "hiscores"
    assert values["MARIADB_USER"] == "hiscores"
    assert len(values["MARIADB_PASSWORD"]) >= 20
    assert values["MARIADB_PASSWORD"] != values["MARIADB_ROOT_PASSWORD"]
    assert services.ensure_env_file() == values


def test_db_start_creates_a_new_container_with_utf8mb4_bin_and_waits_until_healthy(tmp_path):
    recorder = Recorder(query_answers=[(1, ""), (0, "")])  # inspect: absent; healthcheck: healthy

    assert make(tmp_path, recorder).db_start(port=3307) == 0

    run = recorder.commands[0]
    assert run[:3] == ["docker", "run", "-d"]
    assert ["--name", "hiscores-mariadb"] == run[run.index("--name") : run.index("--name") + 2]
    assert "127.0.0.1:3307:3306" in run
    assert "mariadb:11" in run
    assert run[run.index("mariadb:11") + 1 :] == ["--character-set-server=utf8mb4", "--collation-server=utf8mb4_bin"]
    assert "--env-file" in run
    assert not any(re.search(r"PASSWORD=", part) for part in run), "secrets must not appear on the command line"
    assert recorder.queries[-1][:3] == ["docker", "exec", "hiscores-mariadb"]
    assert "healthcheck.sh" in recorder.queries[-1]


def test_db_start_restarts_a_stopped_container(tmp_path):
    recorder = Recorder(query_answers=[(0, "exited"), (0, "")])

    assert make(tmp_path, recorder).db_start() == 0

    assert recorder.commands == [["docker", "start", "hiscores-mariadb"]]


def test_db_start_does_nothing_when_already_running(tmp_path):
    recorder = Recorder(query_answers=[(0, "running"), (0, "")])

    assert make(tmp_path, recorder).db_start() == 0

    assert recorder.commands == []


def test_db_start_fails_when_it_never_becomes_healthy(tmp_path):
    recorder = Recorder(query_answers=[(1, "")] + [(1, "")] * 100)

    assert make(tmp_path, recorder).db_start(timeout_seconds=3) == 1


def test_db_stop_and_status(tmp_path):
    recorder = Recorder(query_answers=[(0, "running")])
    services = make(tmp_path, recorder)

    assert services.db_status() == "running"
    assert services.db_stop() == 0
    assert recorder.commands == [["docker", "stop", "hiscores-mariadb"]]


def test_db_reset_removes_container_and_volume_only_when_confirmed(tmp_path):
    recorder = Recorder()
    services = make(tmp_path, recorder)

    assert services.db_reset(confirmed=False) == 2
    assert recorder.commands == []

    assert services.db_reset(confirmed=True) == 0
    assert ["docker", "rm", "-f", "hiscores-mariadb"] in recorder.commands
    assert ["docker", "volume", "rm", "hiscores-mariadb-data"] in recorder.commands


def test_missing_docker_is_reported(tmp_path):
    services = make(tmp_path, Recorder(), docker=None)

    with pytest.raises(ServiceError, match="Docker is not installed"):
        services.db_start()


def test_server_environment_points_at_the_container_and_the_checkout(tmp_path):
    services = make(tmp_path, Recorder())
    services.ensure_env_file()

    env = services.server_environment(db_port=3307, port=8081)

    assert env["HISCORES_PORT"] == "8081"
    assert env["HISCORES_DB_JDBC_URL"] == "jdbc:mariadb://127.0.0.1:3307/hiscores"
    assert env["HISCORES_DB_USER"] == "hiscores"
    assert env["HISCORES_DB_PASSWORD"] == services.ensure_env_file()["MARIADB_PASSWORD"]
    assert Path(env["HISCORES_WEBAPP_DIR"]) == tmp_path / "webapp" / "src"
    assert Path(env["HISCORES_ADMIN_DIR"]) == tmp_path / "admin"
