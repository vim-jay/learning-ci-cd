# CD workflow handoff

Dec 23, 2026 · @Vijaysurya Mandala

Use this to read, build or review any CD workflow, whatever the tool or platform. Every deploy ends in one of two states: the new version passed its smoke test, or the target was rolled back and the run failed.

## Collect first

Get these values before changing anything. If one is missing, ask the owner; do not guess.

| Input | What it answers |
| --- | --- |
| Artifact and version | Which built, immutable thing is deployed (tag, digest, package version, commit) |
| Target | Which environment, account, region and resource name |
| Identity | Which account the workflow deploys as, and its permissions |
| Deploy command | The one command that changes the target |
| Smoke test | What proves the new version works, and the time limit |
| Rollback | How to restore the previous version, and who to alert if that fails |

## Read a workflow: seven questions

Find the answer to question 6 first. Usually one or two lines change the real system; everything else prepares for them or checks them.

| # | Question | Look for |
| --- | --- | --- |
| 1 | What starts it? | Push, tag, manual run, schedule, call from another workflow |
| 2 | What was it told? | Inputs, variables, secrets |
| 3 | Who is it acting as? | Login step, service account or role, token permissions |
| 4 | What is it delivering? | Image, package, migration, files |
| 5 | Where is it going? | Environment, account or project, region, resource name |
| 6 | What changes the target? | The deploy, apply, migrate or copy command |
| 7 | How do we know it worked, and what if it didn’t? | Smoke test, rollback, alert |

Then trace question 6 backwards: where did its version, target and identity come from? Follow any reusable workflow or script it calls. An unanswered question is a finding to report.

## Reference workflow

The order is the standard: authenticate, verify, record previous, deploy, smoke test, roll back on failure. The syntax is GitHub Actions; keep the same order in any other tool.

```yaml
name: cd
on:
  workflow_dispatch:
    inputs:
      version: { required: true, type: string }
      environment: { required: true, type: environment }

permissions:
  contents: read
  id-token: write            # short-lived login, no stored keys

concurrency:                 # one deploy per environment at a time
  group: deploy-${{ inputs.environment }}
  cancel-in-progress: false

jobs:
  deploy:
    runs-on: ubuntu-latest
    environment: ${{ inputs.environment }}   # approvals and per-env values
    env:
      VERSION: ${{ inputs.version }}
      BASE_URL: ${{ vars.BASE_URL }}
    steps:
      - uses: actions/checkout@v4

      - name: Authenticate
        run: ./cd/auth.sh

      - name: Verify artifact exists
        run: ./cd/verify.sh "$VERSION"

      - name: Record previous version
        id: previous
        run: |
          previous="$(./cd/current.sh)"
          echo "version=$previous" >> "$GITHUB_OUTPUT"

      - name: Deploy
        id: deploy
        timeout-minutes: 15
        run: ./cd/deploy.sh "$VERSION"

      - name: Smoke test
        timeout-minutes: 5
        run: ./cd/smoke.sh "$VERSION"

      - name: Roll back
        if: ${{ (failure() || cancelled()) && steps.deploy.outcome != 'skipped' }}
        env:
          PREVIOUS: ${{ steps.previous.outputs.version }}
        run: |
          if [ -z "$PREVIOUS" ]; then
            echo "No previous version. Manual action needed." >&2
            exit 1
          fi
          ./cd/rollback.sh "$PREVIOUS"
          ./cd/smoke.sh "$PREVIOUS"
```

Write these scripts for your platform. Each exits 0 on success and non-zero on failure.

| Script | Must do |
| --- | --- |
| `auth.sh` | Log in with a short-lived identity; or use your cloud’s login action instead |
| `verify.sh <version>` | Fail if the artifact does not exist |
| `current.sh` | Print only the live version; print nothing on a first deploy |
| `deploy.sh <version>` | Change the target and wait until the change finishes |
| `smoke.sh <version>` | Prove that this exact version is live and working |
| `rollback.sh <version>` | Restore that version and wait until it finishes |

Example `smoke.sh` for an HTTP service. It assumes `/health` returns 2xx and `/version` returns the bare version.

```bash
#!/usr/bin/env bash
set -euo pipefail
expected="$1"

for _ in {1..10}; do
  if curl -fsS --max-time 5 "$BASE_URL/health" >/dev/null &&
     actual="$(curl -fsS --max-time 5 "$BASE_URL/version")" &&
     [ "$actual" = "$expected" ]; then
    echo "Smoke test passed: $actual"
    exit 0
  fi
  sleep 6
done

echo "Smoke test failed: expected $expected, got ${actual:-no response}" >&2
exit 1
```

## Smoke test and rollback by target

Pick the row that matches what is being deployed.

| Target | Smoke test | Rollback |
| --- | --- | --- |
| Service or API | Health check, version check, one read-only request | Send traffic back to the previous version |
| Batch or scheduled job | Run once on safe test input; check exit status and output | Point the job at the previous version |
| Database schema | Migration recorded as applied; app queries succeed | Tested down-migration if no data is lost; otherwise a forward fix |
| Pipeline or DAG files | Files parse, the pipeline is listed, no import errors | Redeploy the previous files; remove any newly added |
| Static site | Key page loads and shows the new build ID | Republish the previous build; clear the cache |
| Infrastructure as code | Resource is healthy; a new plan shows no changes | Apply the previous commit after reviewing its plan |

**Do not roll back automatically** when it could lose data. Stop, alert the owner and wait for a decision.

**Schema changes ship in two deploys:** add the new structure first, and remove the old one only when no running version uses it. The app can then roll back safely in between.

## Rules

1. Deploy the same artifact to every environment; never rebuild it per environment.
2. Use an immutable version, never `latest`.
3. Use short-lived credentials with the fewest permissions that work.
4. Record the previous version before deploying.
5. Keep the run marked failed after a rollback, even a successful one.
6. If the rollback fails, stop and alert the owner. Do not retry in a loop.
7. Subagents: do not deploy to production or change permissions without a human’s approval.

## Done when

- [ ] All seven questions have an answer
- [ ] A good version deploys and passes the smoke test in a non-production environment
- [ ] A deliberately bad version fails the smoke test and rolls back there
- [ ] The smoke test passes again after that rollback
- [ ] A failed rollback alerts a named owner
- [ ] Production requires approval

## Report back

Return these five lines, with a file and line number or a run link as evidence.

```
Status:   done | blocked | failed
Changed:  files, and what changed in each
Tested:   good deploy, bad deploy, rollback (result and run link)
Gaps:     unanswered questions or missing safeguards
Needs:    decisions or access required from a human
```
