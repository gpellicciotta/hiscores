#!/usr/bin/env python3
# Copyright (c) Giovanni Pellicciotta
"""Development operations runner for Hiscores, built on support_python.devops.

Run `python scripts/devops.py help --verbose` for every action. A `.venv` created by
`scripts/bootstrap-dev-environment.py` holds support-python; this script re-runs itself there when present.

Usage:
  python scripts/devops.py lint | format | test [--slow] | build | check | clean | versions | release
  python scripts/devops.py db start | stop | status | reset --yes
  python scripts/devops.py server start [--background] | stop | status
  python scripts/devops.py review start [--background] [--port PORT] [--dataset FILE] | stop
  python scripts/devops.py deploy [VERSION] [--dry-run] [--yes] [--skip-ci-check]
  python scripts/devops.py gcp-setup [--credentials] [--dry-run] [--yes]
"""

from __future__ import annotations

import getpass
import re
import subprocess
import sys
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
VENV_DIR = REPO_ROOT / ".venv"
VENV_PYTHON = VENV_DIR / ("Scripts/python.exe" if sys.platform == "win32" else "bin/python")

if __name__ == "__main__" and VENV_PYTHON.is_file() and Path(sys.prefix).resolve() != VENV_DIR.resolve():
    sys.exit(subprocess.run([str(VENV_PYTHON), str(Path(__file__).resolve()), *sys.argv[1:]], check=False).returncode)

sys.path.insert(0, str(Path(__file__).resolve().parent))

try:
    from support_python.devops import DevopsCli, GradleProject
    from support_python.devops.deploy import DeployPipeline
    from support_python.devops.release import capture_command, confirm_typed, read_version
    from support_python.devops.steps import resolve_executable
    from support_python.processes import terminate_process_tree
except ImportError as exc:
    sys.exit(f"**[ERROR]** support-python is missing ({exc}); run `python scripts/bootstrap-dev-environment.py` first.")

import cloud_run  # noqa: E402
import review_data  # noqa: E402
from local_services import (  # noqa: E402
    DEFAULT_DB_PORT,
    DEFAULT_SERVER_PORT,
    LocalServices,
    ServiceError,
    fetch_status,
    log_file,
    pid_file,
    server_script,
)

DEFAULT_REVIEW_PORT = 8090


class HiscoresProject(GradleProject):
    """Gradle server project whose actions also cover the web app, the Admin Console, the Markdown files, and the Python scripts."""

    def __init__(self, root: Path, **kwargs) -> None:
        """Bind the project to its root; Gradle runs from the root and npm from `webapp/` and `admin/`."""
        super().__init__(root, **kwargs)
        self.webapp = self.root / "webapp"
        self.admin = self.root / "admin"

    def sync_versions(self, version: str) -> list[str]:
        """Set the version in the web app and Admin Console manifests and in their `Client-Version` constants.

        The release pipeline has already edited `CHANGELOG.md` and `gradle.properties`, and stages the returned paths.
        The constants hold the version without `-pre`, as the unit tests of both apps require.

        Raises:
            RuntimeError: When a file holds no version line, which aborts the release.
        """
        release = version.removesuffix("-pre")
        targets = (
            (self.webapp / "package.json", r'^(\s*"version"\s*:\s*")[^"]*(")', version),
            (self.admin / "package.json", r'^(\s*"version"\s*:\s*")[^"]*(")', version),
            (self.webapp / "src" / "js" / "api.js", r"^(export const CLIENT_VERSION = ')[^']*(')", release),
            (self.admin / "js" / "main.js", r"^(export const CLIENT_VERSION = ')[^']*(')", release),
        )
        changed = []
        for path, pattern, value in targets:
            text = path.read_text(encoding="utf-8")
            updated, count = re.subn(pattern, rf"\g<1>{value}\g<2>", text, count=1, flags=re.MULTILINE)
            if count != 1:
                raise RuntimeError(f"{path.relative_to(self.root).as_posix()} has no version line")
            if updated != text:
                with path.open("w", encoding="utf-8", newline="") as stream:
                    stream.write(updated)
                changed.append(path.relative_to(self.root).as_posix())
        return changed

    def set_version(self, version: str, *, dry_run: bool = False) -> bool:
        """Set the version file and CHANGELOG.md heading, then the web app and Admin Console manifests and constants.

        A dry run changes no file. A failure of the base step leaves the manifests untouched.
        """
        if not super().set_version(version, dry_run=dry_run):
            return False
        if dry_run:
            return True
        try:
            changed = self.sync_versions(read_version(self.root))
        except RuntimeError as error:
            self.logger.error(str(error))
            return False
        for path in changed:
            self.logger.info(f"Set the version in {path}.")
        return True

    def release_assets(self) -> list[Path]:
        """Return the server JAR, sources JAR, and Javadoc JAR of the version being released, and no older build output."""
        version = read_version(self.root)
        pattern = re.compile(rf".+-{re.escape(version)}(?:-(?:sources|javadoc))?\.jar")
        return sorted(path for path in (self.root / "server" / "build" / "libs").glob("*.jar") if pattern.fullmatch(path.name))

    def lint(self) -> bool:
        """Lint Markdown, Python, Java, and JavaScript, and check design conformance, stopping at the first failure."""
        return (
            self.run_command([resolve_executable("lint-markdown") or "lint-markdown", "check", "--offline"])
            and self.run_command([sys.executable, "-m", "ruff", "check", "scripts"])
            and self.run_command([sys.executable, "-m", "ruff", "format", "--check", "scripts"])
            and super().lint()
            and self._npm("run", "lint")
            and self._npm("run", "check:design")
        )

    def format(self) -> bool:
        """Repair Markdown, Python, Java, and JavaScript formatting."""
        return (
            self.run_command([resolve_executable("lint-markdown") or "lint-markdown", "fix", "--offline"])
            and self.run_command([sys.executable, "-m", "ruff", "check", "--fix", "scripts"])
            and self.run_command([sys.executable, "-m", "ruff", "format", "scripts"])
            and super().format()
            and self._npm("run", "format")
        )

    def test(self, selection=()) -> bool:
        """Run the Java, web app, and script unit tests; a selection narrows the Java tests only."""
        return super().test(selection) and (
            bool(selection) or (self._npm("run", "test") and self.run_command([sys.executable, "-m", "pytest", "scripts/tests"]))
        )

    def test_slow(self, selection=()) -> bool:
        """Run the slow Java tests and the browser tests of the web app."""
        return super().test_slow(selection) and (bool(selection) or self._npm("run", "test:slow"))

    def check(self) -> bool:
        """Lint, run every unit and browser suite, then run the full Gradle build, stopping at the first failure."""
        return (
            self.lint()
            and self._npm("run", "test")
            and self.run_command([sys.executable, "-m", "pytest", "scripts/tests"])
            and self._npm("run", "test:slow")
            and super().check()
        )

    def action_summaries(self) -> dict[str, str]:
        """Describe each action across Gradle, npm, ruff, and lint-markdown."""
        summaries = super().action_summaries()
        summaries.update(
            {
                "lint": "check Markdown, Python, Java, and JavaScript formatting and design conformance",
                "format": "repair Markdown, Python, Java, and JavaScript formatting",
                "test": "run Java, web app, and script unit tests; add --slow for slow Java and browser tests",
                "check": "lint, run all unit and browser tests, then run the full Gradle build",
            }
        )
        return summaries

    def _npm(self, *args: str) -> bool:
        """Run npm in the web app directory, then in the Admin Console directory, stopping at the first failure."""
        npm = resolve_executable("npm")
        if npm is None:
            self.logger.error("npm not found on PATH; install Node.js with npm first.")
            return False
        return all(self.runner([npm, *args], directory, self.logger) == 0 for directory in (self.webapp, self.admin))


def build_cli(root: Path = REPO_ROOT) -> DevopsCli:
    """Return the devops command line with the `db` and `server` action groups."""
    project = HiscoresProject(root)
    cli = DevopsCli(project, description="Run the checks, tests, local MariaDB, and local server of Hiscores.")
    services = LocalServices(root)

    def db(args, logger) -> int:
        try:
            if args.command == "start":
                return services.db_start(port=args.port)
            if args.command == "stop":
                return services.db_stop()
            if args.command == "status":
                logger.info(f"MariaDB container: {services.db_status()}")
                return 0
            code = services.db_reset(confirmed=args.yes)
            if code == 2:
                logger.error("Reset deletes the local database volume; pass --yes to confirm.")
            return code
        except ServiceError as exc:
            logger.error(str(exc))
            return 1

    def configure_db(parser) -> None:
        parser.add_argument("command", choices=["start", "stop", "status", "reset"])
        parser.add_argument("--port", type=int, default=DEFAULT_DB_PORT, help="host port of the container")
        parser.add_argument("--yes", action="store_true", help="confirm a destructive reset")

    cli.add_action(
        "db",
        "start, stop, inspect, or reset the local MariaDB container",
        db,
        usage_suffix="start|stop|status|reset [options]",
        configure_parser=configure_db,
    )

    def server(args, logger) -> int:
        if args.command == "status":
            status = fetch_status(args.port)
            logger.info(f"Server status: {status}" if status else f"Server is not answering on port {args.port}")
            return 0 if status else 1
        if args.command == "stop":
            return stop_server(root, logger)
        try:
            if not args.no_db and services.db_start(port=args.db_port) != 0:
                logger.error("The local MariaDB container did not start.")
                return 1
            environment = services.server_environment(db_port=args.db_port, port=args.port)
        except ServiceError as exc:
            logger.error(str(exc))
            return 1
        if not project.run_command([str(project.wrapper), "--console=plain", ":server:installDist"]):
            return 1
        return launch_server(root, environment, background=args.background, logger=logger)

    def configure_server(parser) -> None:
        parser.add_argument("command", choices=["start", "stop", "status"])
        parser.add_argument("--port", type=int, default=DEFAULT_SERVER_PORT, help="port of the server")
        parser.add_argument("--db-port", type=int, default=DEFAULT_DB_PORT, help="host port of the MariaDB container")
        parser.add_argument("--no-db", action="store_true", help="do not start the MariaDB container first")
        parser.add_argument("--background", action="store_true", help="detach the server and log to output/server.log")

    cli.add_action(
        "server",
        "start, stop, or inspect the local server with its MariaDB",
        server,
        usage_suffix="start|stop|status [options]",
        configure_parser=configure_server,
    )
    add_review_action(cli, project, services, root)
    add_cloud_run_actions(cli, project, root)
    cli.harness.set_examples(
        [
            "devops check",
            "devops db start",
            "devops server start",
            "devops server start --background",
            "devops review start --background",
            "devops versions",
            "devops deploy v0.2.0 --dry-run",
            "devops gcp-setup --dry-run",
        ]
    )
    return cli


def add_review_action(cli: DevopsCli, project: HiscoresProject, services: LocalServices, root: Path) -> None:
    """Register `review`, which runs a local instance preloaded with the invented review dataset."""

    def review(args, logger) -> int:
        if args.command == "stop":
            return stop_server(root, logger, name="review")

        def build() -> bool:
            return project.run_command([str(project.wrapper), "--console=plain", ":server:installDist"])

        def upgrade(environment: dict[str, str]) -> int:
            return run_server_action(root, environment, "upgrade-repository")

        def launch(environment: dict[str, str], **options) -> int:
            return launch_server(root, environment, logger=logger, **options)

        return start_review(
            root,
            services,
            port=args.port,
            db_port=args.db_port,
            dataset=Path(args.dataset),
            background=args.background,
            logger=logger,
            build=build,
            upgrade=upgrade,
            launch=launch,
        )

    def configure_review(parser) -> None:
        parser.add_argument("command", choices=["start", "stop"])
        parser.add_argument("--port", type=int, default=DEFAULT_REVIEW_PORT, help="port of the review server")
        parser.add_argument("--db-port", type=int, default=DEFAULT_DB_PORT, help="host port of the MariaDB container")
        parser.add_argument("--background", action="store_true", help="detach the server and log to output/review-server.log")
        parser.add_argument("--dataset", default=str(review_data.DATASET_FILE), help="dataset file to load")

    cli.add_action(
        "review",
        "start or stop a local review instance preloaded with the invented review dataset",
        review,
        detail=(
            "Start a server on its own port and database, hiscores_review, reloaded from the dataset at every start.\n"
            "Its web app signs the reviewer in without Auth; open the web app first, then /admin.\n"
            "Changes stay until the next start. The dev server and its hiscores database are never touched."
        ),
        usage_suffix="start|stop [--port PORT] [--db-port PORT] [--background] [--dataset FILE]",
        configure_parser=configure_review,
    )


def start_review(
    root: Path,
    services: LocalServices,
    *,
    port: int,
    db_port: int,
    dataset: Path,
    background: bool,
    logger,
    build,
    upgrade,
    launch,
) -> int:
    """Build the server, reload the review database from the dataset, and launch a review server; return an exit code.

    `build` installs the server, `upgrade` creates the schema with a server environment, and `launch` starts the server.
    """
    try:
        environment = services.server_environment(db_port=db_port, port=port, database=review_data.REVIEW_DATABASE)
        if not build():
            return 1
        token = review_data.load_review_database(services, dataset, upgrade=lambda: upgrade(environment), db_port=db_port)
    except (ServiceError, review_data.ReviewDataError) as exc:
        logger.error(str(exc))
        return 1
    logger.info(f"Loaded {Path(dataset).name} into {review_data.REVIEW_DATABASE}.")
    logger.info(f"Review instance: http://localhost:{port}/ signs in {review_data.REVIEW_USER_EMAIL}; open it before /admin.")
    return launch({**environment, "HISCORES_REVIEW_SESSION_TOKEN": token}, background=background, name="review")


def run_server_action(root: Path, environment: dict[str, str], action: str) -> int:
    """Run an action of the installed server, such as `upgrade-repository`, with the given environment."""
    import os

    script = server_script(root)
    if not script.is_file():
        return 1
    return subprocess.run([str(script), action], env={**os.environ, **environment}, check=False).returncode


def configure_deploy(parser) -> None:
    """Add the arguments of the `deploy` action."""
    parser.add_argument(
        "release_version", nargs="?", metavar="VERSION", help="release to deploy from a temporary worktree of its tag"
    )
    parser.add_argument("--dry-run", action="store_true", help="check the preconditions and log the plan without deploying")
    parser.add_argument("--yes", action="store_true", help="skip the typed confirmation")
    parser.add_argument("--skip-ci-check", action="store_true", help="skip the CI check for the tag or HEAD")


def configure_gcp_setup(parser) -> None:
    """Add the arguments of the `gcp-setup` action."""
    parser.add_argument("--credentials", action="store_true", help="also create the database user and store the secrets")
    parser.add_argument("--dry-run", action="store_true", help="log the gcloud commands without running them")
    parser.add_argument("--yes", action="store_true", help="skip the typed confirmation")


def add_cloud_run_actions(cli: DevopsCli, project: HiscoresProject, root: Path) -> None:
    """Register `deploy`, which releases a tag to Cloud Run, and `gcp-setup`, which prepares the GCP project once."""
    gcloud = cloud_run.resolve_gcloud()

    def checkout_version() -> str:
        return read_version(root) if (root / "gradle.properties").is_file() else "0.0.0"

    def deploy(args, logger) -> int:
        project.logger = logger
        requested = args.release_version
        version = (requested[1:] if requested[:1] in ("v", "V") else requested) if requested else checkout_version()
        state = cloud_run.DeployState()
        pipeline = DeployPipeline(
            project=project,
            steps=cloud_run.build_deploy_steps(gcloud, version, state),
            logger=logger,
            verify=cloud_run.build_verify_deployment(gcloud, state),
            require_ci=not args.skip_ci_check,
            dry_run=args.dry_run,
            assume_yes=args.yes,
            version=requested,
        )
        return pipeline.run()

    cli.add_action(
        "deploy",
        "check the preconditions, confirm, and deploy a released version to Cloud Run",
        deploy,
        detail=(
            "Deploy release VERSION to Cloud Run from a temporary worktree of its tag, so any checkout works.\n"
            "Without VERSION, deploy the version of this checkout, which must be clean and at its release tag.\n"
            "Both need the v<version> tag on origin and a successful CI run for its commit, and ask for a typed confirmation.\n"
            "Steps: image, upgrade job, database upgrade, service, traffic; then a check of GET /api/status with rollback."
        ),
        usage_suffix="[VERSION] [--dry-run] [--yes] [--skip-ci-check]",
        configure_parser=configure_deploy,
    )

    def gcp_setup(args, logger) -> int:
        project_number = "{{project-number}}"
        if not args.dry_run:
            code, output = capture_command(
                [gcloud, "projects", "describe", cloud_run.PROJECT, "--format=value(projectNumber)"], root
            )
            if code != 0 or not output.strip().isdigit():
                logger.error(f"Could not read the number of project {cloud_run.PROJECT}: {output.strip()}")
                return 1
            project_number = output.strip()
        steps = cloud_run.build_setup_steps(gcloud, credentials=args.credentials, project_number=project_number)
        if not args.dry_run and not args.yes:
            summary = [
                f"About to change the GCP project {cloud_run.PROJECT}:",
                *(f"  {n}. {s.describe()}" for n, s in enumerate(steps, 1)),
            ]
            if not confirm_typed(summary, f"setup {cloud_run.PROJECT}"):
                logger.error("Setup not confirmed; nothing was run.")
                return 1
        return 0 if cloud_run.run_setup(steps, prompt=getpass.getpass, logger=logger, dry_run=args.dry_run) else 1

    cli.add_action(
        "gcp-setup",
        "prepare the GCP project: registry, service accounts, database, secrets, and GitHub access",
        gcp_setup,
        detail=(
            "Run the gcloud commands that prepare Cloud Run, Cloud SQL, Secret Manager, and the GitHub deployer.\n"
            "Every step can run again; a resource that exists is kept.\n"
            "With --credentials, it also creates the database user and stores the typed secret values, which never appear on a command line."
        ),
        usage_suffix="[--credentials] [--dry-run] [--yes]",
        configure_parser=configure_gcp_setup,
    )


def launch_server(root: Path, environment: dict[str, str], *, background: bool, logger, name: str = "server") -> int:
    """Run the installed server with the given environment, in the foreground or detached.

    A detached server records its PID and log under `output/`, apart for each `name`, so a review server and a dev
    server can run at the same time.
    """
    import os

    script = server_script(root)
    if not script.is_file():
        logger.error(f"Server start script not found: {script}")
        return 1
    env = {**os.environ, **environment}
    command = [str(script), "start"]
    if not background:
        logger.info(f"Starting {script.name} on http://localhost:{environment['HISCORES_PORT']}/ (Ctrl+C stops it)")
        try:
            return subprocess.run(command, env=env, check=False).returncode
        except KeyboardInterrupt:
            return 0
    log_path = log_file(root, name)
    log_path.parent.mkdir(parents=True, exist_ok=True)
    with log_path.open("ab") as log:
        flags = getattr(subprocess, "CREATE_NEW_PROCESS_GROUP", 0) | getattr(subprocess, "DETACHED_PROCESS", 0)
        process = subprocess.Popen(
            command, env=env, stdout=log, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL, creationflags=flags
        )  # noqa: S603
    pid_file(root, name).write_text(str(process.pid), encoding="utf-8")
    logger.info(
        f"Server started in the background on http://localhost:{environment['HISCORES_PORT']}/: PID {process.pid}, log {log_path}"
    )
    return 0


def stop_server(root: Path, logger, name: str = "server") -> int:
    """Stop the background server that `server start --background` or `review start --background` recorded."""
    path = pid_file(root, name)
    if not path.is_file():
        logger.error(f"No background {name} server is recorded (output/{path.name} is missing).")
        return 1
    pid = int(path.read_text(encoding="utf-8").strip())
    logger.info(f"Stopping server PID {pid}")
    stopped = terminate_process_tree(pid)
    path.unlink(missing_ok=True)
    return 0 if stopped else 1


if __name__ == "__main__":
    sys.exit(build_cli().run())
