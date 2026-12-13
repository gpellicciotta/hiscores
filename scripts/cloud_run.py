"""Google Cloud Run deployment of Hiscores: the `gcloud` commands, the deploy steps, and the one-time project setup.

Every command is built as an argument list, so tests and `--dry-run` can inspect it, and no secret value ever
appears on a command line: secrets live in Secret Manager and reach the container as environment variables,
and the setup feeds a typed secret to `gcloud` through standard input.

The production topology mirrors the sibling apps: the Cloud Run service `hiscores` and the Cloud Run job
`hiscores-upgrade` run one image, built by Cloud Build into the shared Artifact Registry repository `apps`,
and reach the database `hiscores` on the shared Cloud SQL instance through the `/cloudsql` Unix socket.
"""

from __future__ import annotations

import json
import shutil
import subprocess
import sys
import time
import urllib.request
from collections.abc import Callable, Mapping, Sequence
from dataclasses import dataclass
from pathlib import Path

from support_python.devops.deploy import DeployContext, DeployStep
from support_python.devops.release import capture_command

PROJECT = "pellicciotta-apps"
REGION = "europe-west1"
SERVICE = "hiscores"
UPGRADE_JOB = "hiscores-upgrade"
REGISTRY_REPOSITORY = "apps"
CLOUD_SQL_INSTANCE = f"{PROJECT}:{REGION}:db-1"
DATABASE = "hiscores"
DATABASE_USER = "hiscores"
SERVICE_ACCOUNT_NAME = "hiscores-api-service"
SERVICE_ACCOUNT = f"{SERVICE_ACCOUNT_NAME}@{PROJECT}.iam.gserviceaccount.com"
DEPLOYER_ACCOUNT_NAME = "hiscores-deployer"
DEPLOYER_ACCOUNT = f"{DEPLOYER_ACCOUNT_NAME}@{PROJECT}.iam.gserviceaccount.com"
SERVICE_URL = "https://hiscores.pellicciotta.com"
SERVICE_PORT = 8080
GITHUB_REPOSITORY = "gpellicciotta/hiscores"
WORKLOAD_POOL = "github"
WORKLOAD_PROVIDER = "github-hiscores"
DOCKER_CONTEXT = "server/build/docker"
ENVIRONMENT_FILE = "server/build/cloud-run-environment.yaml"
ALREADY_EXISTS = "ALREADY_EXISTS"
REQUIRED_APIS = (
    "run.googleapis.com",
    "sqladmin.googleapis.com",
    "secretmanager.googleapis.com",
    "artifactregistry.googleapis.com",
    "cloudbuild.googleapis.com",
    "iamcredentials.googleapis.com",
)
DEPLOYER_ROLES = (
    "roles/run.admin",
    "roles/cloudbuild.builds.editor",
    "roles/artifactregistry.writer",
    "roles/serviceusage.serviceUsageConsumer",
    "roles/storage.objectUser",
    "roles/logging.viewer",
)

#: Secret Manager secrets, named like the environment variable that carries each of them.
SECRET_NAMES = ("HISCORES_DB_PASSWORD", "HISCORES_AUTH_APP_SECRET")


def image_tag(version: str, project: str = PROJECT, region: str = REGION) -> str:
    """Return the Artifact Registry image tag for `version`."""
    return f"{region}-docker.pkg.dev/{project}/{REGISTRY_REPOSITORY}/hiscores:{version}"


def environment_variables() -> dict[str, str]:
    """Return the non-secret environment variables of the service and the upgrade job.

    The database user signs in with `caching_sha2_password`. Once the server's cache is empty, the driver needs the
    server's public key, and fetches it only with `allowPublicKeyRetrieval`. The `/cloudsql` socket encrypts that exchange.
    """
    return {
        "HISCORES_ENVIRONMENT": "production",
        "HISCORES_BASE_URL": f"{SERVICE_URL}/api",
        "HISCORES_AUTH_BASE_URL": "https://auth.pellicciotta.com",
        "HISCORES_AUTH_APP_NAME": "hiscores",
        "HISCORES_DB_USER": DATABASE_USER,
        "HISCORES_DB_JDBC_URL": (
            f"jdbc:mariadb://localhost/{DATABASE}?localSocket=/cloudsql/{CLOUD_SQL_INSTANCE}&allowPublicKeyRetrieval=true"
        ),
        "JAVA_TOOL_OPTIONS": "-Xmx256M",
    }


def secret_bindings() -> dict[str, str]:
    """Return the secret-backed environment variables as `{{variable}}: {{secret}}:{{version}}`."""
    return {name: f"{name}:latest" for name in SECRET_NAMES}


def write_environment_file(root: Path) -> Path:
    """Write the environment variables to `ENVIRONMENT_FILE` below `root` for `--env-vars-file`, and return its path.

    A file, because `gcloud.cmd` on Windows hands its arguments to `cmd.exe`, which reads the `&` of the JDBC URL as a
    command separator. The content is JSON, which is also valid YAML.
    """
    path = root / ENVIRONMENT_FILE
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(environment_variables(), indent=2) + "\n", encoding="utf-8")
    return path


def format_secret_bindings(bindings: Mapping[str, str] | None = None) -> str:
    """Format the Secret Manager bindings as comma-separated `VARIABLE=SECRET:VERSION` pairs."""
    bindings = secret_bindings() if bindings is None else bindings
    return ",".join(f"{name}={reference}" for name, reference in bindings.items())


def _scope(project: str, region: str) -> list[str]:
    return [f"--region={region}", f"--project={project}"]


def build_deploy_service_cmd(gcloud: str, image: str, project: str = PROJECT, region: str = REGION) -> list[str]:
    """Build the `gcloud run deploy` command of the production service."""
    return [
        gcloud,
        "run",
        "deploy",
        SERVICE,
        "--platform=managed",
        *_scope(project, region),
        f"--image={image}",
        f"--service-account={SERVICE_ACCOUNT}",
        f"--set-cloudsql-instances={CLOUD_SQL_INSTANCE}",
        f"--port={SERVICE_PORT}",
        "--cpu=1",
        "--memory=512Mi",
        "--min-instances=0",
        "--max-instances=2",
        "--cpu-boost",
        "--allow-unauthenticated",
        f"--env-vars-file={ENVIRONMENT_FILE}",
        f"--set-secrets={format_secret_bindings()}",
    ]


def build_deploy_job_cmd(gcloud: str, image: str, project: str = PROJECT, region: str = REGION) -> list[str]:
    """Build the `gcloud run jobs deploy` command of the job that runs `upgrade-repository`."""
    return [
        gcloud,
        "run",
        "jobs",
        "deploy",
        UPGRADE_JOB,
        *_scope(project, region),
        f"--image={image}",
        f"--service-account={SERVICE_ACCOUNT}",
        f"--set-cloudsql-instances={CLOUD_SQL_INSTANCE}",
        "--cpu=1",
        "--memory=512Mi",
        "--max-retries=0",
        "--task-timeout=600s",
        "--args=upgrade-repository",
        f"--env-vars-file={ENVIRONMENT_FILE}",
        f"--set-secrets={format_secret_bindings()}",
    ]


def build_execute_job_cmd(gcloud: str, project: str = PROJECT, region: str = REGION) -> list[str]:
    """Build the `gcloud run jobs execute` command that runs the schema upgrade and waits for it."""
    return [gcloud, "run", "jobs", "execute", UPGRADE_JOB, *_scope(project, region), "--wait"]


def build_route_traffic_cmd(gcloud: str, project: str = PROJECT, region: str = REGION) -> list[str]:
    """Build the command that sends all traffic to the latest revision."""
    return [gcloud, "run", "services", "update-traffic", SERVICE, "--to-latest", *_scope(project, region)]


def build_rollback_cmd(gcloud: str, revision: str, project: str = PROJECT, region: str = REGION) -> list[str]:
    """Build the command that pins all traffic to `revision`."""
    return [gcloud, "run", "services", "update-traffic", SERVICE, f"--to-revisions={revision}=100", *_scope(project, region)]


@dataclass
class DeployState:
    """The Cloud Run revisions seen by one deploy, kept for the verification and the rollback."""

    previous_revision: str = ""
    new_revision: str = ""


class PlannedActionStep(DeployStep):
    """An action step whose plan line shows the command it is expected to run."""

    def __init__(self, name: str, action: Callable[[DeployContext], bool], plan: str) -> None:
        """Create the step with its action and the text that the plan shows."""
        super().__init__(name, action=action)
        object.__setattr__(self, "plan", plan)

    def describe(self) -> str:
        """Return the step name followed by its planned command."""
        return f"{self.name}: {self.plan}"


def get_active_revision(gcloud: str, root: Path, project: str = PROJECT, region: str = REGION) -> str:
    """Return the revision that serves the traffic, or an empty string when there is none."""
    code, out = capture_command(
        [
            gcloud,
            "run",
            "services",
            "describe",
            SERVICE,
            *_scope(project, region),
            "--format=value(status.traffic[0].revisionName)",
        ],
        root,
    )
    return out.strip() if code == 0 else ""


def resolve_live_url(gcloud: str, root: Path, project: str = PROJECT, region: str = REGION) -> str:
    """Return the `run.app` URL of the service, which answers before the custom domain is mapped, else `SERVICE_URL`."""
    code, out = capture_command(
        [gcloud, "run", "services", "describe", SERVICE, *_scope(project, region), "--format=value(status.url)"], root
    )
    return out.strip() if code == 0 and out.strip() else SERVICE_URL


def build_deploy_steps(
    gcloud: str, version: str, state: DeployState, project: str = PROJECT, region: str = REGION
) -> list[DeployStep]:
    """Return the ordered deploy steps for `version`: image, upgrade job, schema upgrade, service, and traffic.

    The steps build from the deploy root, which is this checkout or the temporary worktree of the release tag.
    The schema upgrade runs before the service, so a failed upgrade leaves the previous revision serving.
    """
    image = image_tag(version, project, region)
    latest = image_tag("latest", project, region)
    wrapper = "gradlew.bat" if sys.platform == "win32" else "gradlew"

    def build_docker_context(context: DeployContext) -> bool:
        command = [str(Path(context.root) / wrapper), "--console=plain", ":server:dockerBuildContext"]
        return context.project.runner(command, Path(context.root), context.logger) == 0

    def write_environment(context: DeployContext) -> bool:
        context.logger.info(f"Wrote {write_environment_file(Path(context.root))}")
        return True

    def record_previous_revision(context: DeployContext) -> bool:
        state.previous_revision = get_active_revision(gcloud, Path(context.root), project, region)
        context.logger.info(f"Currently active production revision: {state.previous_revision or 'none'}")
        return True

    def route_traffic(context: DeployContext) -> bool:
        # A failed routing is not fatal: the verification still checks, and on failure rolls back, whatever serves traffic
        if not context.project.run_command(build_route_traffic_cmd(gcloud, project, region)):
            context.logger.warning("Could not route traffic to the latest revision; verifying whatever serves production.")
        return True

    def record_new_revision(context: DeployContext) -> bool:
        state.new_revision = get_active_revision(gcloud, Path(context.root), project, region) or f"{SERVICE}-{context.version}"
        context.logger.info(f"Newly active production revision: {state.new_revision}")
        return True

    return [
        PlannedActionStep(
            "build the Docker context",
            action=build_docker_context,
            plan=f"{wrapper} --console=plain :server:dockerBuildContext (with the Gradle wrapper of the deploy root)",
        ),
        DeployStep(
            "build and push the container image",
            command=[gcloud, "builds", "submit", f"--project={project}", f"--tag={image}", DOCKER_CONTEXT],
        ),
        DeployStep("tag the image as latest", command=[gcloud, "artifacts", "docker", "tags", "add", image, latest, "--quiet"]),
        PlannedActionStep("write the environment variables", action=write_environment, plan=ENVIRONMENT_FILE),
        DeployStep("deploy the upgrade job", command=build_deploy_job_cmd(gcloud, image, project, region)),
        DeployStep("migrate the production database", command=build_execute_job_cmd(gcloud, project, region)),
        DeployStep("record the active revision", action=record_previous_revision),
        DeployStep("deploy the service", command=build_deploy_service_cmd(gcloud, image, project, region)),
        DeployStep("route traffic to the latest revision", action=route_traffic),
        DeployStep("record the new revision", action=record_new_revision),
    ]


def fetch_status(url: str, *, timeout_seconds: float = 10.0) -> dict | None:
    """Return the JSON of `GET {{url}}/api/status`, or `None` when the server does not answer."""
    try:
        with urllib.request.urlopen(f"{url.rstrip('/')}/api/status", timeout=timeout_seconds) as response:  # noqa: S310
            return json.loads(response.read().decode("utf-8"))
    except (OSError, ValueError):
        return None


def status_matches(status: Mapping | None, version: str) -> bool:
    """Return whether a status answer shows a running server of `version` with a connected, versioned repository."""
    return bool(
        status
        and str(status.get("version", "")).split("+")[0] == version
        and status.get("status") == "running"
        and status.get("repository-status") == "connected"
        and status.get("repository-version")
    )


def build_verify_deployment(
    gcloud: str,
    state: DeployState,
    *,
    fetch: Callable[[str], dict | None] = fetch_status,
    url: str | None = None,
    attempts: int = 6,
    delay_seconds: float = 10.0,
    sleep: Callable[[float], None] = time.sleep,
) -> Callable[[DeployContext], bool]:
    """Return the post-deploy check, which rolls traffic back to the previous revision when it fails.

    The check polls `GET /api/status` until it shows the deployed version, a running server, and a connected repository.
    """

    def verify(context: DeployContext) -> bool:
        project = context.project
        target = url or resolve_live_url(gcloud, Path(context.root))
        context.logger.info(f"Checking {target}/api/status for version {context.version}...")
        for attempt in range(attempts):
            if attempt:
                sleep(delay_seconds)
            if status_matches(fetch(target), context.version):
                context.logger.info(f"Production serves v{context.version} as revision {state.new_revision or 'unknown'}.")
                return True
        context.logger.error(f"{target}/api/status never showed a healthy v{context.version}.")
        if state.previous_revision:
            context.logger.warning(f"Rolling production traffic back to revision {state.previous_revision}...")
            if project.run_command(build_rollback_cmd(gcloud, state.previous_revision)):
                context.logger.warning("Rolled back; the schema upgrade stays applied, as it only adds to the schema.")
            else:
                context.logger.error(f"Rollback to revision {state.previous_revision} failed.")
        else:
            context.logger.warning("No previous revision was recorded, so there is nothing to roll back to.")
        return False

    return verify


@dataclass(frozen=True)
class SetupStep:
    """One `gcloud` command of the one-time project setup.

    Attributes:
        name: Short name shown in the plan.
        command: The command; it never holds a secret value.
        tolerated: Text, or several alternatives, in the output of a failed command that counts as success, such as `ALREADY_EXISTS`.
        secret_prompt: When set, the operator types a secret at this prompt, and it reaches the command through stdin.
        interactive: The command prompts the operator itself, so it runs with inherited input and output.
    """

    name: str
    command: tuple[str, ...]
    tolerated: str | tuple[str, ...] | None = None
    secret_prompt: str | None = None
    interactive: bool = False

    def describe(self) -> str:
        """Return the step name followed by its command line."""
        return f"{self.name}: {subprocess.list2cmdline(self.command)}"


def build_setup_steps(
    gcloud: str,
    *,
    credentials: bool = False,
    project_number: str = "{{project-number}}",
    project: str = PROJECT,
    region: str = REGION,
) -> list[SetupStep]:
    """Return the ordered, repeatable setup steps of the GCP project.

    They enable the APIs, create the registry repository, the runtime service account and its access to Cloud SQL
    and Secret Manager, the database, the empty secrets, and the GitHub deployer with Workload Identity Federation.
    With `credentials`, they also create the database user and store the typed secrets as secret versions.
    """

    def step(name: str, *command: str, tolerated: str | tuple[str, ...] | None = ALREADY_EXISTS, **kwargs) -> SetupStep:
        return SetupStep(name, tuple(command), tolerated=tolerated, **kwargs)

    member = f"serviceAccount:{SERVICE_ACCOUNT}"
    deployer = f"serviceAccount:{DEPLOYER_ACCOUNT}"
    pool = f"projects/{project_number}/locations/global/workloadIdentityPools/{WORKLOAD_POOL}"
    principal = f"principalSet://iam.googleapis.com/{pool}/attribute.repository/{GITHUB_REPOSITORY}"
    steps = [
        step("enable the APIs", gcloud, "services", "enable", *REQUIRED_APIS, f"--project={project}", tolerated=None),
        step(
            "create the Docker repository",
            gcloud,
            "artifacts",
            "repositories",
            "create",
            REGISTRY_REPOSITORY,
            "--repository-format=docker",
            f"--location={region}",
            f"--project={project}",
        ),
        step(
            "create the runtime service account",
            gcloud,
            "iam",
            "service-accounts",
            "create",
            SERVICE_ACCOUNT_NAME,
            "--display-name=Hiscores API service",
            f"--project={project}",
        ),
        step(
            "let the runtime service account use Cloud SQL",
            gcloud,
            "projects",
            "add-iam-policy-binding",
            project,
            f"--member={member}",
            "--role=roles/cloudsql.client",
            "--condition=None",
            tolerated=None,
        ),
        step(
            "create the database",
            gcloud,
            "sql",
            "databases",
            "create",
            DATABASE,
            f"--instance={CLOUD_SQL_INSTANCE.split(':')[-1]}",
            "--charset=utf8mb4",
            "--collation=utf8mb4_bin",
            f"--project={project}",
            tolerated=(ALREADY_EXISTS, "database exists"),
        ),
    ]
    for secret in SECRET_NAMES:
        steps.append(
            step(
                f"create the secret {secret}",
                gcloud,
                "secrets",
                "create",
                secret,
                "--replication-policy=automatic",
                f"--project={project}",
            )
        )
        steps.append(
            step(
                f"let the runtime service account read {secret}",
                gcloud,
                "secrets",
                "add-iam-policy-binding",
                secret,
                f"--member={member}",
                "--role=roles/secretmanager.secretAccessor",
                f"--project={project}",
                tolerated=None,
            )
        )
    steps += [
        step(
            "create the deployer service account",
            gcloud,
            "iam",
            "service-accounts",
            "create",
            DEPLOYER_ACCOUNT_NAME,
            "--display-name=Hiscores deployer",
            f"--project={project}",
        ),
        *(
            step(
                f"grant the deployer {role}",
                gcloud,
                "projects",
                "add-iam-policy-binding",
                project,
                f"--member={deployer}",
                f"--role={role}",
                "--condition=None",
                tolerated=None,
            )
            for role in DEPLOYER_ROLES
        ),
        step(
            "let the deployer act as the runtime service account",
            gcloud,
            "iam",
            "service-accounts",
            "add-iam-policy-binding",
            SERVICE_ACCOUNT,
            f"--member={deployer}",
            "--role=roles/iam.serviceAccountUser",
            f"--project={project}",
            tolerated=None,
        ),
        step(
            "create the GitHub workload identity pool",
            gcloud,
            "iam",
            "workload-identity-pools",
            "create",
            WORKLOAD_POOL,
            "--location=global",
            f"--project={project}",
        ),
        step(
            "create the GitHub workload identity provider",
            gcloud,
            "iam",
            "workload-identity-pools",
            "providers",
            "create-oidc",
            WORKLOAD_PROVIDER,
            f"--workload-identity-pool={WORKLOAD_POOL}",
            "--location=global",
            "--issuer-uri=https://token.actions.githubusercontent.com",
            "--attribute-mapping=google.subject=assertion.sub,attribute.repository=assertion.repository",
            f"--attribute-condition=assertion.repository=='{GITHUB_REPOSITORY}'",
            f"--project={project}",
        ),
        step(
            "let the repository impersonate the deployer",
            gcloud,
            "iam",
            "service-accounts",
            "add-iam-policy-binding",
            DEPLOYER_ACCOUNT,
            f"--member={principal}",
            "--role=roles/iam.workloadIdentityUser",
            f"--project={project}",
            tolerated=None,
        ),
    ]
    if credentials:
        instance = f"--instance={CLOUD_SQL_INSTANCE.split(':')[-1]}"
        steps.append(
            step(
                "create the database user",
                gcloud,
                "sql",
                "users",
                "create",
                DATABASE_USER,
                instance,
                "--host=%",
                f"--project={project}",
                tolerated=(ALREADY_EXISTS, "user exists", "Error 1396"),
            )
        )
        steps.append(
            step(
                "set the database user's password (prompts for it)",
                gcloud,
                "sql",
                "users",
                "set-password",
                DATABASE_USER,
                instance,
                "--host=%",
                "--prompt-for-password",
                f"--project={project}",
                tolerated=None,
                interactive=True,
            )
        )
        for secret in SECRET_NAMES:
            steps.append(
                step(
                    f"store a new version of {secret}",
                    gcloud,
                    "secrets",
                    "versions",
                    "add",
                    secret,
                    "--data-file=-",
                    f"--project={project}",
                    tolerated=None,
                    secret_prompt=f"Value of {secret} (input stays hidden): ",
                )
            )
    return steps


Runner = Callable[..., tuple[int, str]]


def _tolerates(step: SetupStep, output: str) -> bool:
    """Tell whether the output of a failed step holds one of the texts that the step tolerates."""
    if not step.tolerated:
        return False
    texts = (step.tolerated,) if isinstance(step.tolerated, str) else step.tolerated
    return any(_squash(text) in _squash(output) for text in texts)


def _squash(text: str) -> str:
    """Lowercase `text` and keep only letters and digits, so `ALREADY_EXISTS` matches `already exists`."""
    return "".join(ch for ch in text.lower() if ch.isalnum())


def run_command_with_input(argv: Sequence[str], input_text: str | None = None) -> tuple[int, str]:
    """Run a command, optionally feeding `input_text` to its standard input, and return its exit code and output."""
    result = subprocess.run(
        [str(part) for part in argv],
        input=input_text,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    return result.returncode, (result.stdout + result.stderr).strip()


def run_interactive(argv: Sequence[str]) -> tuple[int, str]:
    """Run a command that prompts the operator, with inherited standard input and output."""
    return subprocess.run([str(part) for part in argv], check=False).returncode, ""


def run_setup(
    steps: Sequence[SetupStep],
    *,
    runner: Runner = run_command_with_input,
    prompt: Callable[[str], str],
    logger,
    dry_run: bool = False,
    interactive_runner: Callable[[Sequence[str]], tuple[int, str]] = run_interactive,
) -> bool:
    """Run the setup steps in order, stopping at the first failure that the step does not tolerate."""
    if dry_run:
        for number, step in enumerate(steps, 1):
            logger.info(f"[dry-run] {number}. {step.describe()}")
        logger.info("[dry-run] Nothing was changed in the GCP project.")
        return True
    for step in steps:
        logger.info(f"Setup step: {step.name}")
        if step.interactive:
            code, output = interactive_runner(step.command)
        else:
            secret = prompt(step.secret_prompt) if step.secret_prompt else None
            code, output = runner(step.command, input_text=secret)
        if code == 0:
            continue
        if _tolerates(step, output):
            logger.info(f"Already set up: {step.name}")
            continue
        logger.error(f"Setup step failed: {step.name}\n{output}")
        return False
    logger.info("The GCP project is set up.")
    return True


def resolve_gcloud() -> str:
    """Return the `gcloud` executable, or its bare name so that only a command that needs it fails when it is missing."""
    return shutil.which("gcloud") or shutil.which("gcloud.cmd") or "gcloud"
