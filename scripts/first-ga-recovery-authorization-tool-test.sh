#!/usr/bin/env bash

set +x
set +v
set -Eeuo pipefail
IFS=$'\n\t'
export LANG=C
export LC_ALL=C
export TZ=UTC
export GIT_CONFIG_GLOBAL=/dev/null
export GIT_CONFIG_NOSYSTEM=1
export GIT_NO_LAZY_FETCH=1
export GIT_NO_REPLACE_OBJECTS=1
umask 077
exec 9>&2
exec 2>/dev/null

readonly expected_positive_count=8
readonly expected_red_count=173
readonly expected_harness_guard_count=15
readonly expected_residual_family_count=3
readonly decision_commit=41d58906182dcb88f2065d21c8d9118df38b89d9
readonly incident_blob=c1b0730e0133447badcfd47fd144e254807b06e1
readonly workflow_blob=6644bed27d92c05fd99bf78bce89ba4417749308
readonly result_prefix=fixtureguard.recovery.test.v1

fail() {
  local category=${1-}
  case "$category" in
    cleanup | compilation | coverage | fixture | invocation | output | privacy | \
      repository | restoration | setup | source-policy | timeout | tool)
      ;;
    *)
      category=tool
      ;;
  esac
  printf 'first-ga-recovery-authorization-tool-test: FAIL category=%s\n' \
    "$category" >&9
  exit 1
}

unexpected_failure() {
  trap - ERR HUP INT TERM
  fail tool
}

signal_failure() {
  trap - ERR HUP INT TERM
  fail tool
}

trap unexpected_failure ERR
trap signal_failure HUP INT TERM

script_source=${BASH_SOURCE[0]-}
if [[ -z $script_source || -L $script_source || ! -f $script_source ]]; then
  fail setup
fi
if ! script_directory=$(CDPATH= cd -- "$(dirname -- "$script_source")" 2>/dev/null && pwd -P); then
  fail setup
fi
if ! repository_root=$(git -C "$script_directory" rev-parse --show-toplevel 2>/dev/null); then
  fail repository
fi
if ! repository_root=$(CDPATH= cd -- "$repository_root" 2>/dev/null && pwd -P); then
  fail repository
fi
readonly repository_root
readonly verifier_source=${1:-"$repository_root/scripts/FirstGaRecoveryAuthorizationTool.java"}
readonly workflow_source="$repository_root/.github/workflows/ci.yml"
readonly harness_source="$repository_root/scripts/first-ga-recovery-authorization-tool-test.sh"

if (($# > 1)); then
  fail invocation
fi
required_commands=(
  awk bash chmod cmp cp cut dirname env find git java javac ln mkdir mktemp mv
  od python3 rg rm sed sha256sum stat timeout tr
)
for required_command in "${required_commands[@]}"; do
  if ! command -v "$required_command" >/dev/null 2>&1; then
    fail tool
  fi
done
if ! real_git=$(command -v git) || [[ $real_git != /* ]] ||
   ! real_java=$(command -v java) || [[ $real_java != /* ]]; then
  fail tool
fi
readonly real_git real_java
if [[ $(javac -version 2>&1) != javac\ 21.* ]]; then
  fail tool
fi

source_incident_path_is_absent() {
  local source_root=$1
  local source_incident_path="$source_root/SHOULD_NOT_CREATE"
  if [[ -e $source_incident_path || -L $source_incident_path ]]; then
    return 1
  fi
  if ! "$real_git" -C "$source_root" --no-replace-objects \
       ls-tree -rz --full-tree HEAD -- SHOULD_NOT_CREATE |
       {
         local tree_entry
         if IFS= read -r -d '' tree_entry; then
           exit 1
         fi
       }; then
    return 1
  fi
  if ! "$real_git" -C "$source_root" --no-replace-objects \
       ls-files -z --stage -- SHOULD_NOT_CREATE |
       {
         local index_entry
         if IFS= read -r -d '' index_entry; then
           exit 1
         fi
       }; then
    return 1
  fi
  if ! "$real_git" -C "$source_root" --no-replace-objects \
       status --porcelain=v1 -z --untracked-files=all -- SHOULD_NOT_CREATE |
       {
         local status_entry
         if IFS= read -r -d '' status_entry; then
           exit 1
         fi
       }; then
    return 1
  fi
  printf '%s\n' 'source-incident-path=absent'
}

for source_path in "$verifier_source" "$workflow_source" "$harness_source"; do
  if [[ -L $source_path || ! -f $source_path || ! -r $source_path ]]; then
    fail setup
  fi
done
if [[ $(stat -c '%a' -- "$verifier_source" 2>/dev/null) != 644 ||
      $(stat -c '%a' -- "$harness_source" 2>/dev/null) != 755 ]]; then
  fail setup
fi
if ! source_incident_path_is_absent "$repository_root" >/dev/null ||
   [[ $("$real_git" -C "$repository_root" hash-object -- \
          "$workflow_source" 2>/dev/null) != \
        "$workflow_blob" ]]; then
  fail repository
fi

temporary_parent_input=${TMPDIR:-/tmp}
if [[ -L $temporary_parent_input || ! -d $temporary_parent_input ]] ||
   ! temporary_parent=$(CDPATH= cd -- "$temporary_parent_input" 2>/dev/null && pwd -P); then
  fail setup
fi
if [[ $temporary_parent == "$repository_root" ||
      $temporary_parent == "$repository_root/"* ]]; then
  fail setup
fi
if ! test_root=$(mktemp -d "$temporary_parent/fixtureguard-recovery-tool-test.XXXXXXXX" 2>/dev/null); then
  fail setup
fi
if [[ $test_root != /* || $test_root == / || -L $test_root ||
      $(stat -c '%a' -- "$test_root" 2>/dev/null) != 700 ]]; then
  fail setup
fi

cleanup_complete=0
safe_remove_test_root() {
  if [[ -z ${test_root-} || $test_root != /* || $test_root == / ||
        $test_root == "$repository_root" || $test_root == "$repository_root/"* ||
        -L $test_root ]]; then
    return 1
  fi
  if [[ -e $test_root ]]; then
    chmod -R u+rwX -- "$test_root" >/dev/null 2>&1 || return 1
    rm -rf -- "$test_root" >/dev/null 2>&1 || return 1
  fi
  [[ ! -e $test_root && ! -L $test_root ]]
}

cleanup() {
  local status=$?
  trap - EXIT ERR HUP INT TERM
  if ((cleanup_complete == 0)); then
    if ! safe_remove_test_root && ((status == 0)); then
      printf '%s\n' \
        'first-ga-recovery-authorization-tool-test: FAIL category=cleanup' >&9
      status=1
    fi
  fi
  exit "$status"
}
trap cleanup EXIT

classes_root="$test_root/classes"
helper_root="$test_root/helper"
trust_root="$test_root/external-trust"
topology_root="$test_root/topology"
templates_root="$test_root/templates"
cases_root="$test_root/cases"
private_home="$test_root/private-home"
mkdir -m 700 -- \
  "$classes_root" "$helper_root" "$trust_root" "$topology_root" \
  "$templates_root" "$cases_root" "$private_home"

source_state_before="$test_root/source-state-before"
source_state_after="$test_root/source-state-after"
capture_source_state() {
  local destination=$1
  {
    "$real_git" -C "$repository_root" --no-replace-objects \
      rev-parse --verify 'HEAD^{commit}'
    "$real_git" -C "$repository_root" --no-replace-objects \
      for-each-ref --format='%(refname)%00%(objectname)%00%(objecttype)'
    "$real_git" -C "$repository_root" status --porcelain=v1 -z --untracked-files=all
    source_incident_path_is_absent "$repository_root"
    for path in \
      .github/workflows/ci.yml \
      scripts/FirstGaRecoveryAuthorizationTool.java \
      scripts/first-ga-recovery-authorization-tool-test.sh; do
      if [[ -L $repository_root/$path || ! -f $repository_root/$path ]]; then
        return 1
      fi
      stat -c '%a' -- "$repository_root/$path"
      sha256sum -- "$repository_root/$path"
    done
  } >"$destination" 2>/dev/null
}
if ! capture_source_state "$source_state_before"; then
  fail restoration
fi

cat >"$helper_root/SyntheticEd25519Helper.java" <<'JAVA'
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Arrays;
import java.util.HexFormat;

public final class SyntheticEd25519Helper {
    private SyntheticEd25519Helper() {}

    public static void main(String[] arguments) throws Exception {
        if (arguments.length == 1 && arguments[0].equals("generate")) {
            KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
            Files.write(Path.of("private.pk8"), pair.getPrivate().getEncoded());
            Files.write(Path.of("public.der"), pair.getPublic().getEncoded());
            return;
        }
        if (arguments.length == 4 && arguments[0].equals("sign")) {
            PrivateKey key = KeyFactory.getInstance("Ed25519").generatePrivate(
                    new PKCS8EncodedKeySpec(Files.readAllBytes(Path.of("private.pk8"))));
            byte[] authorization = Files.readAllBytes(Path.of(arguments[1]));
            Signature signer = Signature.getInstance("Ed25519");
            signer.initSign(key);
            signer.update(authorization);
            byte[] signature = signer.sign();
            if (signature.length != 64) {
                throw new IllegalStateException();
            }
            String record = "fixtureguard.recovery.signature.v1\n"
                    + "publicKeySpkiSha256=" + arguments[3] + "\n"
                    + "ed25519Signature=" + HexFormat.of().formatHex(signature) + "\n";
            Files.writeString(Path.of(arguments[2]), record);
            return;
        }
        if (arguments.length == 2 && arguments[0].equals("wrong-algorithm")) {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp256r1"));
            Files.write(Path.of(arguments[1]), generator.generateKeyPair().getPublic().getEncoded());
            return;
        }
        if (arguments.length == 3 && arguments[0].equals("noncanonical")) {
            byte[] canonical = Files.readAllBytes(Path.of(arguments[1]));
            byte[] altered;
            if (arguments[2].equals("outer")) {
                altered = new byte[canonical.length + 1];
                altered[0] = 0x30;
                altered[1] = (byte) 0x81;
                altered[2] = canonical[1];
                System.arraycopy(canonical, 2, altered, 3, canonical.length - 2);
            } else if (arguments[2].equals("inner")) {
                altered = new byte[canonical.length + 1];
                altered[0] = 0x30;
                altered[1] = (byte) (canonical[1] + 1);
                altered[2] = 0x30;
                altered[3] = (byte) 0x81;
                altered[4] = canonical[3];
                System.arraycopy(canonical, 4, altered, 5, canonical.length - 4);
            } else {
                throw new IllegalArgumentException();
            }
            var decoded = KeyFactory.getInstance("Ed25519")
                    .generatePublic(new java.security.spec.X509EncodedKeySpec(altered));
            if (Arrays.equals(altered, decoded.getEncoded())) {
                throw new IllegalStateException();
            }
            Files.write(Path.of("noncanonical.der"), altered);
            return;
        }
        throw new IllegalArgumentException();
    }
}
JAVA

if ! javac -encoding UTF-8 -d "$classes_root" \
     "$helper_root/SyntheticEd25519Helper.java" >/dev/null 2>&1; then
  fail compilation
fi
if ! (
  CDPATH= cd -- "$trust_root"
  java -cp "$classes_root" SyntheticEd25519Helper generate
) >/dev/null 2>&1; then
  fail setup
fi
if [[ -L $trust_root/private.pk8 || -L $trust_root/public.der ||
      ! -f $trust_root/private.pk8 || ! -f $trust_root/public.der ]]; then
  fail setup
fi
chmod 600 -- "$trust_root/private.pk8" "$trust_root/public.der"
if ! public_key_digest=$(sha256sum -- "$trust_root/public.der" 2>/dev/null | cut -d ' ' -f 1) ||
   [[ ! $public_key_digest =~ ^[0-9a-f]{64}$ ]]; then
  fail setup
fi
if ! verifier_digest=$(sha256sum -- "$verifier_source" 2>/dev/null | cut -d ' ' -f 1) ||
   [[ ! $verifier_digest =~ ^[0-9a-f]{64}$ ]]; then
  fail setup
fi
readonly public_key_digest verifier_digest

git_environment=(
  'GIT_AUTHOR_NAME=FixtureGuard Synthetic Test'
  'GIT_AUTHOR_EMAIL=fixtureguard-synthetic@example.invalid'
  'GIT_COMMITTER_NAME=FixtureGuard Synthetic Test'
  'GIT_COMMITTER_EMAIL=fixtureguard-synthetic@example.invalid'
  'GIT_AUTHOR_DATE=2001-02-03T04:05:06Z'
  'GIT_COMMITTER_DATE=2001-02-03T04:05:06Z'
)

source_repository="$topology_root/source"
bare_repository="$topology_root/origin.git"
mkdir -m 700 -- "$source_repository"
if ! "$real_git" -C "$source_repository" init -q --initial-branch=main --template= >/dev/null 2>&1; then
  fail fixture
fi
"$real_git" -C "$source_repository" config user.name 'FixtureGuard Synthetic Test'
"$real_git" -C "$source_repository" config user.email 'fixtureguard-synthetic@example.invalid'
"$real_git" -C "$source_repository" config commit.gpgSign false
"$real_git" -C "$source_repository" config core.hooksPath /dev/null
"$real_git" -C "$source_repository" config gc.auto 0
mkdir -p -- "$source_repository/.github/workflows" "$source_repository/scripts"
cp -- "$workflow_source" "$source_repository/.github/workflows/ci.yml"
cp -- "$verifier_source" "$source_repository/scripts/FirstGaRecoveryAuthorizationTool.java"
cp -- "$harness_source" "$source_repository/scripts/first-ga-recovery-authorization-tool-test.sh"
printf x >"$source_repository/SHOULD_NOT_CREATE"
printf '%s\n' 'synthetic ordinary base' >"$source_repository/ordinary.txt"
chmod 644 -- \
  "$source_repository/.github/workflows/ci.yml" \
  "$source_repository/scripts/FirstGaRecoveryAuthorizationTool.java" \
  "$source_repository/SHOULD_NOT_CREATE" "$source_repository/ordinary.txt"
chmod 755 -- "$source_repository/scripts/first-ga-recovery-authorization-tool-test.sh"
"$real_git" -C "$source_repository" remote add origin https://github.com/AlloysP/fixtureguard.git
"$real_git" -C "$source_repository" add -- .
if ! env "${git_environment[@]}" \
     "$real_git" -C "$source_repository" -c commit.gpgSign=false \
       -c core.hooksPath=/dev/null commit -q -m 'synthetic recovery base'; then
  fail fixture
fi
base_commit=$("$real_git" -C "$source_repository" rev-parse HEAD)
base_tree=$("$real_git" -C "$source_repository" rev-parse 'HEAD^{tree}')
rm -- "$source_repository/SHOULD_NOT_CREATE"
"$real_git" -C "$source_repository" add -u -- SHOULD_NOT_CREATE
if ! env "${git_environment[@]}" GIT_AUTHOR_DATE=2001-02-03T04:05:07Z \
     GIT_COMMITTER_DATE=2001-02-03T04:05:07Z \
     "$real_git" -C "$source_repository" -c commit.gpgSign=false \
       -c core.hooksPath=/dev/null commit -q -m 'synthetic authorized deletion'; then
  fail fixture
fi
candidate_commit=$("$real_git" -C "$source_repository" rev-parse HEAD)
candidate_tree=$("$real_git" -C "$source_repository" rev-parse 'HEAD^{tree}')
if [[ ! $base_commit =~ ^[0-9a-f]{40}$ || ! $base_tree =~ ^[0-9a-f]{40}$ ||
      ! $candidate_commit =~ ^[0-9a-f]{40}$ || ! $candidate_tree =~ ^[0-9a-f]{40}$ ]]; then
  fail fixture
fi
merge_commit=$(
  printf '%s\n' 'synthetic depth-one pull-request merge' |
    env "${git_environment[@]}" GIT_AUTHOR_DATE=2001-02-03T04:05:08Z \
      GIT_COMMITTER_DATE=2001-02-03T04:05:08Z \
      "$real_git" -C "$source_repository" commit-tree "$candidate_tree" \
        -p "$base_commit" -p "$candidate_commit"
) || fail fixture
squash_commit=$(
  printf '%s\n' 'synthetic post-squash commit' |
    env "${git_environment[@]}" GIT_AUTHOR_DATE=2001-02-03T04:05:09Z \
      GIT_COMMITTER_DATE=2001-02-03T04:05:09Z \
      "$real_git" -C "$source_repository" commit-tree "$candidate_tree" \
        -p "$base_commit"
) || fail fixture
"$real_git" -C "$source_repository" update-ref refs/heads/candidate "$candidate_commit"
"$real_git" -C "$source_repository" update-ref refs/heads/pr-merge "$merge_commit"
"$real_git" -C "$source_repository" update-ref refs/heads/post-squash "$squash_commit"
if ! "$real_git" clone -q --bare --no-local "$source_repository" "$bare_repository" \
     >/dev/null 2>&1; then
  fail fixture
fi

make_template() {
  local name=$1
  local branch=$2
  local depth=$3
  local destination="$templates_root/$name"
  local -a clone_arguments=(-q --no-local --single-branch --branch "$branch")
  if [[ $depth == one ]]; then
    clone_arguments+=(--depth=1)
  fi
  if ! "$real_git" clone "${clone_arguments[@]}" \
       "file://$bare_repository" "$destination" >/dev/null 2>&1; then
    return 1
  fi
  "$real_git" -C "$destination" remote set-url origin \
    https://github.com/AlloysP/fixtureguard.git
  "$real_git" -C "$destination" config user.name 'FixtureGuard Synthetic Test'
  "$real_git" -C "$destination" config user.email 'fixtureguard-synthetic@example.invalid'
  "$real_git" -C "$destination" config commit.gpgSign false
  "$real_git" -C "$destination" config core.hooksPath /dev/null
  "$real_git" -C "$destination" config gc.auto 0
}
make_template full candidate complete || fail fixture
make_template depth-pr pr-merge one || fail fixture
make_template full-post post-squash complete || fail fixture
make_template depth-post post-squash one || fail fixture

object_type_or_missing() {
  local repository=$1
  local object=$2
  printf '%s\n' "$object" |
    "$real_git" -C "$repository" --no-replace-objects cat-file \
      --batch-check='%(objectname) %(objecttype)' 2>/dev/null |
    awk -v expected="$object" '
      NR == 1 && $1 == expected && $2 ~ /^(blob|commit|missing|tag|tree)$/ {
        observed = $2
        next
      }
      { exit 1 }
      END { if (NR != 1 || observed == "") exit 1; print observed }
    '
}

assert_raw_commit() {
  local repository=$1
  local commit=$2
  local tree=$3
  shift 3
  local expected='tree '"$tree"
  local parent
  for parent in "$@"; do
    expected+=$'\nparent '"$parent"
  done
  local actual
  actual=$(
    "$real_git" -C "$repository" --no-replace-objects cat-file commit "$commit" |
      awk 'NR == 1 || /^parent / { print }'
  ) || return 1
  [[ $actual == "$expected" ]]
}

if [[ $("$real_git" -C "$templates_root/full" rev-parse --is-shallow-repository) != false ]] ||
   ! assert_raw_commit "$templates_root/full" "$candidate_commit" "$candidate_tree" "$base_commit" ||
   [[ $("$real_git" -C "$templates_root/depth-pr" rev-parse --is-shallow-repository) != true ]] ||
   ! assert_raw_commit "$templates_root/depth-pr" "$merge_commit" "$candidate_tree" \
      "$base_commit" "$candidate_commit" ||
   [[ $(object_type_or_missing "$templates_root/depth-pr" "$base_commit") != missing ||
      $(object_type_or_missing "$templates_root/depth-pr" "$candidate_commit") != missing ]] ||
   [[ $("$real_git" -C "$templates_root/full-post" rev-parse --is-shallow-repository) != false ]] ||
   ! assert_raw_commit "$templates_root/full-post" "$squash_commit" "$candidate_tree" "$base_commit" ||
   [[ $("$real_git" -C "$templates_root/depth-post" rev-parse --is-shallow-repository) != true ]] ||
   ! assert_raw_commit "$templates_root/depth-post" "$squash_commit" "$candidate_tree" "$base_commit" ||
   [[ $(object_type_or_missing "$templates_root/depth-post" "$base_commit") != missing ]]; then
  fail fixture
fi

write_anchor() {
  local path=$1
  cat >"$path" <<EOF
fixtureguard.recovery.anchor.v1
repository=AlloysP/fixtureguard
purpose=issue-152-recovery
decisionCommit=$decision_commit
bootstrapCommit=1111111111111111111111111111111111111111
verifierSha256=$verifier_digest
publicKeySpkiSha256=$public_key_digest
keyAlias=fixtureguard-issue-152-recovery-v1
EOF
  chmod 600 -- "$path"
}

write_authorization() {
  local path=$1
  local selected_base_commit=${2:-$base_commit}
  local selected_base_tree=${3:-$base_tree}
  local selected_candidate_commit=${4:-$candidate_commit}
  local selected_candidate_tree=${5:-$candidate_tree}
  cat >"$path" <<EOF
fixtureguard.recovery.authorization.v1
repository=AlloysP/fixtureguard
purpose=issue-152-delete-incident
decisionCommit=$decision_commit
bootstrapCommit=1111111111111111111111111111111111111111
verifierSha256=$verifier_digest
publicKeySpkiSha256=$public_key_digest
baseCommit=$selected_base_commit
baseTree=$selected_base_tree
candidateHead=$selected_candidate_commit
candidateTree=$selected_candidate_tree
authorizedChangeCount=1
authorizedChange0Status=D
authorizedChange0Path=SHOULD_NOT_CREATE
authorizedChange0PriorMode=100644
authorizedChange0PriorBlob=$incident_blob
workflowPath=.github/workflows/ci.yml
workflowBlob=$workflow_blob
postSquashParent=$selected_base_commit
postSquashTree=$selected_candidate_tree
EOF
  chmod 600 -- "$path"
}

sign_authorization() {
  local authorization=$1
  local signature=$2
  local digest=${3:-$public_key_digest}
  local authorization_name signature_name
  authorization_name=${authorization##*/}
  signature_name=${signature##*/}
  local directory=${authorization%/*}
  cp -- "$trust_root/private.pk8" "$directory/private.pk8"
  chmod 600 -- "$directory/private.pk8"
  if ! (
    CDPATH= cd -- "$directory"
    java -cp "$classes_root" SyntheticEd25519Helper sign \
      "$authorization_name" "$signature_name" "$digest"
  ) >/dev/null 2>&1; then
    rm -f -- "$directory/private.pk8" >/dev/null 2>&1 || true
    return 1
  fi
  rm -- "$directory/private.pk8"
  chmod 600 -- "$signature"
}

master_records="$trust_root/master"
mkdir -m 700 -- "$master_records"
write_anchor "$master_records/anchor.txt"
write_authorization "$master_records/authorization.txt"
if ! sign_authorization \
     "$master_records/authorization.txt" "$master_records/signature.txt"; then
  fail setup
fi
cp -- "$trust_root/public.der" "$master_records/public.der"
chmod 600 -- "$master_records/public.der"

positives=0
expected_red=0
harness_guards=0
wrong_greens=0
declare -A case_labels_seen=()

register_case() {
  local label=$1
  if [[ ! $label =~ ^[a-z0-9]+(-[a-z0-9]+)*$ ||
        -n ${case_labels_seen["$label"]+present} ]]; then
    fail coverage
  fi
  case_labels_seen["$label"]=true
}

copy_case() {
  local label=$1
  local template=$2
  local case_root="$cases_root/$label"
  if [[ -e $case_root || -L $case_root ]]; then
    fail restoration
  fi
  mkdir -m 700 -- "$case_root"
  cp -a -- "$templates_root/$template" "$case_root/repository"
  mkdir -m 700 -- "$case_root/trust"
  cp -- \
    "$master_records/anchor.txt" \
    "$master_records/authorization.txt" \
    "$master_records/signature.txt" \
    "$master_records/public.der" \
    "$case_root/trust/"
  chmod 600 -- "$case_root/trust/"*
  printf '%s' "$case_root"
}

remove_case() {
  local case_root=$1
  case "$case_root" in
    "$cases_root/"*)
      ;;
    *)
      return 1
      ;;
  esac
  if [[ -L $case_root || ! -d $case_root ]]; then
    return 1
  fi
  chmod -R u+rwX -- "$case_root" >/dev/null 2>&1 || return 1
  rm -rf -- "$case_root" >/dev/null 2>&1 || return 1
  [[ ! -e $case_root && ! -L $case_root ]]
}

semantic_snapshot() {
  local case_root=$1
  local destination=$2
  local repository="$case_root/repository"
  local trust="$case_root/trust"
  {
    "$real_git" -C "$repository" --no-replace-objects rev-parse --verify HEAD \
      2>/dev/null || printf '%s\n' snapshot-git-head-failure
    "$real_git" -C "$repository" --no-replace-objects \
      for-each-ref --format='%(refname)%00%(objectname)%00%(objecttype)' \
      2>/dev/null || printf '%s\n' snapshot-git-ref-failure
    "$real_git" -C "$repository" ls-files -z --stage 2>/dev/null ||
      printf '%s\n' snapshot-git-index-failure
    "$real_git" -C "$repository" status --porcelain=v1 -z --untracked-files=all \
      2>/dev/null || printf '%s\n' snapshot-git-status-failure
    python3 - "$repository" "$trust" <<'PY'
import hashlib
import os
import stat
import sys
from pathlib import Path

for supplied in sys.argv[1:]:
    root = Path(supplied)
    for directory, names, files in os.walk(root, topdown=True, followlinks=False):
        current = Path(directory)
        names[:] = sorted(names)
        if root.name == "repository" and current == root:
            names[:] = [name for name in names if name != ".git"]
        for name in sorted(names + files):
            path = current / name
            relative = path.relative_to(root).as_posix()
            metadata = path.lstat()
            mode = stat.S_IMODE(metadata.st_mode)
            if stat.S_ISREG(metadata.st_mode):
                kind = "file"
                digest = hashlib.sha256(path.read_bytes()).hexdigest()
            elif stat.S_ISDIR(metadata.st_mode):
                kind = "directory"
                digest = "-"
            elif stat.S_ISLNK(metadata.st_mode):
                kind = "symlink"
                digest = hashlib.sha256(os.readlink(path).encode()).hexdigest()
            else:
                kind = "other"
                digest = "-"
            print(root.name, relative, kind, f"{mode:04o}", digest, sep="\0")
    if root.name == "repository":
        git = root / ".git"
        git_metadata = git.lstat()
        print("git", ".", "directory", f"{stat.S_IMODE(git_metadata.st_mode):04o}", "-", sep="\0")
        for directory, names, files in os.walk(git, topdown=True, followlinks=False):
            current = Path(directory)
            names[:] = sorted(names)
            for name in sorted(names + files):
                path = current / name
                relative = path.relative_to(git).as_posix()
                metadata = path.lstat()
                mode = stat.S_IMODE(metadata.st_mode)
                if stat.S_ISREG(metadata.st_mode):
                    kind = "file"
                    digest = hashlib.sha256(path.read_bytes()).hexdigest()
                elif stat.S_ISDIR(metadata.st_mode):
                    kind = "directory"
                    digest = "-"
                elif stat.S_ISLNK(metadata.st_mode):
                    kind = "symlink"
                    digest = hashlib.sha256(os.readlink(path).encode()).hexdigest()
                else:
                    kind = "other"
                    digest = "-"
                print("git", relative, kind, f"{mode:04o}", digest, sep="\0")
PY
  } | sha256sum | cut -d ' ' -f 1 >"$destination"
}

exact_bytes() {
  local path=$1
  local expected=$2
  python3 - "$path" "$expected" <<'PY'
import sys
from pathlib import Path

expected = sys.argv[2].encode("ascii") + b"\n"
raise SystemExit(0 if Path(sys.argv[1]).read_bytes() == expected else 1)
PY
}

privacy_safe_output() {
  local stdout_path=$1
  local stderr_path=$2
  local private_key_path=$3
  local temporary_path=$4
  python3 - "$stdout_path" "$stderr_path" "$private_key_path" "$temporary_path" <<'PY'
import sys
from pathlib import Path

output = Path(sys.argv[1]).read_bytes() + Path(sys.argv[2]).read_bytes()
private_key = Path(sys.argv[3]).read_bytes()
private_path = sys.argv[4].encode()
for forbidden in (
    private_key,
    private_path,
    b"Exception",
    b"fatal:",
    b"SHOULD_NOT_CREATE",
    b"repaired",
    b"release-ready",
    b"audit PASS",
    b"GA-ready",
):
    if forbidden and forbidden in output:
        raise SystemExit(1)
if len(output) > 512:
    raise SystemExit(1)
PY
}

# The generated test driver and the production verifier are compiled after the
# verifier's package-private test seam is available. The driver owns the fixed
# test-only output grammar; production main remains silent.
cat >"$helper_root/RecoveryAuthorizationTestDriver.java" <<'JAVA'
public final class RecoveryAuthorizationTestDriver {
    private RecoveryAuthorizationTestDriver() {}

    public static void main(String[] arguments) {
        FirstGaRecoveryAuthorizationTool.VerificationResult result =
                FirstGaRecoveryAuthorizationTool.verifyForTest(arguments);
        if (result == null || result.category() == null) {
            System.out.println("fixtureguard.recovery.test.v1 result=error category=tool");
            System.exit(2);
            return;
        }
        if (result.exitCode() == 0
                && result.category()
                        == FirstGaRecoveryAuthorizationTool.VerificationCategory.VERIFIED
                && result.envelope() != null) {
            System.out.println("fixtureguard.recovery.test.v1 result=accepted envelope="
                    + envelopeToken(result.envelope()));
            return;
        }
        if (result.exitCode() == 1 && result.envelope() == null
                && result.category()
                        != FirstGaRecoveryAuthorizationTool.VerificationCategory.VERIFIED
                && result.category()
                        != FirstGaRecoveryAuthorizationTool.VerificationCategory.TOOL) {
            System.out.println("fixtureguard.recovery.test.v1 result=rejected category="
                    + categoryToken(result.category()));
            System.exit(1);
            return;
        }
        System.out.println("fixtureguard.recovery.test.v1 result=error category=tool");
        System.exit(2);
    }

    private static String envelopeToken(
            FirstGaRecoveryAuthorizationTool.VerificationEnvelope envelope) {
        return switch (envelope) {
            case FULL_HISTORY -> "full-history";
            case DEPTH_ONE_PULL_REQUEST_MERGE -> "depth-one-pull-request-merge";
            case POST_SQUASH_FULL_HISTORY -> "post-squash-full-history";
            case POST_SQUASH_DEPTH_ONE -> "post-squash-depth-one";
        };
    }

    private static String categoryToken(
            FirstGaRecoveryAuthorizationTool.VerificationCategory category) {
        return switch (category) {
            case VERIFIED -> "verified";
            case INVOCATION -> "invocation";
            case INPUT -> "input";
            case ANCHOR_RECORD -> "anchor-record";
            case AUTHORIZATION_RECORD -> "authorization-record";
            case SIGNATURE_RECORD -> "signature-record";
            case PUBLIC_KEY -> "public-key";
            case IDENTITY -> "identity";
            case AUTHENTICATION -> "authentication";
            case REPOSITORY -> "repository";
            case PROVENANCE -> "provenance";
            case WORKSPACE -> "workspace";
            case TOOL -> "tool";
        };
    }
}
JAVA

if ! javac -encoding UTF-8 -d "$classes_root" \
     "$verifier_source" "$helper_root/RecoveryAuthorizationTestDriver.java" \
     >/dev/null 2>&1; then
  fail compilation
fi

validated_path=${PATH-}
if [[ -z $validated_path || $validated_path == *$'\n'* ||
      $validated_path == *$'\r'* ]]; then
  fail tool
fi

run_status=0
run_stdout=''
run_stderr=''
run_restored=0
run_repository_override=''
run_anchor_override=''
run_public_key_override=''
run_authorization_override=''
run_signature_override=''
run_driver() {
  local case_root=$1
  shift
  local repository=${run_repository_override:-"$case_root/repository"}
  local anchor=${run_anchor_override:-"$case_root/trust/anchor.txt"}
  local public_key=${run_public_key_override:-"$case_root/trust/public.der"}
  local authorization=${run_authorization_override:-"$case_root/trust/authorization.txt"}
  local signature=${run_signature_override:-"$case_root/trust/signature.txt"}
  local snapshot_before="$case_root/snapshot-before"
  local snapshot_after="$case_root/snapshot-after"
  run_stdout="$case_root/stdout"
  run_stderr="$case_root/stderr"
  run_restored=0
  if ! semantic_snapshot "$case_root" "$snapshot_before"; then
    fail fixture
  fi
  if timeout --foreground --signal=TERM --kill-after=2s 15s \
    env -i \
      "HOME=$private_home" \
      'LANG=C' \
      'LC_ALL=C' \
      "PATH=$validated_path" \
      'TZ=UTC' \
      'GIT_CONFIG_GLOBAL=/dev/null' \
      'GIT_CONFIG_NOSYSTEM=1' \
      'GIT_NO_LAZY_FETCH=1' \
      'GIT_NO_REPLACE_OBJECTS=1' \
      "$@" \
      java -cp "$classes_root" RecoveryAuthorizationTestDriver \
        "$repository" "$anchor" "$public_key" "$authorization" "$signature" \
        >"$run_stdout" 2>"$run_stderr"; then
    run_status=0
  else
    run_status=$?
  fi
  if ! semantic_snapshot "$case_root" "$snapshot_after"; then
    fail restoration
  fi
  if cmp -s -- "$snapshot_before" "$snapshot_after"; then
    run_restored=1
  fi
  if ! privacy_safe_output \
       "$run_stdout" "$run_stderr" "$trust_root/private.pk8" "$test_root"; then
    fail privacy
  fi
}

clear_run_overrides() {
  run_repository_override=''
  run_anchor_override=''
  run_public_key_override=''
  run_authorization_override=''
  run_signature_override=''
}

classify_red_observation() {
  local expected_category=$1
  local setup_ready=${2:-1}
  local restored=${3:-$run_restored}
  if ((setup_ready != 1)); then
    return 14
  fi
  case "$run_status" in
    0)
      return 10
      ;;
    124)
      return 11
      ;;
    137 | 143)
      return 12
      ;;
    126 | 127)
      return 13
      ;;
    1)
      ;;
    *)
      return 15
      ;;
  esac
  if [[ -s $run_stderr ]] ||
     ! exact_bytes "$run_stdout" \
       "$result_prefix result=rejected category=$expected_category"; then
    return 16
  fi
  if ((restored != 1)); then
    return 17
  fi
  return 0
}

classification_status=0
capture_red_classification() {
  if classify_red_observation "$@"; then
    classification_status=0
  else
    classification_status=$?
  fi
}

expect_positive() {
  local label=$1
  local case_root=$2
  local expected_envelope=$3
  shift 3
  register_case "$label"
  run_driver "$case_root" "$@"
  if ((run_status != 0)) || [[ -s $run_stderr ]] ||
     ! exact_bytes "$run_stdout" \
       "$result_prefix result=accepted envelope=$expected_envelope" ||
     ((run_restored != 1)); then
    fail output
  fi
  positives=$((positives + 1))
  clear_run_overrides
  if ! remove_case "$case_root"; then
    fail cleanup
  fi
}

expect_red() {
  local label=$1
  local case_root=$2
  local expected_category=$3
  shift 3
  register_case "$label"
  run_driver "$case_root" "$@"
  capture_red_classification "$expected_category"
  local classification=$classification_status
  case "$classification" in
    0)
      expected_red=$((expected_red + 1))
      ;;
    10)
      wrong_greens=$((wrong_greens + 1))
      fail output
      ;;
    11 | 12)
      fail timeout
      ;;
    13 | 15)
      fail tool
      ;;
    14)
      fail setup
      ;;
    16)
      fail output
      ;;
    17)
      fail restoration
      ;;
    *)
      fail tool
      ;;
  esac
  clear_run_overrides
  if ! remove_case "$case_root"; then
    fail cleanup
  fi
}

run_harness_guard_oracles() {
  local guard_root="$test_root/harness-guards"
  mkdir -m 700 -- "$guard_root"
  run_stdout="$guard_root/stdout"
  run_stderr="$guard_root/stderr"
  : >"$run_stderr"

  printf '%s\n' "$result_prefix result=rejected category=input" >"$run_stdout"
  run_status=0
  run_restored=1
  capture_red_classification input
  [[ $classification_status == 10 ]] || fail coverage
  harness_guards=$((harness_guards + 1))

  run_status=124
  capture_red_classification input
  [[ $classification_status == 11 ]] || fail coverage
  harness_guards=$((harness_guards + 1))

  run_status=137
  capture_red_classification input
  [[ $classification_status == 12 ]] || fail coverage
  harness_guards=$((harness_guards + 1))

  run_status=127
  capture_red_classification input
  [[ $classification_status == 13 ]] || fail coverage
  harness_guards=$((harness_guards + 1))

  run_status=1
  capture_red_classification input 0 1
  [[ $classification_status == 14 ]] || fail coverage
  harness_guards=$((harness_guards + 1))

  printf '%s\n' "$result_prefix result=rejected category=repository" >"$run_stdout"
  capture_red_classification input 1 1
  [[ $classification_status == 16 ]] || fail coverage
  harness_guards=$((harness_guards + 1))

  printf '%s\n%s\n' \
    "$result_prefix result=rejected category=input" \
    'synthetic-extra-output' >"$run_stdout"
  capture_red_classification input 1 1
  [[ $classification_status == 16 ]] || fail coverage
  harness_guards=$((harness_guards + 1))

  printf '%s\n' "$result_prefix result=rejected category=input" >"$run_stdout"
  capture_red_classification input 1 0
  [[ $classification_status == 17 ]] || fail coverage
  harness_guards=$((harness_guards + 1))

  rm -rf -- "$guard_root"

  local tool_case tool_path
  tool_case=$(copy_case harness-guard-unavailable-child-git full)
  tool_path="$tool_case/tool-path"
  mkdir -m 700 -- "$tool_path"
  ln -s -- "$real_java" "$tool_path/java"
  run_driver "$tool_case" "PATH=$tool_path"
  if ((run_status != 2 || run_restored != 1)) || [[ -s $run_stderr ]] ||
     ! exact_bytes "$run_stdout" \
       "$result_prefix result=error category=tool"; then
    fail coverage
  fi
  harness_guards=$((harness_guards + 1))
  remove_case "$tool_case" || fail cleanup

  tool_case=$(copy_case harness-guard-child-git-exit-137 full)
  tool_path="$tool_case/tool-path"
  mkdir -m 700 -- "$tool_path"
  ln -s -- "$real_java" "$tool_path/java"
  cat >"$tool_path/git" <<'SH'
#!/bin/sh
exit 137
SH
  chmod 700 -- "$tool_path/git"
  run_driver "$tool_case" "PATH=$tool_path"
  if ((run_status != 2 || run_restored != 1)) || [[ -s $run_stderr ]] ||
     ! exact_bytes "$run_stdout" \
       "$result_prefix result=error category=tool"; then
    fail coverage
  fi
  harness_guards=$((harness_guards + 1))
  remove_case "$tool_case" || fail cleanup

  tool_case=$(copy_case harness-guard-source-incident-regular full)
  printf x >"$tool_case/repository/SHOULD_NOT_CREATE"
  chmod 755 -- "$tool_case/repository/SHOULD_NOT_CREATE"
  if source_incident_path_is_absent "$tool_case/repository" >/dev/null; then
    fail coverage
  fi
  harness_guards=$((harness_guards + 1))
  remove_case "$tool_case" || fail cleanup

  tool_case=$(copy_case harness-guard-source-incident-symlink full)
  ln -s -- synthetic-public-target \
    "$tool_case/repository/SHOULD_NOT_CREATE"
  if source_incident_path_is_absent "$tool_case/repository" >/dev/null; then
    fail coverage
  fi
  harness_guards=$((harness_guards + 1))
  remove_case "$tool_case" || fail cleanup

  tool_case=$(copy_case harness-guard-source-incident-directory full)
  mkdir -- "$tool_case/repository/SHOULD_NOT_CREATE"
  if source_incident_path_is_absent "$tool_case/repository" >/dev/null; then
    fail coverage
  fi
  harness_guards=$((harness_guards + 1))
  remove_case "$tool_case" || fail cleanup

  tool_case=$(copy_case harness-guard-source-incident-index-only full)
  "$real_git" -C "$tool_case/repository" update-index --add \
    --cacheinfo "100644,$incident_blob,SHOULD_NOT_CREATE"
  if source_incident_path_is_absent "$tool_case/repository" >/dev/null; then
    fail coverage
  fi
  harness_guards=$((harness_guards + 1))
  remove_case "$tool_case" || fail cleanup

  tool_case=$(copy_case harness-guard-source-incident-head-only full)
  "$real_git" -C "$tool_case/repository" update-ref HEAD "$base_commit"
  if source_incident_path_is_absent "$tool_case/repository" >/dev/null; then
    fail coverage
  fi
  harness_guards=$((harness_guards + 1))
  remove_case "$tool_case" || fail cleanup
}
run_harness_guard_oracles

mutate_record() {
  local source=$1
  local destination=$2
  local mutation=$3
  python3 - "$source" "$destination" "$mutation" <<'PY'
import sys
from pathlib import Path

source = Path(sys.argv[1]).read_bytes()
destination = Path(sys.argv[2])
mutation = sys.argv[3]
lines = source.splitlines(keepends=True)
if not source.endswith(b"\n") or len(lines) < 3:
    raise SystemExit(1)

if mutation == "wrong-record-identity":
    lines[0] = b"fixtureguard.recovery.unknown.v1\n"
    result = b"".join(lines)
elif mutation == "truncated-value":
    target = len(lines) - 1
    lines[target] = lines[target].split(b"=", 1)[0] + b"=\n"
    result = b"".join(lines)
elif mutation == "missing-field":
    result = b"".join(lines[:-1])
elif mutation == "duplicate-field":
    result = b"".join(lines[:2] + [lines[1]] + lines[2:])
elif mutation == "reordered-fields":
    result = b"".join(lines[:1] + [lines[2], lines[1]] + lines[3:])
elif mutation == "extra-optional-field":
    result = b"".join(lines) + b"optional=synthetic\n"
elif mutation == "comment-field":
    result = b"".join(lines) + b"# synthetic\n"
elif mutation == "bom":
    result = b"\xef\xbb\xbf" + source
elif mutation == "non-utf8":
    result = b"\xff" + source
elif mutation == "crlf":
    result = source.replace(b"\n", b"\r\n")
elif mutation == "lone-cr":
    result = source.replace(b"\n", b"\r", 1)
elif mutation == "missing-final-lf":
    result = source[:-1]
elif mutation == "extra-final-lf":
    result = source + b"\n"
elif mutation == "leading-field-name-whitespace":
    lines[1] = b" " + lines[1]
    result = b"".join(lines)
elif mutation == "whitespace-around-equals":
    lines[1] = lines[1].replace(b"=", b" =", 1)
    result = b"".join(lines)
elif mutation == "trailing-value-whitespace":
    lines[1] = lines[1][:-1] + b" \n"
    result = b"".join(lines)
elif mutation == "trailing-byte":
    result = source + b"x"
else:
    raise SystemExit(1)
destination.write_bytes(result)
PY
}

replace_field() {
  local path=$1
  local field=$2
  local replacement=$3
  python3 - "$path" "$field" "$replacement" <<'PY'
import sys
from pathlib import Path

path = Path(sys.argv[1])
prefix = (sys.argv[2] + "=").encode("ascii")
replacement = (sys.argv[2] + "=" + sys.argv[3] + "\n").encode("ascii")
lines = path.read_bytes().splitlines(keepends=True)
matches = [index for index, line in enumerate(lines) if line.startswith(prefix)]
if len(matches) != 1:
    raise SystemExit(1)
lines[matches[0]] = replacement
path.write_bytes(b"".join(lines))
PY
}

signature_hex_mutation() {
  local path=$1
  local mutation=$2
  python3 - "$path" "$mutation" <<'PY'
import sys
from pathlib import Path

path = Path(sys.argv[1])
mutation = sys.argv[2]
lines = path.read_text("ascii").splitlines()
prefix = "ed25519Signature="
matches = [index for index, line in enumerate(lines) if line.startswith(prefix)]
if len(matches) != 1:
    raise SystemExit(1)
index = matches[0]
value = lines[index][len(prefix):]
if mutation == "invalid":
    value = ("1" if value[0] != "1" else "2") + value[1:]
elif mutation == "uppercase":
    value = value.upper()
    if value == value.lower():
        value = "A" + value[1:]
elif mutation == "nonhex":
    value = "g" + value[1:]
elif mutation == "short":
    value = value[:-2]
elif mutation == "long":
    value = value + "00"
else:
    raise SystemExit(1)
lines[index] = prefix + value
path.write_text("\n".join(lines) + "\n", "ascii")
PY
}

run_production_main_positive() {
  local label=$1
  local case_root=$2
  local repository="$case_root/repository"
  local anchor="$case_root/trust/anchor.txt"
  local public_key="$case_root/trust/public.der"
  local authorization="$case_root/trust/authorization.txt"
  local signature="$case_root/trust/signature.txt"
  local snapshot_before="$case_root/snapshot-before"
  local snapshot_after="$case_root/snapshot-after"
  local stdout_path="$case_root/stdout"
  local stderr_path="$case_root/stderr"
  local status
  register_case "$label"
  semantic_snapshot "$case_root" "$snapshot_before" || fail fixture
  if timeout --foreground --signal=TERM --kill-after=2s 15s \
    env -i \
      "HOME=$private_home" \
      'LANG=C' 'LC_ALL=C' "PATH=$validated_path" 'TZ=UTC' \
      'GIT_CONFIG_GLOBAL=/dev/null' 'GIT_CONFIG_NOSYSTEM=1' \
      'GIT_NO_LAZY_FETCH=1' 'GIT_NO_REPLACE_OBJECTS=1' \
      java -cp "$classes_root" FirstGaRecoveryAuthorizationTool \
        "$repository" "$anchor" "$public_key" "$authorization" "$signature" \
        >"$stdout_path" 2>"$stderr_path"; then
    status=0
  else
    status=$?
  fi
  semantic_snapshot "$case_root" "$snapshot_after" || fail restoration
  if ((status != 0)) || [[ -s $stdout_path || -s $stderr_path ]] ||
     ! cmp -s -- "$snapshot_before" "$snapshot_after"; then
    fail output
  fi
  positives=$((positives + 1))
  remove_case "$case_root" || fail cleanup
}

# Eight positive paths: all four D027 repository envelopes, explicit-input
# resistance to hosted/candidate/ambient decoys, repeatability, exact JCA
# identity use, and the silent production-main wiring.
positive_case=$(copy_case positive-full-history full)
expect_positive positive-full-history "$positive_case" full-history

positive_case=$(copy_case positive-depth-one-pr depth-pr)
expect_positive positive-depth-one-pr "$positive_case" depth-one-pull-request-merge

positive_case=$(copy_case positive-post-squash-full full-post)
expect_positive positive-post-squash-full "$positive_case" post-squash-full-history

positive_case=$(copy_case positive-post-squash-depth depth-post)
expect_positive positive-post-squash-depth "$positive_case" post-squash-depth-one

positive_case=$(copy_case positive-hosted-decoys-ignored full)
expect_positive positive-hosted-decoys-ignored "$positive_case" full-history \
  'CI=true' \
  'GITHUB_ACTIONS=true' \
  'GITHUB_REF=refs/pull/152/merge' \
  'GITHUB_EVENT_NAME=pull_request' \
  'GITHUB_ISSUE_NUMBER=152' \
  'GITHUB_COMMENT_BODY=synthetic-public-comment-decoy' \
  'GITHUB_LABEL_NAME=synthetic-public-label-decoy' \
  'FIXTUREGUARD_RECOVERY_AUTHORITY=synthetic-candidate-local'

positive_case=$(copy_case positive-candidate-decoys-ignored full)
mkdir -m 700 -- "$positive_case/repository/.git/fixtureguard-recovery"
cp -- "$positive_case/trust/"* \
  "$positive_case/repository/.git/fixtureguard-recovery/"
chmod 600 -- "$positive_case/repository/.git/fixtureguard-recovery/"*
expect_positive positive-candidate-decoys-ignored "$positive_case" full-history

positive_case=$(copy_case positive-repeat-independent full)
expect_positive positive-repeat-independent "$positive_case" full-history

positive_case=$(copy_case positive-production-main-silent full)
run_production_main_positive positive-production-main-silent "$positive_case"

# Explicit-input and independent-trust isolation: 14 expected-red cases.
for missing_input in anchor public-key authorization signature; do
  label="missing-explicit-$missing_input"
  case_root=$(copy_case "$label" full)
  case "$missing_input" in
    anchor)
      rm -- "$case_root/trust/anchor.txt"
      ;;
    public-key)
      rm -- "$case_root/trust/public.der"
      ;;
    authorization)
      rm -- "$case_root/trust/authorization.txt"
      ;;
    signature)
      rm -- "$case_root/trust/signature.txt"
      ;;
  esac
  expect_red "$label" "$case_root" input
done

case_root=$(copy_case external-input-stable-symlink full)
mv -- "$case_root/trust/anchor.txt" "$case_root/stable-anchor-target.txt"
ln -s -- ../stable-anchor-target.txt "$case_root/trust/anchor.txt"
expect_red external-input-stable-symlink "$case_root" input

case_root=$(copy_case external-input-hardlink-alias full)
ln -- "$case_root/trust/anchor.txt" "$case_root/stable-anchor-alias.txt"
expect_red external-input-hardlink-alias "$case_root" input

for local_input in anchor public-key authorization signature; do
  label="candidate-local-$local_input"
  case_root=$(copy_case "$label" full)
  local_trust="$case_root/repository/.git/fixtureguard-recovery"
  mkdir -m 700 -- "$local_trust"
  cp -- "$case_root/trust/"* "$local_trust/"
  chmod 600 -- "$local_trust/"*
  case "$local_input" in
    anchor)
      run_anchor_override="$local_trust/anchor.txt"
      ;;
    public-key)
      run_public_key_override="$local_trust/public.der"
      ;;
    authorization)
      run_authorization_override="$local_trust/authorization.txt"
      ;;
    signature)
      run_signature_override="$local_trust/signature.txt"
      ;;
  esac
  expect_red "$label" "$case_root" input
done

case_root=$(copy_case substituted-candidate-local-expectations full)
printf '%s\n' 'synthetic substituted verifier' \
  >>"$case_root/repository/scripts/FirstGaRecoveryAuthorizationTool.java"
"$real_git" -C "$case_root/repository" add -- \
  scripts/FirstGaRecoveryAuthorizationTool.java
env "${git_environment[@]}" GIT_AUTHOR_DATE=2001-02-03T04:06:01Z \
  GIT_COMMITTER_DATE=2001-02-03T04:06:01Z \
  "$real_git" -C "$case_root/repository" -c commit.gpgSign=false \
    -c core.hooksPath=/dev/null commit -q -m 'synthetic substituted candidate'
mkdir -m 700 -- "$case_root/repository/.git/fixtureguard-recovery"
cp -- "$case_root/trust/"* \
  "$case_root/repository/.git/fixtureguard-recovery/"
expect_red substituted-candidate-local-expectations "$case_root" provenance

case_root=$(copy_case substituted-candidate-complete-local-trust full)
local_trust="$case_root/repository/.git/fixtureguard-recovery"
mkdir -m 700 -- "$local_trust"
cp -- "$case_root/trust/"* "$local_trust/"
printf '%s\n' 'synthetic candidate-local anchor decoy' \
  >"$local_trust/anchor.txt"
printf '%s\n' 'synthetic candidate-local public-key decoy' \
  >"$local_trust/public.der"
printf '%s\n' 'synthetic candidate-local authorization decoy' \
  >"$local_trust/authorization.txt"
printf '%s\n' 'synthetic candidate-local signature decoy' \
  >"$local_trust/signature.txt"
chmod 600 -- "$local_trust/"*
run_anchor_override="$local_trust/anchor.txt"
run_public_key_override="$local_trust/public.der"
run_authorization_override="$local_trust/authorization.txt"
run_signature_override="$local_trust/signature.txt"
expect_red substituted-candidate-complete-local-trust "$case_root" input

case_root=$(copy_case hosted-metadata-cannot-supply-authority full)
rm -- "$case_root/trust/anchor.txt"
mkdir -m 700 -- "$case_root/repository/.git/fixtureguard-recovery"
cp -- "$master_records/anchor.txt" \
  "$case_root/repository/.git/fixtureguard-recovery/anchor.txt"
cp -- "$master_records/anchor.txt" "$case_root/hosted-anchor-decoy.txt"
chmod 600 -- \
  "$case_root/repository/.git/fixtureguard-recovery/anchor.txt" \
  "$case_root/hosted-anchor-decoy.txt"
"$real_git" -C "$case_root/repository" config fixtureguard.recovery.anchor \
  .git/fixtureguard-recovery/anchor.txt
expect_red hosted-metadata-cannot-supply-authority "$case_root" input \
  'CI=true' 'GITHUB_ACTIONS=true' 'GITHUB_REF=refs/pull/152/merge' \
  'GITHUB_EVENT_NAME=issue_comment' 'GITHUB_ISSUE_NUMBER=152' \
  'GITHUB_COMMENT_BODY=synthetic-public-authority-decoy' \
  'GITHUB_LABEL_NAME=synthetic-public-authority-decoy' \
  "FIXTUREGUARD_RECOVERY_ANCHOR=$case_root/hosted-anchor-decoy.txt"

case_root=$(copy_case release-credential-cannot-supply-key full)
rm -- "$case_root/trust/public.der"
mkdir -m 700 -- "$private_home/.m2" "$private_home/.gnupg"
printf '%s\n' '<settings><servers/></settings>' >"$private_home/.m2/settings.xml"
printf '%s\n' 'synthetic public release-key decoy' >"$private_home/.gnupg/public-decoy"
chmod 600 -- "$private_home/.m2/settings.xml" "$private_home/.gnupg/public-decoy"
expect_red release-credential-cannot-supply-key "$case_root" input

# Exact canonical byte grammar: 17 independent mutations for each record.
record_mutations=(
  wrong-record-identity
  truncated-value
  missing-field
  duplicate-field
  reordered-fields
  extra-optional-field
  comment-field
  bom
  non-utf8
  crlf
  lone-cr
  missing-final-lf
  extra-final-lf
  leading-field-name-whitespace
  whitespace-around-equals
  trailing-value-whitespace
  trailing-byte
)
for record_kind in anchor authorization signature; do
  case "$record_kind" in
    anchor)
      record_file=anchor.txt
      record_category=anchor-record
      ;;
    authorization)
      record_file=authorization.txt
      record_category=authorization-record
      ;;
    signature)
      record_file=signature.txt
      record_category=signature-record
      ;;
  esac
  for mutation in "${record_mutations[@]}"; do
    label="$record_kind-record-$mutation"
    case_root=$(copy_case "$label" full)
    mutate_record "$case_root/trust/$record_file" \
      "$case_root/trust/$record_file.mutated" "$mutation"
    mv -- "$case_root/trust/$record_file.mutated" \
      "$case_root/trust/$record_file"
    chmod 600 -- "$case_root/trust/$record_file"
    expect_red "$label" "$case_root" "$record_category"
  done
done

retarget_public_key_identity() {
  local case_root=$1
  local digest
  if ! digest=$(sha256sum -- "$case_root/trust/public.der" | cut -d ' ' -f 1) ||
     [[ ! $digest =~ ^[0-9a-f]{64}$ ]]; then
    return 1
  fi
  replace_field "$case_root/trust/anchor.txt" publicKeySpkiSha256 "$digest"
  replace_field "$case_root/trust/authorization.txt" publicKeySpkiSha256 "$digest"
  sign_authorization "$case_root/trust/authorization.txt" \
    "$case_root/trust/signature.txt" "$digest"
}

resign_case_authorization() {
  local case_root=$1
  sign_authorization "$case_root/trust/authorization.txt" \
    "$case_root/trust/signature.txt"
}

# Public-key encoding, identity, and detached-signature authentication: 14
# expected-red cases. Malformed keys are retargeted in all three records so the
# key parser, rather than an earlier digest mismatch, owns their rejection.
for key_mutation in single-byte truncated trailing noncanonical-outer \
  noncanonical-inner wrong-algorithm; do
  label="public-key-$key_mutation"
  case_root=$(copy_case "$label" full)
  case "$key_mutation" in
    single-byte)
      printf '\060' >"$case_root/trust/public.der"
      ;;
    truncated)
      python3 - "$case_root/trust/public.der" <<'PY'
import sys
from pathlib import Path
path = Path(sys.argv[1])
path.write_bytes(path.read_bytes()[:-1])
PY
      ;;
    trailing)
      printf '\000' >>"$case_root/trust/public.der"
      ;;
    noncanonical-outer | noncanonical-inner)
      noncanonical_kind=${key_mutation#noncanonical-}
      if ! (
        CDPATH= cd -- "$case_root/trust"
        java -cp "$classes_root" SyntheticEd25519Helper noncanonical \
          public.der "$noncanonical_kind"
      ) >/dev/null 2>&1; then
        fail fixture
      fi
      mv -- "$case_root/trust/noncanonical.der" \
        "$case_root/trust/public.der"
      ;;
    wrong-algorithm)
      if ! java -cp "$classes_root" SyntheticEd25519Helper wrong-algorithm \
           "$case_root/trust/public.der" >/dev/null 2>&1; then
        fail fixture
      fi
      ;;
  esac
  chmod 600 -- "$case_root/trust/public.der"
  retarget_public_key_identity "$case_root" || fail fixture
  expect_red "$label" "$case_root" public-key
done

case_root=$(copy_case public-key-spki-digest-mismatch full)
replace_field "$case_root/trust/anchor.txt" publicKeySpkiSha256 \
  aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa
replace_field "$case_root/trust/authorization.txt" publicKeySpkiSha256 \
  aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa
sign_authorization "$case_root/trust/authorization.txt" \
  "$case_root/trust/signature.txt" \
  aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa \
  || fail fixture
expect_red public-key-spki-digest-mismatch "$case_root" identity

case_root=$(copy_case anchor-authorization-key-digest-mismatch full)
replace_field "$case_root/trust/authorization.txt" publicKeySpkiSha256 \
  bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb
resign_case_authorization "$case_root" || fail fixture
expect_red anchor-authorization-key-digest-mismatch "$case_root" identity

case_root=$(copy_case signature-envelope-key-digest-mismatch full)
replace_field "$case_root/trust/signature.txt" publicKeySpkiSha256 \
  cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc
expect_red signature-envelope-key-digest-mismatch "$case_root" identity

case_root=$(copy_case detached-signature-invalid full)
signature_hex_mutation "$case_root/trust/signature.txt" invalid
expect_red detached-signature-invalid "$case_root" authentication

for signature_mutation in uppercase nonhex short long; do
  label="signature-text-$signature_mutation"
  case_root=$(copy_case "$label" full)
  signature_hex_mutation "$case_root/trust/signature.txt" \
    "$signature_mutation"
  expect_red "$label" "$case_root" signature-record
done

# Every canonical-but-wrong signed semantic field is independently rejected as
# identity evidence. The authorization remains correctly signed after each
# field mutation so authentication cannot mask the intended check: 26 cases.
anchor_fields=(
  repository purpose decisionCommit bootstrapCommit verifierSha256
  publicKeySpkiSha256 keyAlias
)
anchor_values=(
  Other/fixtureguard
  issue-152-other
  2222222222222222222222222222222222222222
  2222222222222222222222222222222222222222
  2222222222222222222222222222222222222222222222222222222222222222
  2222222222222222222222222222222222222222222222222222222222222222
  fixtureguard-issue-152-recovery-other
)
for index in "${!anchor_fields[@]}"; do
  field=${anchor_fields[$index]}
  label="anchor-field-${field}"
  label=$(printf '%s' "$label" | sed -E 's/([a-z0-9])([A-Z])/\1-\2/g' | tr 'A-Z' 'a-z')
  case_root=$(copy_case "$label" full)
  replace_field "$case_root/trust/anchor.txt" "$field" \
    "${anchor_values[$index]}"
  expect_red "$label" "$case_root" identity
done

authorization_fields=(
  repository purpose decisionCommit bootstrapCommit verifierSha256
  publicKeySpkiSha256 baseCommit baseTree candidateHead candidateTree
  authorizedChangeCount authorizedChange0Status authorizedChange0Path
  authorizedChange0PriorMode authorizedChange0PriorBlob workflowPath
  workflowBlob postSquashParent postSquashTree
)
authorization_values=(
  Other/fixtureguard
  issue-152-other
  3333333333333333333333333333333333333333
  3333333333333333333333333333333333333333
  3333333333333333333333333333333333333333333333333333333333333333
  3333333333333333333333333333333333333333333333333333333333333333
  3333333333333333333333333333333333333333
  3333333333333333333333333333333333333333
  "$workflow_blob"
  3333333333333333333333333333333333333333
  2
  M
  OTHER
  100755
  3333333333333333333333333333333333333333
  .github/workflows/other.yml
  3333333333333333333333333333333333333333
  3333333333333333333333333333333333333333
  3333333333333333333333333333333333333333
)
authorization_categories=(
  identity identity identity identity identity identity identity provenance
  provenance identity identity identity identity identity identity identity
  identity identity identity
)
for index in "${!authorization_fields[@]}"; do
  field=${authorization_fields[$index]}
  label="authorization-field-${field}"
  label=$(printf '%s' "$label" | sed -E 's/([a-z0-9])([A-Z])/\1-\2/g' | tr 'A-Z' 'a-z')
  case_root=$(copy_case "$label" full)
  replace_field "$case_root/trust/authorization.txt" "$field" \
    "${authorization_values[$index]}"
  resign_case_authorization "$case_root" || fail fixture
  expect_red "$label" "$case_root" "${authorization_categories[$index]}"
done

commit_case_change() {
  local repository=$1
  local label=$2
  "$real_git" -C "$repository" add -A -- .
  env "${git_environment[@]}" GIT_AUTHOR_DATE=2001-02-03T04:10:00Z \
    GIT_COMMITTER_DATE=2001-02-03T04:10:00Z \
    "$real_git" -C "$repository" -c commit.gpgSign=false \
      -c core.hooksPath=/dev/null commit -q --allow-empty -m "$label"
}

refresh_full_history_authorization() {
  local case_root=$1
  local selected_base=$2
  local selected_candidate=$3
  local selected_base_tree selected_candidate_tree
  selected_base_tree=$(
    "$real_git" -C "$case_root/repository" rev-parse "$selected_base^{tree}"
  ) || return 1
  selected_candidate_tree=$(
    "$real_git" -C "$case_root/repository" rev-parse "$selected_candidate^{tree}"
  ) || return 1
  write_authorization "$case_root/trust/authorization.txt" \
    "$selected_base" "$selected_base_tree" \
    "$selected_candidate" "$selected_candidate_tree"
  resign_case_authorization "$case_root"
}

prepare_delta_case() {
  local label=$1
  local mutation=$2
  local case_root repository selected_base selected_candidate
  case_root=$(copy_case "$label" full)
  repository="$case_root/repository"
  "$real_git" -C "$repository" checkout -q --detach "$base_commit"
  selected_base=$base_commit

  case "$mutation" in
    wrong-prior-blob)
      printf y >"$repository/SHOULD_NOT_CREATE"
      commit_case_change "$repository" "$label-base" || return 1
      selected_base=$("$real_git" -C "$repository" rev-parse HEAD)
      rm -- "$repository/SHOULD_NOT_CREATE"
      ;;
    wrong-prior-mode)
      chmod 755 -- "$repository/SHOULD_NOT_CREATE"
      commit_case_change "$repository" "$label-base" || return 1
      selected_base=$("$real_git" -C "$repository" rev-parse HEAD)
      rm -- "$repository/SHOULD_NOT_CREATE"
      ;;
    missing-deletion)
      ;;
    incident-modified)
      printf y >"$repository/SHOULD_NOT_CREATE"
      ;;
    incident-executable)
      chmod 755 -- "$repository/SHOULD_NOT_CREATE"
      ;;
    incident-symlink)
      rm -- "$repository/SHOULD_NOT_CREATE"
      ln -s -- synthetic-public-target "$repository/SHOULD_NOT_CREATE"
      ;;
    incident-tree)
      rm -- "$repository/SHOULD_NOT_CREATE"
      mkdir -- "$repository/SHOULD_NOT_CREATE"
      printf x >"$repository/SHOULD_NOT_CREATE/child"
      ;;
    incident-renamed)
      mv -- "$repository/SHOULD_NOT_CREATE" \
        "$repository/SHOULD_NOT_CREATE.renamed"
      ;;
    incident-copied)
      cp -- "$repository/SHOULD_NOT_CREATE" "$repository/incident-copy"
      rm -- "$repository/SHOULD_NOT_CREATE"
      ;;
    extra-add)
      rm -- "$repository/SHOULD_NOT_CREATE"
      printf '%s\n' synthetic >"$repository/extra.txt"
      ;;
    extra-modify)
      rm -- "$repository/SHOULD_NOT_CREATE"
      printf '%s\n' 'synthetic modified ordinary' >"$repository/ordinary.txt"
      ;;
    extra-delete)
      rm -- "$repository/SHOULD_NOT_CREATE" "$repository/ordinary.txt"
      ;;
    workflow-modified)
      rm -- "$repository/SHOULD_NOT_CREATE"
      printf '%s\n' 'name: synthetic-modified' \
        >"$repository/.github/workflows/ci.yml"
      ;;
    workflow-deleted)
      rm -- "$repository/SHOULD_NOT_CREATE" \
        "$repository/.github/workflows/ci.yml"
      ;;
    workflow-executable)
      rm -- "$repository/SHOULD_NOT_CREATE"
      chmod 755 -- "$repository/.github/workflows/ci.yml"
      ;;
    workflow-symlink)
      rm -- "$repository/SHOULD_NOT_CREATE" \
        "$repository/.github/workflows/ci.yml"
      ln -s -- synthetic-public-workflow \
        "$repository/.github/workflows/ci.yml"
      ;;
    *)
      return 1
      ;;
  esac
  commit_case_change "$repository" "$label-candidate" || return 1
  selected_candidate=$("$real_git" -C "$repository" rev-parse HEAD) || return 1
  refresh_full_history_authorization \
    "$case_root" "$selected_base" "$selected_candidate" || return 1
  printf '%s' "$case_root"
}

# Signed commit identities are refreshed for every disposable candidate so
# these 16 cases reach the exact unauthorized-delta/prior-object check.
delta_mutations=(
  missing-deletion wrong-prior-blob wrong-prior-mode incident-modified
  incident-executable incident-symlink incident-tree incident-renamed
  incident-copied extra-add extra-modify extra-delete workflow-modified
  workflow-deleted workflow-executable workflow-symlink
)
for delta_mutation in "${delta_mutations[@]}"; do
  label="delta-$delta_mutation"
  case_root=$(prepare_delta_case "$label" "$delta_mutation") || fail fixture
  delta_category=provenance
  if [[ $delta_mutation == missing-deletion ]]; then
    delta_category=identity
  fi
  expect_red "$label" "$case_root" "$delta_category"
done

raw_commit_object() {
  local repository=$1
  local tree=$2
  local message=$3
  shift 3
  {
    printf 'tree %s\n' "$tree"
    local parent
    for parent in "$@"; do
      printf 'parent %s\n' "$parent"
    done
    printf '%s\n' \
      'author FixtureGuard Synthetic Test <fixtureguard-synthetic@example.invalid> 981173106 +0000' \
      'committer FixtureGuard Synthetic Test <fixtureguard-synthetic@example.invalid> 981173106 +0000' \
      '' "$message"
  } | "$real_git" -C "$repository" hash-object -t commit -w --stdin
}

empty_tree_object() {
  local repository=$1
  "$real_git" -C "$repository" hash-object -t tree -w --stdin </dev/null
}

install_case_head() {
  local repository=$1
  local commit=$2
  "$real_git" -C "$repository" checkout -q -f --detach "$commit"
}

copy_commit_object() {
  local source=$1
  local destination=$2
  local object=$3
  local written
  written=$(
    "$real_git" -C "$source" cat-file commit "$object" |
      "$real_git" -C "$destination" hash-object -t commit -w --stdin
  ) || return 1
  [[ $written == "$object" ]]
}

write_case_shallow() {
  local repository=$1
  shift
  local shallow_path="$repository/.git/shallow"
  : >"$shallow_path"
  local object
  for object in "$@"; do
    printf '%s\n' "$object" >>"$shallow_path"
  done
  chmod 644 -- "$shallow_path"
}

set_full_topology_authorization() {
  local case_root=$1
  local selected_base=$2
  local selected_base_tree=$3
  local selected_candidate=$4
  local selected_candidate_tree=$5
  write_authorization "$case_root/trust/authorization.txt" \
    "$selected_base" "$selected_base_tree" \
    "$selected_candidate" "$selected_candidate_tree"
  resign_case_authorization "$case_root"
}

# Full-history topology and explicit non-shallow state: 8 expected-red cases.
case_root=$(copy_case full-parent-count-zero full)
repository="$case_root/repository"
new_head=$(raw_commit_object "$repository" "$candidate_tree" \
  full-parent-count-zero) || fail fixture
install_case_head "$repository" "$new_head" || fail fixture
set_full_topology_authorization "$case_root" "$base_commit" "$base_tree" \
  "$new_head" "$candidate_tree" || fail fixture
expect_red full-parent-count-zero "$case_root" provenance

case_root=$(copy_case full-parent-count-two full)
repository="$case_root/repository"
new_head=$(raw_commit_object "$repository" "$candidate_tree" \
  full-parent-count-two "$base_commit" "$candidate_commit") || fail fixture
install_case_head "$repository" "$new_head" || fail fixture
set_full_topology_authorization "$case_root" "$base_commit" "$base_tree" \
  "$new_head" "$candidate_tree" || fail fixture
expect_red full-parent-count-two "$case_root" provenance

case_root=$(copy_case full-parent-identity-mismatch full)
repository="$case_root/repository"
new_head=$(raw_commit_object "$repository" "$candidate_tree" \
  full-parent-identity-mismatch "$candidate_commit") || fail fixture
install_case_head "$repository" "$new_head" || fail fixture
set_full_topology_authorization "$case_root" "$base_commit" "$base_tree" \
  "$new_head" "$candidate_tree" || fail fixture
expect_red full-parent-identity-mismatch "$case_root" provenance

case_root=$(copy_case full-candidate-tree-mismatch full)
repository="$case_root/repository"
other_tree=$(empty_tree_object "$repository") || fail fixture
new_head=$(raw_commit_object "$repository" "$other_tree" \
  full-candidate-tree-mismatch "$base_commit") || fail fixture
install_case_head "$repository" "$new_head" || fail fixture
set_full_topology_authorization "$case_root" "$base_commit" "$base_tree" \
  "$new_head" "$candidate_tree" || fail fixture
expect_red full-candidate-tree-mismatch "$case_root" provenance

case_root=$(copy_case full-base-tree-mismatch full)
repository="$case_root/repository"
other_tree=$(empty_tree_object "$repository") || fail fixture
other_base=$(raw_commit_object "$repository" "$other_tree" \
  full-base-tree-mismatch-base) || fail fixture
new_head=$(raw_commit_object "$repository" "$candidate_tree" \
  full-base-tree-mismatch-candidate "$other_base") || fail fixture
install_case_head "$repository" "$new_head" || fail fixture
set_full_topology_authorization "$case_root" "$other_base" "$base_tree" \
  "$new_head" "$candidate_tree" || fail fixture
expect_red full-base-tree-mismatch "$case_root" provenance

make_template depth-candidate candidate one || fail fixture
if [[ $("$real_git" -C "$templates_root/depth-candidate" \
          rev-parse --is-shallow-repository) != true ]] ||
   [[ $(object_type_or_missing "$templates_root/depth-candidate" \
          "$base_commit") != missing ]]; then
  fail fixture
fi

case_root=$(copy_case full-shallow-claim depth-candidate)
expect_red full-shallow-claim "$case_root" provenance

case_root=$(copy_case full-shallow-retained-base depth-candidate)
copy_commit_object "$source_repository" "$case_root/repository" \
  "$base_commit" || fail fixture
expect_red full-shallow-retained-base "$case_root" provenance

case_root=$(copy_case full-false-nonshallow-missing-base depth-candidate)
rm -- "$case_root/repository/.git/shallow"
expect_red full-false-nonshallow-missing-base "$case_root" provenance

prepare_depth_head_case() {
  local case_root=$1
  local tree=$2
  local message=$3
  shift 3
  local repository="$case_root/repository"
  local head
  head=$(raw_commit_object "$repository" "$tree" "$message" "$@") || return 1
  install_case_head "$repository" "$head" || return 1
  write_case_shallow "$repository" "$head" || return 1
  printf '%s' "$head"
}

# Genuine depth-one pull-request-merge proof: 13 expected-red cases.
case_root=$(copy_case depth-pr-parent-count-one depth-pr)
prepare_depth_head_case "$case_root" "$candidate_tree" \
  depth-pr-parent-count-one "$candidate_commit" >/dev/null || fail fixture
expect_red depth-pr-parent-count-one "$case_root" provenance

case_root=$(copy_case depth-pr-parent-count-three depth-pr)
prepare_depth_head_case "$case_root" "$candidate_tree" \
  depth-pr-parent-count-three "$base_commit" "$candidate_commit" \
  4444444444444444444444444444444444444444 >/dev/null || fail fixture
expect_red depth-pr-parent-count-three "$case_root" provenance

case_root=$(copy_case depth-pr-parent-order depth-pr)
prepare_depth_head_case "$case_root" "$candidate_tree" \
  depth-pr-parent-order "$candidate_commit" "$base_commit" \
  >/dev/null || fail fixture
expect_red depth-pr-parent-order "$case_root" provenance

case_root=$(copy_case depth-pr-base-identity depth-pr)
prepare_depth_head_case "$case_root" "$candidate_tree" \
  depth-pr-base-identity \
  5555555555555555555555555555555555555555 "$candidate_commit" \
  >/dev/null || fail fixture
expect_red depth-pr-base-identity "$case_root" provenance

case_root=$(copy_case depth-pr-candidate-identity depth-pr)
prepare_depth_head_case "$case_root" "$candidate_tree" \
  depth-pr-candidate-identity "$base_commit" \
  6666666666666666666666666666666666666666 \
  >/dev/null || fail fixture
expect_red depth-pr-candidate-identity "$case_root" provenance

case_root=$(copy_case depth-pr-tree-mismatch depth-pr)
other_tree=$(empty_tree_object "$case_root/repository") || fail fixture
prepare_depth_head_case "$case_root" "$other_tree" depth-pr-tree-mismatch \
  "$base_commit" "$candidate_commit" >/dev/null || fail fixture
expect_red depth-pr-tree-mismatch "$case_root" provenance

case_root=$(copy_case depth-pr-wrong-shallow-boundary depth-pr)
other_boundary=$(raw_commit_object "$case_root/repository" "$candidate_tree" \
  depth-pr-wrong-shallow-boundary) || fail fixture
write_case_shallow "$case_root/repository" "$other_boundary" || fail fixture
expect_red depth-pr-wrong-shallow-boundary "$case_root" provenance

case_root=$(copy_case depth-pr-missing-shallow-boundary depth-pr)
rm -- "$case_root/repository/.git/shallow"
expect_red depth-pr-missing-shallow-boundary "$case_root" provenance

case_root=$(copy_case depth-pr-retained-base depth-pr)
copy_commit_object "$source_repository" "$case_root/repository" \
  "$base_commit" || fail fixture
expect_red depth-pr-retained-base "$case_root" provenance

case_root=$(copy_case depth-pr-retained-candidate depth-pr)
copy_commit_object "$source_repository" "$case_root/repository" \
  "$candidate_commit" || fail fixture
expect_red depth-pr-retained-candidate "$case_root" provenance

case_root=$(copy_case depth-pr-retained-both depth-pr)
copy_commit_object "$source_repository" "$case_root/repository" \
  "$base_commit" || fail fixture
copy_commit_object "$source_repository" "$case_root/repository" \
  "$candidate_commit" || fail fixture
expect_red depth-pr-retained-both "$case_root" provenance

case_root=$(copy_case depth-pr-mixed-shallow-boundaries depth-pr)
other_boundary=$(raw_commit_object "$case_root/repository" "$candidate_tree" \
  depth-pr-mixed-shallow-boundaries) || fail fixture
write_case_shallow "$case_root/repository" "$merge_commit" \
  "$other_boundary" || fail fixture
expect_red depth-pr-mixed-shallow-boundaries "$case_root" provenance

case_root=$(copy_case depth-pr-unavailable-shallow-evidence depth-pr)
rm -- "$case_root/repository/.git/shallow"
mkdir -- "$case_root/repository/.git/shallow"
expect_red depth-pr-unavailable-shallow-evidence "$case_root" provenance

# Post-squash raw-parent/tree and shallow contradiction proof: 5 cases.
case_root=$(copy_case post-squash-parent-count-zero full-post)
new_head=$(raw_commit_object "$case_root/repository" "$candidate_tree" \
  post-squash-parent-count-zero) || fail fixture
install_case_head "$case_root/repository" "$new_head" || fail fixture
expect_red post-squash-parent-count-zero "$case_root" provenance

case_root=$(copy_case post-squash-parent-count-two full-post)
new_head=$(raw_commit_object "$case_root/repository" "$candidate_tree" \
  post-squash-parent-count-two "$base_commit" "$candidate_commit") \
  || fail fixture
install_case_head "$case_root/repository" "$new_head" || fail fixture
expect_red post-squash-parent-count-two "$case_root" provenance

case_root=$(copy_case post-squash-parent-identity full-post)
new_head=$(raw_commit_object "$case_root/repository" "$candidate_tree" \
  post-squash-parent-identity "$candidate_commit") || fail fixture
install_case_head "$case_root/repository" "$new_head" || fail fixture
expect_red post-squash-parent-identity "$case_root" provenance

case_root=$(copy_case post-squash-tree-mismatch full-post)
other_tree=$(empty_tree_object "$case_root/repository") || fail fixture
new_head=$(raw_commit_object "$case_root/repository" "$other_tree" \
  post-squash-tree-mismatch "$base_commit") || fail fixture
install_case_head "$case_root/repository" "$new_head" || fail fixture
expect_red post-squash-tree-mismatch "$case_root" provenance

case_root=$(copy_case post-squash-depth-retained-parent depth-post)
copy_commit_object "$source_repository" "$case_root/repository" \
  "$base_commit" || fail fixture
expect_red post-squash-depth-retained-parent "$case_root" provenance

make_git_probe_wrapper() {
  local case_root=$1
  local mode=$2
  local wrapper_root="$case_root/git-wrapper"
  mkdir -m 700 -- "$wrapper_root"
  if [[ ! $real_git =~ ^/[A-Za-z0-9._/-]+$ ||
        ! $mode =~ ^(shallow|object|delta)$ ]]; then
    return 1
  fi
  cat >"$wrapper_root/git" <<EOF
#!/bin/sh
mode=$mode
real_git=$real_git
for argument do
  case "\$mode:\$argument" in
    shallow:--is-shallow-repository | delta:diff-tree)
      exit 91
      ;;
    object:--batch-check=*)
      while IFS= read -r _; do :; done
      exit 91
      ;;
  esac
done
exec "\$real_git" "\$@"
EOF
  chmod 700 -- "$wrapper_root/git"
  printf '%s' "$wrapper_root"
}

# Repository identity, forbidden Git substitution surfaces, independently
# captured probe failures, sparse/lock evidence, and workspace integrity: 17
# expected-red cases.
case_root=$(copy_case repository-wrong-origin full)
"$real_git" -C "$case_root/repository" remote set-url origin \
  https://example.invalid/synthetic.git
expect_red repository-wrong-origin "$case_root" repository

case_root=$(copy_case repository-missing-origin full)
"$real_git" -C "$case_root/repository" config --unset-all remote.origin.url
expect_red repository-missing-origin "$case_root" repository

case_root=$(copy_case provenance-replacement-ref full)
"$real_git" -C "$case_root/repository" replace \
  "$candidate_commit" "$base_commit"
expect_red provenance-replacement-ref "$case_root" provenance

case_root=$(copy_case provenance-graft-file full)
mkdir -p -- "$case_root/repository/.git/info"
printf '%s %s\n' "$candidate_commit" "$base_commit" \
  >"$case_root/repository/.git/info/grafts"
expect_red provenance-graft-file "$case_root" provenance

case_root=$(copy_case provenance-alternates-file full)
mkdir -p -- "$case_root/repository/.git/objects/info"
printf '%s\n' "$source_repository/.git/objects" \
  >"$case_root/repository/.git/objects/info/alternates"
expect_red provenance-alternates-file "$case_root" provenance

case_root=$(copy_case provenance-object-directory-override full)
expect_red provenance-object-directory-override "$case_root" provenance \
  "GIT_OBJECT_DIRECTORY=$case_root/repository/.git/objects"

case_root=$(copy_case provenance-alternate-object-override full)
expect_red provenance-alternate-object-override "$case_root" provenance \
  "GIT_ALTERNATE_OBJECT_DIRECTORIES=$source_repository/.git/objects"

case_root=$(copy_case provenance-common-directory-override full)
expect_red provenance-common-directory-override "$case_root" provenance \
  "GIT_COMMON_DIR=$case_root/repository/.git"

case_root=$(copy_case provenance-sparse-config-evidence full)
"$real_git" -C "$case_root/repository" config core.sparseCheckout false
expect_red provenance-sparse-config-evidence "$case_root" provenance

case_root=$(copy_case provenance-index-lock-marker full)
: >"$case_root/repository/.git/index.lock"
expect_red provenance-index-lock-marker "$case_root" provenance

for failed_probe in shallow object delta; do
  label="provenance-failed-$failed_probe-probe"
  case_root=$(copy_case "$label" full)
  wrapper_root=$(make_git_probe_wrapper "$case_root" "$failed_probe") \
    || fail fixture
  expect_red "$label" "$case_root" provenance \
    "PATH=$wrapper_root:$validated_path"
done

case_root=$(copy_case workspace-staged-index-drift full)
printf '%s\n' 'synthetic staged drift' \
  >"$case_root/repository/ordinary.txt"
"$real_git" -C "$case_root/repository" add -- ordinary.txt
expect_red workspace-staged-index-drift "$case_root" workspace

case_root=$(copy_case workspace-unstaged-drift full)
printf '%s\n' 'synthetic unstaged drift' \
  >"$case_root/repository/ordinary.txt"
expect_red workspace-unstaged-drift "$case_root" workspace

case_root=$(copy_case workspace-untracked-drift full)
printf '%s\n' 'synthetic untracked drift' \
  >"$case_root/repository/untracked.txt"
expect_red workspace-untracked-drift "$case_root" workspace

case_root=$(copy_case workspace-assume-unchanged-index full)
"$real_git" -C "$case_root/repository" update-index \
  --assume-unchanged ordinary.txt
printf '%s\n' 'synthetic hidden worktree drift' \
  >"$case_root/repository/ordinary.txt"
expect_red workspace-assume-unchanged-index "$case_root" workspace

prepare_source_or_claim_case() {
  local label=$1
  local mutation=$2
  local case_root repository selected_candidate
  case_root=$(copy_case "$label" full)
  repository="$case_root/repository"
  "$real_git" -C "$repository" checkout -q --detach "$base_commit"
  rm -- "$repository/SHOULD_NOT_CREATE"
  case "$mutation" in
    verifier-missing)
      rm -- "$repository/scripts/FirstGaRecoveryAuthorizationTool.java"
      ;;
    verifier-modified)
      printf '%s\n' '// synthetic candidate substitution' \
        >>"$repository/scripts/FirstGaRecoveryAuthorizationTool.java"
      ;;
    verifier-executable)
      chmod 755 -- "$repository/scripts/FirstGaRecoveryAuthorizationTool.java"
      ;;
    verifier-symlink)
      rm -- "$repository/scripts/FirstGaRecoveryAuthorizationTool.java"
      ln -s -- synthetic-public-verifier \
        "$repository/scripts/FirstGaRecoveryAuthorizationTool.java"
      ;;
    false-repair-claim)
      printf '%s\n' 'synthetic false repair claim' \
        >"$repository/false-repair-claim.txt"
      ;;
    false-release-publication-claim)
      printf '%s\n' 'synthetic false release publication claim' \
        >"$repository/false-release-publication-claim.txt"
      ;;
    false-readiness-audit-claim)
      printf '%s\n' 'synthetic false readiness audit claim' \
        >"$repository/false-readiness-audit-claim.txt"
      ;;
    false-ga-claim)
      printf '%s\n' 'synthetic false ga claim' \
        >"$repository/false-ga-claim.txt"
      ;;
    *)
      return 1
      ;;
  esac
  commit_case_change "$repository" "$label" || return 1
  selected_candidate=$("$real_git" -C "$repository" rev-parse HEAD) || return 1
  refresh_full_history_authorization \
    "$case_root" "$base_commit" "$selected_candidate" || return 1
  printf '%s' "$case_root"
}

# Candidate-source substitution, privacy-safe malformed sensitive input, and
# false recovery/release/readiness claims: 9 expected-red cases.
for source_mutation in verifier-missing verifier-modified verifier-executable \
  verifier-symlink; do
  label="source-$source_mutation"
  case_root=$(prepare_source_or_claim_case "$label" "$source_mutation") \
    || fail fixture
  expect_red "$label" "$case_root" provenance
done

case_root=$(copy_case privacy-private-key-bytes-in-authorization full)
python3 - "$case_root/trust/authorization.txt" "$trust_root/private.pk8" <<'PY'
import sys
from pathlib import Path
authorization = Path(sys.argv[1])
authorization.write_bytes(authorization.read_bytes() + Path(sys.argv[2]).read_bytes())
PY
expect_red privacy-private-key-bytes-in-authorization "$case_root" \
  authorization-record

for claim_mutation in false-repair-claim false-release-publication-claim \
  false-readiness-audit-claim false-ga-claim; do
  label="claim-$claim_mutation"
  case_root=$(prepare_source_or_claim_case "$label" "$claim_mutation") \
    || fail fixture
  expect_red "$label" "$case_root" provenance
done

source_policy_accepts() {
  local source=$1
  local required
  for required in \
    'KeyFactory.getInstance("Ed25519")' \
    'Signature.getInstance("Ed25519")' \
    'MessageDigest.getInstance("SHA-256")' \
    'environment.clear()' \
    'GIT_NO_REPLACE_OBJECTS' \
    'GIT_CONFIG_GLOBAL' \
    'VerificationCategory.PROVENANCE' \
    'VerificationCategory.WORKSPACE'; do
    rg -F -q -- "$required" "$source" || return 1
  done
  local forbidden
  for forbidden in \
    'java.net.' \
    'HttpClient' \
    'PKCS12' \
    'passphrase' \
    'System.out' \
    'System.err' \
    'AlloysP/fixtureguard-release' \
    'https://api.github.com' \
    'Files.write('; do
    if rg -F -q -- "$forbidden" "$source"; then
      return 1
    fi
  done
}

if ! source_policy_accepts "$verifier_source"; then
  fail source-policy
fi
source_policy_mutations=(
  java.net. HttpClient PKCS12 passphrase System.out System.err
  AlloysP/fixtureguard-release https://api.github.com 'Files.write('
)
for index in "${!source_policy_mutations[@]}"; do
  mutated_source="$helper_root/source-policy-$index.java"
  cp -- "$verifier_source" "$mutated_source"
  printf '\n// %s\n' "${source_policy_mutations[$index]}" >>"$mutated_source"
  if source_policy_accepts "$mutated_source"; then
    fail source-policy
  fi
done

# D018 intentionally excludes exactly these three fully restored same-user
# writer event families. They are registered as residual risk, never executed
# nondeterministically and never counted as a protected or expected-red case.
residual_families=(
  fully-restored-terminal-regular-substitution
  fully-restored-terminal-nonregular-substitution
  fully-restored-same-object-in-place-mutation
)
declare -A residual_seen=()
for residual_family in "${residual_families[@]}"; do
  if [[ ! $residual_family =~ ^[a-z0-9]+(-[a-z0-9]+)*$ ||
        -n ${residual_seen["$residual_family"]+present} ]]; then
    fail coverage
  fi
  residual_seen["$residual_family"]=true
done
residual_family_count=${#residual_seen[@]}

if ((positives != expected_positive_count ||
     expected_red != expected_red_count ||
     harness_guards != expected_harness_guard_count ||
     residual_family_count != expected_residual_family_count ||
     wrong_greens != 0 ||
     ${#case_labels_seen[@]} != expected_positive_count + expected_red_count)); then
  fail coverage
fi

if find "$cases_root" -mindepth 1 -print -quit | read -r _ ||
   find "$test_root" -type f -name private.pk8 \
     ! -path "$trust_root/private.pk8" -print -quit | read -r _; then
  fail restoration
fi
if ! capture_source_state "$source_state_after" ||
   ! cmp -s -- "$source_state_before" "$source_state_after"; then
  fail restoration
fi
if ! source_incident_path_is_absent "$repository_root" >/dev/null ||
   [[ $("$real_git" -C "$repository_root" hash-object -- \
          "$workflow_source" 2>/dev/null) != "$workflow_blob" ]]; then
  fail restoration
fi

if ! safe_remove_test_root; then
  fail cleanup
fi
cleanup_complete=1
printf '%s\n' \
  'first-ga-recovery-authorization-tool-test: PASS positives=8 expected-red=173 harness-guards=15 residual-families=3 wrong-greens=0'
