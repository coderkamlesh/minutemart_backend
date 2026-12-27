# MinuteMart Backend — Rollback Runbook (< 2 Minutes)

**Applies to:** `minutemart-backend-mock` (OCI VM, Docker Compose, port `127.0.0.1:8081`) and future production deployments.

## When to Roll Back
Trigger an immediate rollback if any of the following occur after a deployment:
- Post-deploy readiness probe (`http://127.0.0.1:8081/actuator/health/readiness`) fails to return `UP`.
- Sustained HTTP `5xx` spike or startup crash loop (`docker ps` shows `Restarting`).
- Critical regression in checkout, payment, inventory reservation, or auth.

## Step 1 — Identify the Previous Stable Image (30 seconds)
1. Open GitHub → **Actions → Build and Push ARM64 Image to OCIR**.
2. Click the **last green run before the broken deploy**.
3. Copy either:
   - The **Commit SHA Tag** (`<PREVIOUS_SHA>`), or
   - The **Immutable Digest** (`sha256:<PREVIOUS_DIGEST>`) from the **Published Release Artifact** summary.

## Step 2 — Revert the Container on the OCI VM (60 seconds)
SSH into the OCI VM and navigate to the Docker Compose directory for `minutemart-backend-mock`.

### Option A: Pin image by previous Commit SHA or Digest in `docker-compose.yml`
Temporarily replace the `:develop` image tag with the last known good SHA or digest:

```yaml
image: hyd.ocir.io/<OCIR_NAMESPACE>/minutemart/backend:<PREVIOUS_SHA>
# or immutable digest:
# image: hyd.ocir.io/<OCIR_NAMESPACE>/minutemart/backend@sha256:<PREVIOUS_DIGEST>
```

Then pull and recreate only the backend service:

```bash
docker compose pull backend
docker compose up -d --no-deps backend
```

## Step 3 — Verify Service Health (30 seconds)
```bash
curl -fsS http://127.0.0.1:8081/actuator/health/readiness
docker logs --tail 50 minutemart-backend-mock
```
Expected response: `{"status":"UP"}`.

## Step 4 — Prevent Re-Deploying the Broken Commit
- Revert the offending PR in Git (`git revert <bad-merge-commit>`) via a hotfix PR to `develop` (or `prod`) so the next automated deploy stays on a clean state.
- Restore `:develop` in `docker-compose.yml` only after the revert PR builds green.

## Database Rollback Safety (Expand-and-Contract Rule)
- **Never run manual `DROP` or destructive `ALTER TABLE` statements during a rollback.**
- Flyway migrations are forward-only; every release must remain backward-compatible with the immediately preceding container image:
  1. **Expand:** Add new columns as nullable / with safe defaults; deploy code supporting both old and new columns.
  2. **Migrate:** Backfill existing rows; switch application reads/writes exclusively to the new column.
  3. **Contract:** Drop the deprecated column in a subsequent release only after the previous release is no longer a rollback target.
