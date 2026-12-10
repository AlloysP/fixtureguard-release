#!/usr/bin/env bash
set +x
set +v
set -Eeuo pipefail

export LANG=C
export LC_ALL=C
export TZ=UTC0
export GIT_CONFIG_GLOBAL=/dev/null
export GIT_CONFIG_NOSYSTEM=1
IFS=$' \t\n'
umask 077

readonly runner_source=${1:-scripts/first-ga-local-readiness.sh}
readonly success_marker='<!-- fixtureguard.first-ga-local-readiness.static-evidence.v1=complete -->'
readonly incomplete_marker='<!-- fixtureguard.first-ga-local-readiness.static-evidence.v1=incomplete -->'

fail() {
  printf 'first-ga-local-readiness-test: FAIL: %s\n' "$1" >&2
  exit 1
}

if [[ -L $runner_source || ! -f $runner_source ]]; then
  fail 'runner source unavailable'
fi
if ! test_directory=$(mktemp -d); then
  fail 'temporary directory unavailable'
fi
cleanup() {
  chmod -R u+rwX -- "$test_directory" 2>/dev/null || true
  rm -rf -- "$test_directory"
}
trap cleanup EXIT

cat > "$test_directory/stage-stub.sh" <<'STUB'
#!/usr/bin/env bash
set -Eeuo pipefail
case "${0##*/}" in
  docs-check.sh)
    stage=docs-check
    ;;
  privacy-check.sh)
    stage=privacy-check
    ;;
  package-check.sh)
    stage=package-check
    ;;
  mvnw)
    if (($# == 1)) && [[ $1 == --version ]]; then
      stage=maven-version
    elif (($# == 3)) && [[ $1 == -B && $2 == -ntp && $3 == verify ]]; then
      stage=maven-verify
    else
      exit 70
    fi
    ;;
  *)
    exit 70
    ;;
esac
printf '%s\n' "$stage" >> "$SYNTHETIC_STAGE_LOG"
printf 'SYNTHETIC-CHILD-OUTPUT-%s\n' "$stage"
printf 'SYNTHETIC-CHILD-ERROR-%s\n' "$stage" >&2
if [[ ${SYNTHETIC_MUTATE_STAGE-} == "$stage" ]]; then
  printf 'synthetic mutation\n' >> "$SYNTHETIC_REPOSITORY_ROOT/tracked-placeholder.txt"
fi
if [[ ${SYNTHETIC_FAIL_STAGE-} == "$stage" ]]; then
  exit 71
fi
STUB
chmod 755 -- "$test_directory/stage-stub.sh"

create_repository() {
  local name=$1
  local evidence_state=$2
  local root="$test_directory/$name/repository"
  mkdir -p -- "$root/docs/milestones" "$root/scripts" "$root/elsewhere"
  cp -- "$runner_source" "$root/scripts/first-ga-local-readiness.sh"
  cp -- "$test_directory/stage-stub.sh" "$root/mvnw"
  cp -- "$test_directory/stage-stub.sh" "$root/scripts/docs-check.sh"
  cp -- "$test_directory/stage-stub.sh" "$root/scripts/privacy-check.sh"
  cp -- "$test_directory/stage-stub.sh" "$root/scripts/package-check.sh"
  if [[ $evidence_state == complete ]]; then
    printf '%s\n' "$success_marker" > "$root/docs/milestones/first-ga.md"
  else
    printf '%s\n' "$incomplete_marker" > "$root/docs/milestones/first-ga.md"
  fi
  printf 'synthetic tracked placeholder\n' > "$root/tracked-placeholder.txt"
  chmod 644 -- "$root/docs/milestones/first-ga.md" "$root/tracked-placeholder.txt"
  chmod 755 -- \
    "$root/mvnw" \
    "$root/scripts/docs-check.sh" \
    "$root/scripts/privacy-check.sh" \
    "$root/scripts/package-check.sh" \
    "$root/scripts/first-ga-local-readiness.sh"
  git -C "$root" init -q --template=
  git -C "$root" config user.name 'FixtureGuard Synthetic Test'
  git -C "$root" config user.email 'fixtureguard-synthetic@example.invalid'
  git -C "$root" config commit.gpgSign false
  git -C "$root" config core.hooksPath /dev/null
  git -C "$root" remote add origin https://github.com/AlloysP/fixtureguard.git
  git -C "$root" add -- .
  git -C "$root" -c commit.gpgSign=false -c core.hooksPath=/dev/null \
    commit -q -m 'synthetic readiness fixture'
  printf '%s\n' "$root"
}

run_runner() {
  local root=$1
  local working_directory=$2
  local runner_path=$3
  local output_path=$4
  local trace_path="$output_path.trace"
  shift 4
  : > "$trace_path"
  set +e
  (
    cd -- "$working_directory"
    env \
      SYNTHETIC_REPOSITORY_ROOT="$root" \
      SYNTHETIC_STAGE_LOG="$trace_path" \
      "$@" \
      "$runner_path"
  ) > "$output_path" 2>&1
  runner_status=$?
  set -e
}

assert_status() {
  local expected=$1
  local label=$2
  if ((runner_status != expected)); then
    fail "$label"
  fi
}

assert_contains() {
  local path=$1
  local literal=$2
  local label=$3
  if ! grep -Fq -- "$literal" "$path"; then
    fail "$label"
  fi
}

assert_absent() {
  local path=$1
  local literal=$2
  local label=$3
  if grep -Fq -- "$literal" "$path"; then
    fail "$label"
  fi
}

expected_stages=$(cat <<'STAGES'
fixtureguard.local-readiness.v1 stage=syntax-mvnw status=running
fixtureguard.local-readiness.v1 stage=syntax-docs-check status=running
fixtureguard.local-readiness.v1 stage=syntax-privacy-check status=running
fixtureguard.local-readiness.v1 stage=syntax-package-check status=running
fixtureguard.local-readiness.v1 stage=syntax-local-readiness status=running
fixtureguard.local-readiness.v1 stage=executable-mvnw status=running
fixtureguard.local-readiness.v1 stage=executable-docs-check status=running
fixtureguard.local-readiness.v1 stage=executable-privacy-check status=running
fixtureguard.local-readiness.v1 stage=executable-package-check status=running
fixtureguard.local-readiness.v1 stage=executable-local-readiness status=running
fixtureguard.local-readiness.v1 stage=docs-check status=running
fixtureguard.local-readiness.v1 stage=privacy-check status=running
fixtureguard.local-readiness.v1 stage=maven-version status=running
fixtureguard.local-readiness.v1 stage=maven-verify status=running
fixtureguard.local-readiness.v1 stage=package-check status=running
fixtureguard.local-readiness.v1 stage=diff-check status=running
fixtureguard.local-readiness.v1 stage=worktree-final status=running
fixtureguard.local-readiness.v1 stage=mandatory-evidence status=running
STAGES
)
expected_trace=$(cat <<'TRACE'
docs-check
privacy-check
maven-version
maven-verify
package-check
TRACE
)

success_root=$(create_repository success complete)
success_output="$test_directory/success.output"
run_runner "$success_root" "$success_root" \
  "$success_root/scripts/first-ga-local-readiness.sh" "$success_output" \
  UNRELATED_READINESS_VALUE='synthetic-one' \
  PRIVATE_CANARY='PRIVATE-CANARY'
assert_status 0 'eventual-success branch did not exit zero'
actual_stages=$(grep -F 'fixtureguard.local-readiness.v1 stage=' "$success_output" || true)
if [[ $actual_stages != "$expected_stages" ]]; then
  fail 'required stage order or multiplicity changed'
fi
if [[ $(<"$success_output.trace") != "$expected_trace" ]]; then
  fail 'collaborator command order or multiplicity changed'
fi
for stage in \
  syntax-mvnw syntax-docs-check syntax-privacy-check syntax-package-check \
  syntax-local-readiness executable-mvnw executable-docs-check \
  executable-privacy-check executable-package-check executable-local-readiness \
  docs-check privacy-check maven-version maven-verify package-check diff-check \
  worktree-final mandatory-evidence; do
  if [[ $(grep -Fxc -- "fixtureguard.local-readiness.v1 stage=$stage status=running" "$success_output") != 1 ]]; then
    fail 'required stage was not invoked exactly once'
  fi
done
assert_contains "$success_output" \
  'fixtureguard.local-readiness.v1 outcome=local-prerequisites-complete' \
  'final local-only success outcome missing'
assert_absent "$success_output" 'PRIVATE-CANARY' 'private canary reached output'
assert_absent "$success_output" "$test_directory" 'private temporary path reached output'
assert_absent "$success_output" 'SYNTHETIC-CHILD-' 'child output reached runner output'
if grep -Eiq -- '(GA readiness|release|publication|migration|external|commercial|client|large-corpus)' "$success_output"; then
  fail 'success output contains certifying wording'
fi

other_output="$test_directory/other.output"
run_runner "$success_root" "$success_root/elsewhere" \
  "$success_root/scripts/first-ga-local-readiness.sh" "$other_output" \
  UNRELATED_READINESS_VALUE='synthetic-two' \
  LANG=C.utf8 \
  LC_ALL=C.utf8 \
  TMPDIR=. \
  TZ='Pacific/Kiritimati'
assert_status 0 'unrelated-working-directory invocation failed'
if ! cmp -s -- "$success_output" "$other_output"; then
  fail 'working directory or ambient values changed output'
fi

incomplete_root=$(create_repository incomplete incomplete)
incomplete_output="$test_directory/incomplete.output"
run_runner "$incomplete_root" "$incomplete_root" \
  "$incomplete_root/scripts/first-ga-local-readiness.sh" "$incomplete_output"
assert_status 1 'incomplete evidence did not fail closed'
assert_contains "$incomplete_output" \
  'fixtureguard.local-readiness.v1 outcome=incomplete-evidence' \
  'fixed incomplete-evidence outcome missing'
assert_absent "$incomplete_output" \
  'fixtureguard.local-readiness.v1 outcome=local-prerequisites-complete' \
  'incomplete evidence emitted success'

missing_root=$(create_repository missing complete)
rm -- "$missing_root/scripts/privacy-check.sh"
missing_output="$test_directory/missing.output"
run_runner "$missing_root" "$missing_root" \
  "$missing_root/scripts/first-ga-local-readiness.sh" "$missing_output"
assert_status 1 'missing prerequisite did not fail closed'
assert_contains "$missing_output" 'outcome=error stage=prerequisites' \
  'missing-prerequisite stage missing'
assert_absent "$missing_output" 'status=running' \
  'stage ran after missing prerequisite'

mode_root=$(create_repository wrong-mode complete)
chmod 644 -- "$mode_root/scripts/package-check.sh"
mode_output="$test_directory/wrong-mode.output"
run_runner "$mode_root" "$mode_root" \
  "$mode_root/scripts/first-ga-local-readiness.sh" "$mode_output"
assert_status 1 'wrong prerequisite mode did not fail closed'
assert_contains "$mode_output" 'outcome=error stage=prerequisites' \
  'wrong-mode stage missing'

type_root=$(create_repository wrong-type complete)
rm -- "$type_root/scripts/package-check.sh"
ln -s -- docs-check.sh "$type_root/scripts/package-check.sh"
type_output="$test_directory/wrong-type.output"
run_runner "$type_root" "$type_root" \
  "$type_root/scripts/first-ga-local-readiness.sh" "$type_output"
assert_status 1 'symlinked prerequisite did not fail closed'
assert_contains "$type_output" 'outcome=error stage=prerequisites' \
  'wrong-type stage missing'

identity_root=$(create_repository wrong-identity complete)
git -C "$identity_root" remote set-url origin https://github.com/example/not-fixtureguard.git
identity_output="$test_directory/wrong-identity.output"
run_runner "$identity_root" "$identity_root" \
  "$identity_root/scripts/first-ga-local-readiness.sh" "$identity_output"
assert_status 1 'wrong repository identity did not fail closed'
assert_contains "$identity_output" 'outcome=error stage=repository-identity' \
  'wrong-identity stage missing'
assert_absent "$identity_output" 'status=running' \
  'stage ran after wrong identity'

root_state_root=$(create_repository wrong-root complete)
mkdir -p -- "$root_state_root/nested/scripts"
cp -- "$runner_source" "$root_state_root/nested/scripts/first-ga-local-readiness.sh"
chmod 755 -- "$root_state_root/nested/scripts/first-ga-local-readiness.sh"
root_state_output="$test_directory/wrong-root.output"
run_runner "$root_state_root" "$root_state_root" \
  "$root_state_root/nested/scripts/first-ga-local-readiness.sh" "$root_state_output"
assert_status 1 'wrong repository root did not fail closed'
assert_contains "$root_state_output" 'outcome=error stage=repository-identity' \
  'wrong-root stage missing'

for dirty_state in staged unstaged untracked; do
  dirty_root=$(create_repository "dirty-$dirty_state" complete)
  case "$dirty_state" in
    staged)
      printf 'synthetic staged change\n' >> "$dirty_root/tracked-placeholder.txt"
      git -C "$dirty_root" add -- tracked-placeholder.txt
      ;;
    unstaged)
      printf 'synthetic unstaged change\n' >> "$dirty_root/tracked-placeholder.txt"
      ;;
    untracked)
      printf 'synthetic untracked change\n' > "$dirty_root/untracked-placeholder.txt"
      ;;
  esac
  dirty_output="$test_directory/dirty-$dirty_state.output"
  run_runner "$dirty_root" "$dirty_root" \
    "$dirty_root/scripts/first-ga-local-readiness.sh" "$dirty_output"
  assert_status 1 "$dirty_state dirt did not fail closed"
  assert_contains "$dirty_output" "outcome=error stage=worktree-$dirty_state" \
    "$dirty_state dirt stage missing"
  assert_absent "$dirty_output" 'status=running' \
    "stage ran after $dirty_state dirt"
done

failure_root=$(create_repository stage-failure complete)
failure_output="$test_directory/stage-failure.output"
run_runner "$failure_root" "$failure_root" \
  "$failure_root/scripts/first-ga-local-readiness.sh" "$failure_output" \
  SYNTHETIC_FAIL_STAGE=privacy-check
assert_status 1 'command failure did not fail closed'
assert_contains "$failure_output" 'outcome=error stage=privacy-check' \
  'command-failure stage missing'
assert_absent "$failure_output" 'stage=maven-version status=running' \
  'later stage ran after command failure'
assert_absent "$failure_output" 'SYNTHETIC-CHILD-' \
  'failing child output reached runner output'
assert_absent "$failure_output" 'outcome=local-prerequisites-complete' \
  'command failure emitted success'

syntax_root=$(create_repository syntax-failure complete)
printf '%s\n' 'if then' >> "$syntax_root/scripts/package-check.sh"
git -C "$syntax_root" add -- scripts/package-check.sh
git -C "$syntax_root" -c commit.gpgSign=false -c core.hooksPath=/dev/null \
  commit -q -m 'synthetic syntax failure'
syntax_output="$test_directory/syntax-failure.output"
run_runner "$syntax_root" "$syntax_root" \
  "$syntax_root/scripts/first-ga-local-readiness.sh" "$syntax_output"
assert_status 1 'syntax failure did not fail closed'
assert_contains "$syntax_output" 'outcome=error stage=syntax-package-check' \
  'syntax-failure stage missing'
assert_absent "$syntax_output" 'stage=syntax-local-readiness status=running' \
  'later stage ran after syntax failure'

mutation_root=$(create_repository post-stage-mutation complete)
mutation_output="$test_directory/post-stage-mutation.output"
run_runner "$mutation_root" "$mutation_root" \
  "$mutation_root/scripts/first-ga-local-readiness.sh" "$mutation_output" \
  SYNTHETIC_MUTATE_STAGE=package-check
assert_status 1 'post-stage mutation did not fail closed'
assert_contains "$mutation_output" \
  'outcome=error stage=worktree-unstaged-after-stages' \
  'post-stage clean-state diagnostic missing'
assert_absent "$mutation_output" 'stage=mandatory-evidence status=running' \
  'mandatory evidence ran after post-stage mutation'

expected_git_inventory=$(cat <<'GIT_COMMANDS'
if ! index_entry=$(git ls-files --stage -- "$path" 2>/dev/null) ||
if ! workspace_object=$(git hash-object -- "$path" 2>/dev/null) ||
if ! git diff --cached --quiet -- 2>/dev/null; then
if ! git diff --quiet -- 2>/dev/null; then
if ! untracked_paths=$(git ls-files --others --exclude-standard 2>/dev/null) ||
if ! resolved_root=$(git rev-parse --show-toplevel 2>/dev/null) ||
if ! git rev-parse --verify 'HEAD^{commit}' >/dev/null 2>&1; then
if ! origin_url=$(git config --get remote.origin.url 2>/dev/null); then
run_stage 'diff-check' git diff --check
GIT_COMMANDS
)
actual_git_inventory=$(
  grep -E '(^|[[:space:](=])git[[:space:]]' -- "$runner_source" |
    sed 's/^[[:space:]]*//' || true
)
if [[ $actual_git_inventory != "$expected_git_inventory" ]]; then
  fail 'runner Git command inventory changed'
fi

if grep -Eiq -- \
  '(^|[^[:alnum:]_])(curl|wget|scp|rsync|ssh|gh)([^[:alnum:]_]|$)|git[[:space:]]+(add|commit|fetch|pull|push|rebase|reset|restore|clean|stash|branch|worktree)|set[[:space:]]+-[xv]|eval[[:space:]]|source[[:space:]]' \
  "$runner_source"; then
  fail 'runner contains a prohibited operation'
fi

printf 'first-ga-local-readiness-test: PASS\n'
