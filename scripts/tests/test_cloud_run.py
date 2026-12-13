import json
from pathlib import Path

import cloud_run
from cloud_run import DeployState

GCLOUD = "gcloud"
IMAGE = "europe-west1-docker.pkg.dev/pellicciotta-apps/apps/hiscores:0.2.0"


class Logger:
    def __init__(self):
        self.messages = []

    def __getattr__(self, name):
        return lambda message, *args, **kwargs: self.messages.append((name, message))


class FakeProject:
    """Records the commands that the deploy steps and the setup run through the project runner."""

    def __init__(self, fail_on=None):
        self.calls = []
        self.fail_on = fail_on
        self.root = "."

    def run_command(self, argv, *args, **kwargs):
        self.calls.append(list(argv))
        return not (self.fail_on and self.fail_on in " ".join(argv))


def option(argv, prefix):
    return next(arg for arg in argv if arg.startswith(prefix))


def test_image_tag_names_the_artifact_registry_repository():
    assert cloud_run.image_tag("0.2.0") == IMAGE
    assert cloud_run.image_tag("latest").endswith("/hiscores:latest")


def test_environment_variables_configure_production_without_any_secret():
    env = cloud_run.environment_variables()

    assert env["HISCORES_ENVIRONMENT"] == "production"
    assert env["HISCORES_BASE_URL"] == "https://hiscores.pellicciotta.com/api"
    assert env["HISCORES_AUTH_APP_NAME"] == "hiscores"
    assert env["HISCORES_DB_USER"] == "hiscores"
    assert env["HISCORES_DB_JDBC_URL"] == (
        "jdbc:mariadb://localhost/hiscores?localSocket=/cloudsql/pellicciotta-apps:europe-west1:db-1&allowPublicKeyRetrieval=true"
    )
    assert not set(env) & set(cloud_run.secret_bindings())


def test_secrets_bind_the_latest_secret_manager_version_by_name():
    assert cloud_run.secret_bindings() == {
        "HISCORES_DB_PASSWORD": "HISCORES_DB_PASSWORD:latest",
        "HISCORES_AUTH_APP_SECRET": "HISCORES_AUTH_APP_SECRET:latest",
    }


def test_environment_file_holds_every_variable_unchanged_as_text(tmp_path):
    path = cloud_run.write_environment_file(tmp_path)

    assert path == tmp_path / cloud_run.ENVIRONMENT_FILE
    written = json.loads(path.read_text(encoding="utf-8"))
    assert written == cloud_run.environment_variables()
    assert all(isinstance(value, str) for value in written.values())


def test_deploy_commands_read_the_environment_file_and_hold_no_shell_metacharacter():
    for argv in (cloud_run.build_deploy_service_cmd(GCLOUD, IMAGE), cloud_run.build_deploy_job_cmd(GCLOUD, IMAGE)):
        assert f"--env-vars-file={cloud_run.ENVIRONMENT_FILE}" in argv
        assert not any(arg.startswith("--set-env-vars") for arg in argv)
        assert not set("".join(argv)) & set('|&<>^%"')


def test_environment_file_step_writes_into_the_deploy_root(tmp_path):
    steps = cloud_run.build_deploy_steps(GCLOUD, "0.2.0", DeployState())
    step = next(step for step in steps if step.name == "write the environment variables")
    context = type("Context", (), {"project": FakeProject(), "version": "0.2.0", "logger": Logger(), "root": tmp_path})()

    assert step.action(context) is True
    assert (tmp_path / cloud_run.ENVIRONMENT_FILE).is_file()


def test_service_command_deploys_the_image_with_cloud_sql_secrets_and_the_service_port():
    argv = cloud_run.build_deploy_service_cmd(GCLOUD, IMAGE)

    assert argv[:4] == [GCLOUD, "run", "deploy", "hiscores"]
    assert f"--image={IMAGE}" in argv
    assert "--region=europe-west1" in argv
    assert "--project=pellicciotta-apps" in argv
    assert "--port=8080" in argv
    assert "--allow-unauthenticated" in argv
    assert "--set-cloudsql-instances=pellicciotta-apps:europe-west1:db-1" in argv
    assert "--service-account=hiscores-api-service@pellicciotta-apps.iam.gserviceaccount.com" in argv
    assert option(argv, "--set-secrets=") == (
        "--set-secrets=HISCORES_DB_PASSWORD=HISCORES_DB_PASSWORD:latest,HISCORES_AUTH_APP_SECRET=HISCORES_AUTH_APP_SECRET:latest"
    )


def test_job_command_runs_upgrade_repository_with_the_same_image_and_secrets():
    argv = cloud_run.build_deploy_job_cmd(GCLOUD, IMAGE)

    assert argv[:5] == [GCLOUD, "run", "jobs", "deploy", "hiscores-upgrade"]
    assert "--args=upgrade-repository" in argv
    assert "--set-cloudsql-instances=pellicciotta-apps:europe-west1:db-1" in argv
    assert "--max-retries=0" in argv
    assert "--set-secrets=" + cloud_run.format_secret_bindings() in argv


def test_execute_command_waits_for_the_upgrade_job():
    argv = cloud_run.build_execute_job_cmd(GCLOUD)

    assert argv[:5] == [GCLOUD, "run", "jobs", "execute", "hiscores-upgrade"]
    assert "--wait" in argv


def test_rollback_command_pins_all_traffic_to_a_revision():
    argv = cloud_run.build_rollback_cmd(GCLOUD, "hiscores-00007-abc")

    assert argv[:5] == [GCLOUD, "run", "services", "update-traffic", "hiscores"]
    assert "--to-revisions=hiscores-00007-abc=100" in argv


def test_deploy_steps_build_push_migrate_then_deploy_in_order():
    steps = cloud_run.build_deploy_steps(GCLOUD, "0.2.0", DeployState())

    assert [step.name for step in steps] == [
        "build the Docker context",
        "build and push the container image",
        "tag the image as latest",
        "write the environment variables",
        "deploy the upgrade job",
        "migrate the production database",
        "record the active revision",
        "deploy the service",
        "route traffic to the latest revision",
        "record the new revision",
    ]


def test_deploy_step_plans_name_the_commands_they_run():
    plans = [step.describe() for step in cloud_run.build_deploy_steps(GCLOUD, "0.2.0", DeployState())]

    assert any("builds submit" in plan and f"--tag={IMAGE}" in plan and "server/build/docker" in plan for plan in plans)
    assert any(":server:dockerBuildContext" in plan for plan in plans)
    assert any("jobs execute" in plan for plan in plans)


def test_no_deploy_step_carries_a_secret_value():
    plans = " ".join(step.describe() for step in cloud_run.build_deploy_steps(GCLOUD, "0.2.0", DeployState()))

    assert "--password" not in plans
    assert "HISCORES_DB_PASSWORD:latest" in plans


def test_verify_accepts_a_running_server_of_the_deployed_version_with_a_connected_repository():
    status = {"version": "0.2.0+abc1234", "status": "running", "repository-status": "connected", "repository-version": "0.1"}
    verify = cloud_run.build_verify_deployment(
        GCLOUD, DeployState(), fetch=lambda url: status, url="https://x.example", sleep=lambda seconds: None
    )
    context = type("Context", (), {"project": FakeProject(), "version": "0.2.0", "logger": Logger(), "root": "."})()

    assert verify(context) is True


def test_verify_rolls_back_to_the_previous_revision_when_the_version_differs():
    status = {"version": "0.1.0", "status": "running", "repository-status": "connected", "repository-version": "0.1"}
    state = DeployState(previous_revision="hiscores-00006-xyz")
    project = FakeProject()
    verify = cloud_run.build_verify_deployment(
        GCLOUD, state, fetch=lambda url: status, url="https://x.example", sleep=lambda seconds: None
    )
    context = type("Context", (), {"project": project, "version": "0.2.0", "logger": Logger(), "root": "."})()

    assert verify(context) is False
    assert any("--to-revisions=hiscores-00006-xyz=100" in " ".join(call) for call in project.calls)


def test_verify_fails_without_rollback_when_there_is_no_previous_revision():
    project = FakeProject()
    verify = cloud_run.build_verify_deployment(
        GCLOUD, DeployState(), fetch=lambda url: None, url="https://x.example", sleep=lambda seconds: None
    )
    context = type("Context", (), {"project": project, "version": "0.2.0", "logger": Logger(), "root": "."})()

    assert verify(context) is False
    assert project.calls == []


def test_verify_rejects_a_server_whose_repository_is_not_connected():
    status = {"version": "0.2.0", "status": "running", "repository-status": "not connected", "repository-version": None}
    verify = cloud_run.build_verify_deployment(
        GCLOUD, DeployState(), fetch=lambda url: status, url="https://x.example", sleep=lambda seconds: None
    )
    context = type("Context", (), {"project": FakeProject(), "version": "0.2.0", "logger": Logger(), "root": "."})()

    assert verify(context) is False


def test_setup_steps_prepare_registry_service_account_database_secrets_and_access():
    steps = cloud_run.build_setup_steps(GCLOUD)
    commands = [" ".join(step.command) for step in steps]

    assert any("services enable" in command and "secretmanager.googleapis.com" in command for command in commands)
    assert any("artifacts repositories create apps" in command for command in commands)
    assert any("service-accounts create hiscores-api-service" in command for command in commands)
    assert any("roles/cloudsql.client" in command for command in commands)
    assert any("sql databases create hiscores" in command and "--collation=utf8mb4_bin" in command for command in commands)
    for secret in cloud_run.secret_bindings():
        assert any(f"secrets create {secret}" in command for command in commands)
        assert any(
            f"secrets add-iam-policy-binding {secret}" in command and "roles/secretmanager.secretAccessor" in command
            for command in commands
        )


def test_setup_tolerates_resources_that_already_exist():
    steps = cloud_run.build_setup_steps(GCLOUD)
    creates = [step for step in steps if "create" in step.command]

    assert creates
    assert all(
        "ALREADY_EXISTS" in ((step.tolerated,) if isinstance(step.tolerated, str) else step.tolerated or ()) for step in creates
    )


def test_setup_never_puts_a_password_on_a_command_line():
    steps = cloud_run.build_setup_steps(GCLOUD, credentials=True)
    commands = [" ".join(step.command) for step in steps]

    assert not any("--password=" in command for command in commands)
    assert any("sql users create hiscores" in command and "--prompt-for-password" not in command for command in commands)
    assert any("sql users set-password hiscores" in command and "--prompt-for-password" in command for command in commands)
    assert commands.index(next(c for c in commands if "sql users create" in c)) < commands.index(
        next(c for c in commands if "sql users set-password" in c)
    )
    versions = [step for step in steps if "versions" in step.command]
    assert len(versions) == len(cloud_run.secret_bindings())
    assert all("--data-file=-" in step.command and step.secret_prompt for step in versions)


def test_setup_without_credentials_omits_the_user_and_the_secret_values():
    commands = [" ".join(step.command) for step in cloud_run.build_setup_steps(GCLOUD)]

    assert not any("sql users" in command or "versions add" in command for command in commands)


def test_setup_grants_the_github_deployer_through_workload_identity_federation():
    commands = [" ".join(step.command) for step in cloud_run.build_setup_steps(GCLOUD, project_number="123456")]

    assert any("workload-identity-pools create github" in command for command in commands)
    assert any(
        "providers create-oidc github-hiscores" in command and "assertion.repository=='gpellicciotta/hiscores'" in command
        for command in commands
    )
    assert any(
        "roles/iam.workloadIdentityUser" in command
        and "principalSet://iam.googleapis.com/projects/123456/locations/global/workloadIdentityPools/github/attribute.repository/gpellicciotta/hiscores"
        in command
        for command in commands
    )
    for role in ("roles/run.admin", "roles/cloudbuild.builds.editor", "roles/artifactregistry.writer"):
        assert any(role in command for command in commands)


def test_run_setup_feeds_secret_prompts_through_stdin_and_skips_tolerated_failures():
    calls = []

    def runner(argv, input_text=None):
        calls.append((list(argv), input_text))
        return (1, "ERROR: ALREADY_EXISTS: exists") if "create" in argv else (0, "")

    steps = cloud_run.build_setup_steps(GCLOUD, credentials=True)

    ok = cloud_run.run_setup(
        steps, runner=runner, prompt=lambda text: "s3cret", logger=Logger(), interactive_runner=lambda argv: (0, "")
    )

    assert ok is True
    versions = [(argv, text) for argv, text in calls if "versions" in argv]
    assert versions and all(text == "s3cret" for _, text in versions)
    assert all("s3cret" not in " ".join(argv) for argv, _ in calls)


def test_run_setup_stops_at_a_real_failure():
    calls = []

    def runner(argv, input_text=None):
        calls.append(list(argv))
        return (1, "ERROR: PERMISSION_DENIED") if "enable" in argv else (0, "")

    ok = cloud_run.run_setup(cloud_run.build_setup_steps(GCLOUD), runner=runner, prompt=lambda text: "", logger=Logger())

    assert ok is False
    assert len(calls) == 1


def test_run_setup_accepts_every_wording_of_an_existing_database_user():
    for wording in ("HTTPError 409: The Cloud SQL user already exists.", "reason: alreadyExists", "ALREADY_EXISTS"):
        calls = []

        def runner(argv, input_text=None):
            calls.append(list(argv))
            return (1, f"ERROR: {wording}") if "create" in argv else (0, "")

        ok = cloud_run.run_setup(
            cloud_run.build_setup_steps(GCLOUD, credentials=True),
            runner=runner,
            prompt=lambda text: "s3cret",
            logger=Logger(),
            interactive_runner=lambda argv: (0, ""),
        )

        assert ok is True, wording


def test_run_setup_accepts_the_wording_that_cloud_sql_uses_for_an_existing_database():
    message = "ERROR: (gcloud.sql.databases.create) HTTPError 400: Invalid request: couldn't create database: Error 1007 (HY000): Can't create database 'hiscores'; database exists."
    calls = []

    def runner(argv, input_text=None):
        calls.append(list(argv))
        return (1, message) if "databases" in argv else (0, "")

    ok = cloud_run.run_setup(cloud_run.build_setup_steps(GCLOUD), runner=runner, prompt=lambda text: "", logger=Logger())

    assert ok is True
    assert any("secrets" in argv for argv in calls)


def test_setting_the_database_password_is_interactive_and_never_tolerated():
    steps = cloud_run.build_setup_steps(GCLOUD, credentials=True)
    step = next(step for step in steps if "set-password" in step.command)

    assert step.interactive is True
    assert step.tolerated is None


def test_setup_dry_run_lists_every_command_without_running_one():
    runner_calls = []
    logger = Logger()

    ok = cloud_run.run_setup(
        cloud_run.build_setup_steps(GCLOUD),
        runner=lambda argv, input_text=None: runner_calls.append(argv) or (0, ""),
        prompt=lambda text: "",
        logger=logger,
        dry_run=True,
    )

    assert ok is True
    assert runner_calls == []
    assert any("[dry-run]" in message for _, message in logger.messages)


ROOT = Path(__file__).resolve().parents[2]


def test_dockerfile_listens_on_the_port_that_the_service_declares_and_starts_the_server():
    dockerfile = (ROOT / "server" / "Dockerfile").read_text(encoding="utf-8")

    assert f"ENV HISCORES_PORT={cloud_run.SERVICE_PORT}" in dockerfile
    assert f"EXPOSE {cloud_run.SERVICE_PORT}" in dockerfile
    assert 'ENTRYPOINT ["/app/bin/hiscores"]' in dockerfile
    assert 'CMD ["start"]' in dockerfile
    assert "FROM eclipse-temurin:25-jre" in dockerfile


def test_deploy_workflow_runs_the_devops_deploy_with_keyless_google_sign_in():
    workflow = (ROOT / "scripts" / ".." / ".github" / "workflows" / "deploy.yml").read_text(encoding="utf-8")

    assert "workflow_dispatch" in workflow
    assert "google-github-actions/auth@v3" in workflow
    assert "id-token: write" in workflow
    assert 'scripts/devops.py deploy "$VERSION" --yes' in workflow
    assert "credentials_json" not in workflow
