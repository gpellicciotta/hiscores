"""Verification harness of T0442 for a machine without Docker.

It runs the real `devops.start_review`, with the real dataset loader, `upgrade-repository`, and background launch.
Only the container is replaced: SQL that `LocalServices.mariadb_exec` would pipe into `docker exec ... mariadb`
goes into the portable `mariadb.exe` client of a throwaway MariaDB on port 33062 instead.

Usage: python review-harness.py {{worktree}} {{mariadb-bin-dir}} {{root-password-file}}
"""

import logging
import os
import secrets
import subprocess
import sys
from pathlib import Path

worktree, bin_dir, root_file = (Path(arg) for arg in sys.argv[1:4])
sys.path.insert(0, str(worktree / "scripts"))

import devops  # noqa: E402
import review_data  # noqa: E402
from local_services import LocalServices  # noqa: E402

PORT = 33062
ROOT_PASSWORD = root_file.read_text(encoding="utf-8").strip()
APP_PASSWORD = secrets.token_urlsafe(18)


class PortableServices(LocalServices):
    """The local services with the throwaway MariaDB in place of the container."""

    def ensure_env_file(self):
        return {
            "MARIADB_DATABASE": "hiscores",
            "MARIADB_USER": "hiscores",
            "MARIADB_PASSWORD": APP_PASSWORD,
            "MARIADB_ROOT_PASSWORD": ROOT_PASSWORD,
        }

    def db_start(self, *, port=PORT, timeout_seconds=90):
        return 0

    def mariadb_exec(self, sql, *, database=None):
        argv = [str(bin_dir / "mariadb.exe"), "-uroot", "-h127.0.0.1", f"-P{PORT}"] + ([database] if database else [])
        env = {**os.environ, "MYSQL_PWD": ROOT_PASSWORD}
        return subprocess.run(argv, input=sql.encode("utf-8"), env=env, check=False).returncode


logging.basicConfig(level=logging.INFO, format="%(levelname)-7s %(message)s")
logger = logging.getLogger("review-harness")
services = PortableServices(worktree)
# The container creates the application user from its env file; the throwaway server needs it created once.
user_sql = f"CREATE OR REPLACE USER 'hiscores'@'%' IDENTIFIED BY {review_data.sql_literal(APP_PASSWORD)};\n"
if services.mariadb_exec(user_sql) != 0:
    sys.exit("could not create the hiscores user")
project = devops.HiscoresProject(worktree)
code = devops.start_review(
    worktree,
    services,
    port=8090,
    db_port=PORT,
    dataset=review_data.DATASET_FILE,
    background=True,
    logger=logger,
    build=lambda: project.run_command([str(project.wrapper), "--console=plain", "-q", ":server:installDist"]),
    upgrade=lambda environment: devops.run_server_action(worktree, environment, "upgrade-repository"),
    launch=lambda environment, **options: devops.launch_server(worktree, environment, logger=logger, **options),
)
sys.exit(code)
