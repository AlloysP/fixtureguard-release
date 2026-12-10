#!/usr/bin/env bash
set +x
set +v
set -Eeuo pipefail

export LANG=C.UTF-8
export LC_ALL=C.UTF-8
export TZ=UTC0
IFS=$' \t\n'
umask 077

readonly outcome_prefix='fixtureguard.local-readiness.v1'
readonly evidence_path='docs/milestones/first-ga.md'
readonly complete_evidence_marker='<!-- fixtureguard.first-ga-local-readiness.static-evidence.v1=complete -->'

fail() {
  local stage=$1
  printf '%s outcome=error stage=%s\n' "$outcome_prefix" "$stage" >&2
  exit 1
}

run_stage() {
  local stage=$1
  shift
  printf '%s stage=%s status=running\n' "$outcome_prefix" "$stage"
  if ! "$@" >/dev/null 2>&1; then
    fail "$stage"
  fi
}

validate_control() {
  local path=$1
  local expected_workspace_mode=$2
  local expected_index_mode=$3
  local index_entry
  local index_mode
  local index_object
  local index_stage
  local index_path
  local workspace_mode
  local workspace_object

  if [[ -L $path || ! -f $path ||
        ( $expected_workspace_mode == 755 && ! -x $path ) ]]; then
    fail 'prerequisites'
  fi
  if ! workspace_mode=$(stat -c '%a' -- "$path" 2>/dev/null) ||
     [[ $workspace_mode != "$expected_workspace_mode" ]]; then
    fail 'prerequisites'
  fi
  if ! index_entry=$(git ls-files --stage -- "$path" 2>/dev/null) ||
     [[ -z $index_entry || $index_entry == *$'\n'* ]]; then
    fail 'prerequisites'
  fi
  read -r index_mode index_object index_stage index_path <<< "$index_entry"
  if [[ $index_mode != "$expected_index_mode" || $index_stage != 0 ||
        $index_path != "$path" ]]; then
    fail 'prerequisites'
  fi
  if ! workspace_object=$(git hash-object -- "$path" 2>/dev/null) ||
     [[ $workspace_object != "$index_object" ]]; then
    fail 'prerequisites'
  fi
}

require_clean_worktree() {
  local suffix=$1
  if ! git diff --cached --quiet -- 2>/dev/null; then
    fail "worktree-staged${suffix}"
  fi
  if ! git diff --quiet -- 2>/dev/null; then
    fail "worktree-unstaged${suffix}"
  fi
  if ! untracked_paths=$(git ls-files --others --exclude-standard 2>/dev/null) ||
     [[ -n $untracked_paths ]]; then
    fail "worktree-untracked${suffix}"
  fi
}

if (($# != 0)); then
  fail 'invocation'
fi

script_path=${BASH_SOURCE[0]-}
if [[ -z $script_path || -L $script_path || ! -f $script_path ]]; then
  fail 'repository-root'
fi
if ! script_directory=$(CDPATH= cd -- "$(dirname -- "$script_path")" 2>/dev/null && pwd -P); then
  fail 'repository-root'
fi
if ! repository_root=$(CDPATH= cd -- "$script_directory/.." 2>/dev/null && pwd -P); then
  fail 'repository-root'
fi
if ! cd -- "$repository_root" 2>/dev/null; then
  fail 'repository-root'
fi

if ! resolved_root=$(git rev-parse --show-toplevel 2>/dev/null) ||
   [[ $resolved_root != "$repository_root" ]]; then
  fail 'repository-identity'
fi
if ! git rev-parse --verify 'HEAD^{commit}' >/dev/null 2>&1; then
  fail 'repository-identity'
fi
if ! origin_url=$(git config --get remote.origin.url 2>/dev/null); then
  fail 'repository-identity'
fi
case "$origin_url" in
  https://github.com/AlloysP/fixtureguard.git | git@github.com:AlloysP/fixtureguard.git)
    ;;
  *)
    fail 'repository-identity'
    ;;
esac

required_executables=(
  mvnw
  scripts/docs-check.sh
  scripts/privacy-check.sh
  scripts/package-check.sh
  scripts/first-ga-local-readiness.sh
)
for path in "${required_executables[@]}"; do
  validate_control "$path" 755 100755
done
validate_control "$evidence_path" 644 100644
require_clean_worktree ''

run_stage 'syntax-mvnw' bash -n mvnw
run_stage 'syntax-docs-check' bash -n scripts/docs-check.sh
run_stage 'syntax-privacy-check' bash -n scripts/privacy-check.sh
run_stage 'syntax-package-check' bash -n scripts/package-check.sh
run_stage 'syntax-local-readiness' bash -n scripts/first-ga-local-readiness.sh
run_stage 'executable-mvnw' test -x mvnw
run_stage 'executable-docs-check' test -x scripts/docs-check.sh
run_stage 'executable-privacy-check' test -x scripts/privacy-check.sh
run_stage 'executable-package-check' test -x scripts/package-check.sh
run_stage 'executable-local-readiness' test -x scripts/first-ga-local-readiness.sh
run_stage 'docs-check' ./scripts/docs-check.sh
run_stage 'privacy-check' ./scripts/privacy-check.sh
run_stage 'maven-version' ./mvnw --version
run_stage 'maven-verify' ./mvnw -B -ntp verify
run_stage 'package-check' ./scripts/package-check.sh
run_stage 'diff-check' git diff --check

printf '%s stage=worktree-final status=running\n' "$outcome_prefix"
require_clean_worktree '-after-stages'

printf '%s stage=mandatory-evidence status=running\n' "$outcome_prefix"
if ! grep -Fqx -- "$complete_evidence_marker" "$evidence_path" 2>/dev/null; then
  printf '%s outcome=incomplete-evidence\n' "$outcome_prefix" >&2
  exit 1
fi

printf '%s outcome=local-prerequisites-complete\n' "$outcome_prefix"
