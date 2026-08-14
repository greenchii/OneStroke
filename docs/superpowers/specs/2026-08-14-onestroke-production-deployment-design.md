# OneStroke Production Deployment Design

## Objective

Add production deployment automation for the already completed and locally
verified OneStroke application. Replace manual ZIP/JAR uploads with a manually
triggered GitHub Actions deployment to `onestroke.cn`.

This work does not redesign or add frontend, backend, model-integration, API,
database, or product behavior. The current application source is an immutable
release input except for removing local-only secrets before it is committed.

The deployed website must behave like the verified local environment:

- the notebook's first-practice action opens lesson `103`;
- lesson `103` is always Ouyang Xun regular script, target character `亮`;
- the browser calls the OneStroke Java backend rather than the model service;
- the Java backend reads the production model URL and API key from
  `/etc/onestroke.env` and sends the supported model course ID
  `ouyang_xun_regular_100_beta`;
- model configuration and all other secrets stay server-side.

## Current Production Topology

- Domain: `onestroke.cn` and `www.onestroke.cn`
- Nginx frontend root: `/opt/onestroke/frontend/dist`
- Nginx API upstream: `http://127.0.0.1:8080/api/`
- Backend service: `onestroke-backend.service`
- Backend JAR:
  `/opt/onestroke/backend/target/onestroke-backend-0.0.1-SNAPSHOT.jar`
- Backend environment file: `/etc/onestroke.env`
- Deployment user: `admin`
- Production model service: external HTTP service called only by the Java
  backend

The deployment must not replace the database, `/etc/onestroke.env`, or user
uploads.

## Chosen Deployment Approach

Use a `workflow_dispatch` GitHub Actions workflow. A maintainer explicitly
clicks **Run workflow** on the `main` branch. The workflow builds and tests on
GitHub-hosted runners, uploads immutable release artifacts over SSH, and asks a
fixed root-owned server script to activate the release.

This design intentionally does not deploy on every push. Development commits
cannot update production until a maintainer manually starts the workflow.

Alternatives rejected:

- Building after `git pull` on production would require Node, Maven, and the
  repository checkout to be trusted build inputs on the live server.
- A self-hosted GitHub runner would hold persistent repository-controlled
  execution privileges on the production host.

## Repository Components

### GitHub Actions workflow

`.github/workflows/deploy-production.yml` will:

1. Allow manual execution only for `main`.
2. Use read-only repository permissions.
3. Apply a production concurrency lock so two releases cannot overlap.
4. Run the complete Maven backend test suite with Java 21.
5. Run the complete frontend Vitest suite with a supported Node version.
6. Build the backend JAR and `frontend/dist`.
7. Package the frontend as `frontend-dist.tar.gz`.
8. Upload both artifacts into a release-specific directory below
   `/home/admin/onestroke-releases/`.
9. Invoke the fixed server deployment command through SSH.
10. Fail the workflow if any remote health check or rollback step fails.

No application secret is required during CI compilation or unit tests. The
workflow must not copy `/etc/onestroke.env` or print remote environment values.

### Server installer

`scripts/install-production-deployer.sh` is a one-time, auditable setup script
run interactively through Alibaba Cloud Workbench. It will install:

- `/usr/local/sbin/deploy-onestroke`, owned by root and not writable by
  `admin`;
- `/etc/sudoers.d/onestroke-deploy`, allowing `admin` to execute only the fixed
  deploy command without a password;
- `/home/admin/onestroke-releases/`, owned by `admin`, as the SSH upload area.

The sudoers rule must not allow arbitrary shell commands, editors, file copy
commands, or unrestricted `systemctl`.

### Production deployment script

`scripts/deploy-onestroke.sh` will be installed as the fixed server command. It
accepts one release directory located under
`/home/admin/onestroke-releases/`, validates that it contains exactly the
expected JAR and frontend archive, and refuses paths outside that root.

The script will:

1. Acquire an exclusive deployment lock.
2. Validate the release files and production paths.
3. Confirm `/etc/onestroke.env` exists without printing its contents.
4. Extract the frontend into a new temporary directory.
5. Back up the active JAR and frontend directory with a timestamp.
6. Atomically activate the new JAR and frontend directory.
7. Restart `onestroke-backend.service`.
8. Wait with bounded retries for the backend health endpoint.
9. Validate the public Nginx frontend response.
10. Validate model service health and authenticated course-catalog access using
    the server-side environment variables while suppressing response headers
    and credentials.
11. Mark the release successful or restore both backups and restart the old
    backend.

Backups and release directories are scoped to OneStroke paths. Cleanup retains
a small fixed number of recent successful backups and never touches the
database, `/etc/onestroke.env`, or uploads.

## Authentication and Secrets

GitHub Actions uses a dedicated SSH key pair created only for deployment. The
public key is installed for the `admin` account. The private key is stored as a
GitHub Actions secret and is never written to the repository.

Required GitHub Actions secrets:

- `ONESTROKE_DEPLOY_HOST`
- `ONESTROKE_DEPLOY_USER`
- `ONESTROKE_DEPLOY_SSH_KEY`
- `ONESTROKE_DEPLOY_KNOWN_HOSTS`

The model URL, model API key, database credentials, JWT secret, and storage
configuration remain only in `/etc/onestroke.env`. Deployment preserves that
file unchanged.

## Commit Scope

The existing completed application changes will be committed after their
current test suites pass and local-only credentials are removed. They are not
modified or redesigned by this deployment work.

The only new implementation scope is:

- the GitHub Actions production workflow;
- the fixed server deployment script;
- the one-time server installer and restricted sudo rule;
- deployment tests and documentation.

All commits exclude:

- `.vscode/`;
- `uploads/` and all user practice images;
- `frontend/dist/` and `backend/target/`;
- API keys, passwords, tokens, and private SSH keys;
- local-only database password defaults.

`backend/src/main/resources/application.yml` may be committed only after its
local database-password change is removed and a secret scan confirms that no
model key or other credential is present.

## Failure Handling and Rollback

The active release is not considered successful until all health checks pass.
If backend startup, frontend validation, model health, or model authentication
fails, the server script restores the previous frontend directory and JAR,
restarts the previous backend, and verifies the restored backend health.

If rollback verification also fails, the workflow reports a hard failure and
keeps both release and backup directories for manual diagnosis. It must not
delete the last known backup.

## Verification

Before the release can be triggered:

- all backend Maven tests pass;
- all frontend Vitest tests pass;
- the frontend production build succeeds;
- secret scanning finds no production key, database password, JWT secret, or
  private SSH material in the staged diff;
- the deployment workflow and shell scripts pass syntax validation.

The automated remote checks cover:

- `onestroke-backend.service` is active;
- `http://127.0.0.1:8080/actuator/health` reports `UP`;
- Nginx serves the newly built frontend at `onestroke.cn`;
- the model health endpoint succeeds;
- the authenticated model course catalog succeeds.

The final human acceptance test logs into `onestroke.cn`, opens the notebook,
clicks the first-practice action, confirms `欧阳询楷书 · 第3课` and `亮`, saves a real practice image, and confirms that AI analysis completes
without the unsupported-target-character error.

## Success Criteria

- A maintainer can publish `main` from GitHub with one manual workflow run.
- A failed release automatically restores the previous working version.
- Production secrets remain only on the server or in encrypted GitHub SSH
  connection secrets.
- `onestroke.cn` matches the locally verified first-practice behavior.
- A real Ouyang Xun `亮` practice request is accepted and analyzed by the newly
  configured model service.
