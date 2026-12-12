"""Local development services of Hiscores: the MariaDB container and the Java server.

Every external effect goes through an injectable ``runner``, ``query``, ``which``, or ``sleep``, so tests run
without Docker. Secrets live only in the git-ignored ``.env/hiscores-local.env`` and never appear on a command line.
"""

from __future__ import annotations

import json
import os
import secrets
import shutil
import subprocess
import sys
import time
import urllib.request
from collections.abc import Callable, Mapping, Sequence
from pathlib import Path

CONTAINER_NAME = "hiscores-mariadb"
VOLUME_NAME = "hiscores-mariadb-data"
IMAGE = "mariadb:11"
DATABASE_NAME = "hiscores"
ENV_FILE_NAME = "hiscores-local.env"
DEFAULT_DB_PORT = 3306
DEFAULT_SERVER_PORT = 8080

Runner = Callable[..., int]
Query = Callable[..., tuple[int, str]]


class ServiceError(Exception):
    """A local service cannot be managed, for example because Docker is missing."""


def run_command(argv: Sequence[str], **kwargs) -> int:
    """Run a command with inherited output and return its exit code."""
    return subprocess.run([str(part) for part in argv], check=False, **kwargs).returncode


def query_command(argv: Sequence[str], **kwargs) -> tuple[int, str]:
    """Run a command, capture its output, and return its exit code and combined text."""
    try:
        result = subprocess.run(
            [str(part) for part in argv], check=False, capture_output=True, text=True, encoding="utf-8", errors="replace", **kwargs
        )
    except OSError as exc:
        return 127, str(exc)
    return result.returncode, (result.stdout + result.stderr).strip()


class LocalServices:
    """Manages the local MariaDB container and builds the environment of the local server."""

    def __init__(
        self,
        root: Path,
        *,
        runner: Runner = run_command,
        query: Query = query_command,
        which: Callable[[str], str | None] = shutil.which,
        sleep: Callable[[float], None] = time.sleep,
    ) -> None:
        """Bind the services to a repository root and the effects they use."""
        self.root = Path(root)
        self.runner = runner
        self.query = query
        self.which = which
        self.sleep = sleep

    @property
    def env_file(self) -> Path:
        """Return the git-ignored file that holds the local database credentials."""
        return self.root / ".env" / ENV_FILE_NAME

    def ensure_env_file(self) -> dict[str, str]:
        """Return the local database settings, generating random passwords on first use."""
        if self.env_file.is_file():
            return parse_env_file(self.env_file.read_text(encoding="utf-8"))
        values = {
            "MARIADB_DATABASE": DATABASE_NAME,
            "MARIADB_USER": "hiscores",
            "MARIADB_PASSWORD": secrets.token_urlsafe(24),
            "MARIADB_ROOT_PASSWORD": secrets.token_urlsafe(24),
        }
        self.env_file.parent.mkdir(parents=True, exist_ok=True)
        self.env_file.write_text("".join(f"{key}={value}\n" for key, value in values.items()), encoding="utf-8", newline="\n")
        return values

    def _docker(self) -> str:
        docker = self.which("docker")
        if not docker:
            raise ServiceError("Docker is not installed or not on PATH; install Docker Engine or Docker Desktop first.")
        return "docker"

    def db_status(self) -> str:
        """Return ``running``, ``exited`` (or another Docker state), or ``absent`` for the container."""
        docker = self._docker()
        code, output = self.query([docker, "inspect", "--format", "{{.State.Status}}", CONTAINER_NAME])
        return output.strip() if code == 0 and output.strip() else "absent"

    def db_start(self, *, port: int = DEFAULT_DB_PORT, timeout_seconds: int = 90) -> int:
        """Create or start the container and wait until MariaDB accepts connections; return an exit code."""
        docker = self._docker()
        state = self.db_status()
        if state == "absent":
            self.ensure_env_file()
            code = self.runner(
                [
                    docker, "run", "-d",
                    "--name", CONTAINER_NAME,
                    "-p", f"127.0.0.1:{port}:3306",
                    "--env-file", str(self.env_file),
                    "-v", f"{VOLUME_NAME}:/var/lib/mysql",
                    IMAGE,
                    "--character-set-server=utf8mb4",
                    "--collation-server=utf8mb4_bin",
                ]
            )  # fmt: skip
            if code != 0:
                return 1
        elif state != "running":
            if self.runner([docker, "start", CONTAINER_NAME]) != 0:
                return 1
        return 0 if self._wait_until_healthy(docker, timeout_seconds) else 1

    def _wait_until_healthy(self, docker: str, timeout_seconds: int) -> bool:
        waited = 0
        while True:
            code, _ = self.query([docker, "exec", CONTAINER_NAME, "healthcheck.sh", "--connect", "--innodb_initialized"])
            if code == 0:
                return True
            if waited >= timeout_seconds:
                return False
            self.sleep(1)
            waited += 1

    def mariadb_exec(self, sql: str, *, database: str | None = None) -> int:
        """Run SQL as the MariaDB root user inside the container and return the exit code of the client.

        The SQL goes through standard input, and the root password through the ``MYSQL_PWD`` environment variable,
        so neither appears on a command line.
        """
        docker = self._docker()
        password = self.ensure_env_file()["MARIADB_ROOT_PASSWORD"]
        argv = [docker, "exec", "-i", "-e", "MYSQL_PWD", CONTAINER_NAME, "mariadb", "-uroot"]
        if database:
            argv.append(database)
        return self.runner(argv, input=sql.encode("utf-8"), env={**os.environ, "MYSQL_PWD": password})

    def db_stop(self) -> int:
        """Stop the container, keeping its data volume."""
        return 0 if self.runner([self._docker(), "stop", CONTAINER_NAME]) == 0 else 1

    def db_reset(self, *, confirmed: bool) -> int:
        """Remove the container and its data volume; refuse with exit code 2 unless confirmed."""
        docker = self._docker()
        if not confirmed:
            return 2
        self.runner([docker, "rm", "-f", CONTAINER_NAME])
        return 0 if self.runner([docker, "volume", "rm", VOLUME_NAME]) in (0, 1) else 1

    def server_environment(
        self, *, db_port: int = DEFAULT_DB_PORT, port: int = DEFAULT_SERVER_PORT, database: str | None = None
    ) -> dict[str, str]:
        """Return the ``HISCORES_*`` environment that points the server at a database of the container and this checkout.

        Without ``database``, the server uses the normal database of the env file.
        """
        values = self.ensure_env_file()
        return {
            "HISCORES_PORT": str(port),
            "HISCORES_DB_JDBC_URL": f"jdbc:mariadb://127.0.0.1:{db_port}/{database or values['MARIADB_DATABASE']}",
            "HISCORES_DB_USER": values["MARIADB_USER"],
            "HISCORES_DB_PASSWORD": values["MARIADB_PASSWORD"],
            "HISCORES_WEBAPP_DIR": str(self.root / "webapp" / "src"),
            "HISCORES_ADMIN_DIR": str(self.root / "admin"),
        }


def parse_env_file(text: str) -> Mapping[str, str]:
    """Parse ``KEY=value`` lines, skipping blank lines and ``#`` comments."""
    values: dict[str, str] = {}
    for line in text.splitlines():
        stripped = line.strip()
        if stripped and not stripped.startswith("#") and "=" in stripped:
            key, value = stripped.split("=", 1)
            values[key.strip()] = value.strip()
    return values


def server_script(root: Path) -> Path:
    """Return the start script that ``gradlew :server:installDist`` creates."""
    return (
        Path(root)
        / "server"
        / "build"
        / "install"
        / "hiscores"
        / "bin"
        / ("hiscores.bat" if sys.platform == "win32" else "hiscores")
    )


def pid_file(root: Path, name: str = "server") -> Path:
    """Return the file that records the PID of a background server: ``server.pid``, or ``review-server.pid``."""
    return Path(root) / "output" / (f"{name}.pid" if name == "server" else f"{name}-server.pid")


def log_file(root: Path, name: str = "server") -> Path:
    """Return the log of a background server: ``server.log``, or ``review-server.log``."""
    return Path(root) / "output" / (f"{name}.log" if name == "server" else f"{name}-server.log")


def fetch_status(port: int, *, timeout_seconds: float = 3.0) -> dict | None:
    """Return the JSON of ``GET /api/status`` on localhost, or ``None`` when the server does not answer."""
    try:
        with urllib.request.urlopen(f"http://127.0.0.1:{port}/api/status", timeout=timeout_seconds) as response:  # noqa: S310
            return json.loads(response.read().decode("utf-8"))
    except (OSError, ValueError):
        return None
