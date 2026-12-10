#!/usr/bin/env bash

set -euo pipefail

export LC_ALL=C
umask 077

script_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" 2>/dev/null && pwd) || {
  printf '%s\n' 'privacy-check: script directory unavailable' >&2
  exit 1
}
repo_root=$(git -C "$script_dir" rev-parse --show-toplevel 2>/dev/null) || {
  printf '%s\n' 'privacy-check: repository root unavailable' >&2
  exit 1
}
cd "$repo_root" 2>/dev/null || {
  printf '%s\n' 'privacy-check: repository root unreadable' >&2
  exit 1
}

file_list=$(mktemp "${TMPDIR:-/tmp}/fixtureguard-privacy-files.XXXXXX" 2>/dev/null) || {
  printf '%s\n' 'privacy-check: temporary file unavailable' >&2
  exit 1
}
trap 'rm -f -- "$file_list" 2>/dev/null || :' EXIT

if ! git ls-files -z --cached -- >"$file_list" 2>/dev/null; then
  printf '%s\n' 'privacy-check: tracked-file enumeration failed' >&2
  exit 1
fi

failures=0
tracked=0
scanned=0

safe_path() {
  printf '%s' "$1" | tr -c 'A-Za-z0-9._/-' '?' 2>/dev/null
}

lower_text() {
  printf '%s' "$1" | tr '[:upper:]' '[:lower:]' 2>/dev/null
}

fail_at() {
  local category=$1
  local path=$2
  local line=$3
  local display_path
  display_path=$(safe_path "$path")
  printf 'privacy-check: %s at %s:%s\n' "$category" "$display_path" "$line" >&2
  failures=$((failures + 1))
}

has_placeholder_segment() {
  local name=$1
  local normalized
  normalized=${name//[._]/-}
  case "-$normalized-" in
    *-example-*|*-sample-*|*-template-*|*-placeholder-*|*-sanitized-*)
      return 0
      ;;
    *)
      return 1
      ;;
  esac
}

check_filename() {
  local path=$1
  local base=${path##*/}
  local lower_base
  lower_base=$(lower_text "$base")

  case "$lower_base" in
    .env.example|.env.sample|.env.template|.env.placeholder|.env.sanitized)
      ;;
    .env|.env.*)
      fail_at 'private environment filename' "$path" 0
      return 1
      ;;
  esac

  case "$lower_base" in
    id_rsa.pub|id_dsa.pub|id_ecdsa.pub|id_ed25519.pub)
      ;;
    id_rsa|id_rsa.*|id_dsa|id_dsa.*|id_ecdsa|id_ecdsa.*|id_ed25519|id_ed25519.*|*.pem|*.pem.*|*.key|*.key.*|*.p12|*.p12.*|*.pfx|*.pfx.*|*.jks|*.jks.*|*.keystore|*.keystore.*)
      if ! has_placeholder_segment "$lower_base"; then
        fail_at 'private key or certificate filename' "$path" 0
        return 1
      fi
      ;;
  esac

  return 0
}

# These structural checks are repository hygiene only. They intentionally do
# not recognize email, phone, payment-card, IBAN, or IP-address values.
private_home_re='(/(ho''me|us''ers)/[a-z0-9._-]+|/ro''ot)(/|$)'
windows_home_re='[a-z]:/us''ers/[a-z0-9._-]+(/|$)'
private_key_re='-----be''gin ([a-z0-9]+[[:space:]]+)*pri''vate key( block)?-----'
credential_re='(ak''ia|as''ia)[0-9a-z]{16}|gh''[pousr]_[0-9a-z]{20,}|github_pa''t_[0-9a-z_]{20,}|glpa''t-[0-9a-z_-]{20,}|xox''[baprs]-[0-9a-z-]{10,}|(sk|rk)_li''ve_[0-9a-z]{16,}|ai''za[0-9a-z_-]{30,}'
credential_assignment_re="(pass(word|wd)?|api[_-]?key|access[_-]?token|client[_-]?secret)[[:space:]]*[:=][[:space:]]*[\"']?[0-9a-z+/_.:-]{16,}"
placeholder_suffix_re='^((example|placeholder|redacted|dummy|sample|synthetic|changeme|fake|test)[-_]?)+(0|x)*$|^(x+|0+)$'
aws_example='ak''iaiosfodnn7example'
unsafe_field_re="((raw|normalized|matched)[_-]?(val""ue|text)|match[_-]?text|snip""pet)[[:space:]\"']*[:=]"
unsafe_fingerprint_re='(hash|digest|fingerprint)[a-z0-9_. -]*[(][[:space:]]*(raw|normalized|matched)[_-]?(val''ue|text)'

scan_file() {
  local path=$1
  local findings
  local category
  local line

  if ! findings=$(awk \
    -v private_home_re="$private_home_re" \
    -v windows_home_re="$windows_home_re" \
    -v private_key_re="$private_key_re" \
    -v credential_re="$credential_re" \
    -v credential_assignment_re="$credential_assignment_re" \
    -v placeholder_suffix_re="$placeholder_suffix_re" \
    -v aws_example="$aws_example" \
    -v unsafe_field_re="$unsafe_field_re" \
    -v unsafe_fingerprint_re="$unsafe_fingerprint_re" '
      function token_is_placeholder(token, suffix) {
        if (token == aws_example) {
          return 1
        }
        suffix = token
        if (suffix ~ /^(akia|asia)/) {
          suffix = substr(suffix, 5)
        } else if (suffix ~ /^github_pat_/) {
          sub(/^github_pat_/, "", suffix)
        } else if (suffix ~ /^gh[pousr]_/) {
          sub(/^gh[pousr]_/, "", suffix)
        } else if (suffix ~ /^glpat-/) {
          sub(/^glpat-/, "", suffix)
        } else if (suffix ~ /^xox[baprs]-/) {
          sub(/^xox[baprs]-/, "", suffix)
        } else if (suffix ~ /^(sk|rk)_live_/) {
          sub(/^(sk|rk)_live_/, "", suffix)
        } else if (suffix ~ /^aiza/) {
          suffix = substr(suffix, 5)
        }
        return suffix ~ placeholder_suffix_re
      }

      function assignment_is_placeholder(candidate, value) {
        value = candidate
        sub(/^[^:=]*[:=][[:space:]]*["\047]?/, "", value)
        sub(/["\047][[:space:]]*$/, "", value)
        return value ~ placeholder_suffix_re
      }

      {
        text = tolower($0)
        slash = text
        gsub(/\\/, "/", slash)

        if (text ~ private_home_re || slash ~ windows_home_re) {
          print "private absolute path\t" FNR
        }
        if (text ~ private_key_re) {
          print "private key marker\t" FNR
        }
        if (text ~ unsafe_field_re) {
          print "unsafe value-bearing field\t" FNR
        }
        if (text ~ unsafe_fingerprint_re) {
          print "value-derived fingerprint expression\t" FNR
        }

        remaining = text
        credential_found = 0
        while (match(remaining, credential_re)) {
          candidate = substr(remaining, RSTART, RLENGTH)
          if (!token_is_placeholder(candidate)) {
            credential_found = 1
          }
          remaining = substr(remaining, RSTART + RLENGTH)
        }

        remaining = text
        while (match(remaining, credential_assignment_re)) {
          candidate = substr(remaining, RSTART, RLENGTH)
          if (!assignment_is_placeholder(candidate)) {
            credential_found = 1
          }
          remaining = substr(remaining, RSTART + RLENGTH)
        }

        if (credential_found) {
          print "credential or token marker\t" FNR
        }
      }
    ' "./$path" 2>/dev/null); then
    fail_at 'tracked file scan failed' "$path" 0
    return
  fi

  while IFS=$'\t' read -r category line; do
    [[ -n "$category" ]] || continue
    case "$category" in
      'private absolute path'|'private key marker'|'unsafe value-bearing field'|'value-derived fingerprint expression'|'credential or token marker')
        ;;
      *)
        fail_at 'tracked file scan failed' "$path" 0
        return
        ;;
    esac
    case "$line" in
      ''|*[!0-9]*)
        fail_at 'tracked file scan failed' "$path" 0
        return
        ;;
    esac
    fail_at "$category" "$path" "$line"
  done <<<"$findings"
}

while IFS= read -r -d '' path; do
  tracked=$((tracked + 1))

  if [[ -L "$path" ]]; then
    fail_at 'tracked symlink unsupported' "$path" 0
    continue
  fi
  if [[ ! -f "$path" || ! -r "$path" ]]; then
    fail_at 'tracked file unreadable' "$path" 0
    continue
  fi
  if ! check_filename "$path"; then
    continue
  fi

  scanned=$((scanned + 1))
  scan_file "$path"
done <"$file_list"

if ((tracked == 0)); then
  fail_at 'empty tracked-file scan' . 0
fi

if ((failures > 0)); then
  printf 'privacy-check: FAIL (%d structural issue(s))\n' "$failures" >&2
  exit 1
fi

printf 'privacy-check: PASS (%d tracked regular file(s) checked)\n' "$scanned"
