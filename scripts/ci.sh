#!/usr/bin/env bash
# Local CI: the checks the Jenkins pipeline depends on, run before code leaves this machine.
#
#   scripts/ci.sh             compile, tests, package
#   scripts/ci.sh --quick     compile and unit tests only (no database tests, no package)
#   scripts/ci.sh --schema    also boot the jar against the local database with Hibernate
#                             schema validation (needs the DB from .env to be running)
#   scripts/ci.sh --docker    also build the Docker image, like the pipeline's Docker Build stage
#
# Runs automatically on `git push` (.githooks/pre-push). Running this script once also enables
# that hook for the checkout.
set -u
cd "$(dirname "$0")/.." || exit 1

QUICK=0 SCHEMA=0 DOCKER=0
for arg in "$@"; do
  case "$arg" in
    --quick) QUICK=1 ;;
    --schema) SCHEMA=1 ;;
    --docker) DOCKER=1 ;;
    *) echo "unknown option: $arg" >&2; exit 2 ;;
  esac
done

# enable the pre-push hook (no-op if already set, or outside a git checkout)
git rev-parse --is-inside-work-tree >/dev/null 2>&1 && git config core.hooksPath .githooks

MVN="./mvnw -B -q"
SUMMARY=""
START=$(date +%s)
LOG_DIR="target/local-ci"
mkdir -p "$LOG_DIR"

record() { SUMMARY="${SUMMARY}$(printf '  %-34s %s' "$1" "$2")\n"; }
summary() { printf '\nLocal CI summary\n%b' "$SUMMARY"; }

# run_step <name> <fix hint> <command...>
run_step() {
  local name="$1" fix="$2"; shift 2
  printf '\n\342\226\266 %s\n' "$name"
  local t0=$(date +%s)
  if "$@"; then
    record "passed ($(( $(date +%s) - t0 ))s)" "$name"
  else
    record "FAILED ($(( $(date +%s) - t0 ))s)" "$name"
    summary
    printf '\n\342\234\226 %s failed.\n  %s\n' "$name" "$fix" >&2
    exit 1
  fi
}

docker_ok() { command -v docker >/dev/null 2>&1 && docker info >/dev/null 2>&1; }

# ------------------------------------------------------------------ steps
# clean first: stale files left in target/ (e.g. a deleted application-*.properties that Spring
# would still load) can change what the tests see and give misleading results
run_step "Compile (main + tests)" "Fix the compile errors above." \
  $MVN clean test-compile

if [ "$QUICK" = 1 ]; then
  run_step "Unit tests" "Fix the failing tests (reports: target/surefire-reports)." \
    $MVN test -DexcludedGroups=db
  record "skipped (--quick)" "Database tests (Testcontainers)"
elif docker_ok; then
  # same as the Jenkins 'Test' stage: everything, including the Testcontainers database tests
  run_step "All tests (unit + database)" "Fix the failing tests (reports: target/surefire-reports)." \
    $MVN test
else
  run_step "Unit tests" "Fix the failing tests (reports: target/surefire-reports)." \
    $MVN test -DexcludedGroups=db
  record "SKIPPED: Docker not running" "Database tests (Testcontainers)"
  printf '\n  ! Docker is not running, so the database tests (@Tag("db")) were skipped.\n    Jenkins runs them; start Docker Desktop to run them locally.\n'
fi

if [ "$QUICK" = 1 ]; then
  record "skipped (--quick)" "Package jar"
else
  # same build the Dockerfile runs (tests already ran above)
  run_step "Package jar" "Fix the packaging error above (the Dockerfile runs the same build)." \
    $MVN package -DskipTests
fi

if [ "$SCHEMA" = 1 ]; then
  schema_check() {
    local jar
    jar=$(ls target/*.jar 2>/dev/null | grep -v plain | head -1)
    [ -n "$jar" ] || { echo "no jar in target/ (run without --quick)"; return 1; }
    # Boot the real app on a random free port with Hibernate validating every entity against the
    # database, wait until it has started (or failed), then stop it. (It can't boot without the web
    # server: the security config needs the web beans.)
    mkdir -p "$LOG_DIR" # the Compile step's `mvn clean` removes target/, including this folder
    local log="$LOG_DIR/schema.log"
    java -jar "$jar" --server.port=0 \
      --spring.jpa.hibernate.ddl-auto=validate --spring.jpa.show-sql=false \
      --logging.level.root=WARN --logging.level.com.example.eventmaster=INFO \
      > "$log" 2>&1 &
    local pid=$! t0=$(date +%s)
    while kill -0 "$pid" 2>/dev/null; do
      grep -qE "Started EventMasterApplication|APPLICATION FAILED" "$log" && break
      [ $(( $(date +%s) - t0 )) -ge 120 ] && { echo "timed out after 120s"; break; }
      sleep 1
    done
    kill "$pid" 2>/dev/null; wait "$pid" 2>/dev/null
    grep -q "Started EventMasterApplication" "$log" && return 0
    grep -E "Schema-validation|missing (table|column)|wrong column type|APPLICATION FAILED|Caused by|Description:" -A2 "$log" | head -12
    return 1
  }
  run_step "Schema validation (local DB)" \
    "An entity does not match the database (full log: $LOG_DIR/schema.log). Is the DB from .env running?" \
    schema_check
else
  record "skipped (pass --schema)" "Schema validation (local DB)"
fi

if [ "$DOCKER" = 1 ]; then
  run_step "Docker image" "Is Docker Desktop running? Then fix the error above (Dockerfile)." \
    docker build -q -t event-master-api:local-ci .
else
  record "skipped (pass --docker)" "Docker image"
fi

summary
printf '\n\342\234\224 Local CI passed in %ss\n' "$(( $(date +%s) - START ))"
