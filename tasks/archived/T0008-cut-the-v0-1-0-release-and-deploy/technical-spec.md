## Technical Specifications

### Scope
Finalize the `v0.1.0` release from `main` once `T0001` through `T0007` are complete, then deploy the release to production on GCP (Cloud Run, Cloud SQL, Secret Manager).
Explicit operator confirmation is required before running `release --yes`, pushing tags, or running `deploy v0.1.0 --yes`.

### Declared Files
- `CHANGELOG.md`
- `gradle.properties`
- `package.json`

### Tests
- Unit test: none (release and deployment task; all application suites run via `python scripts/devops.py check`).
- Integration: Production smoke check verifies `/api/health` reports `v0.1.0` and `/`, `/admin`, and Auth SSO respond cleanly.

Completion check: `python scripts/devops.py check && python scripts/devops.py deploy v0.1.0 --dry-run`
Size estimate: 3 files, 30 lines
