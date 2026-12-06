#!/usr/bin/env bash
# The AGPL license text must never change. This guard is intentionally simple so it can run in
# CI or locally before committing.
set -euo pipefail

cd "$(dirname "$0")/.."

expected="8486a10c4393cee1c25392769ddd3b2d6c242d6ec7928e1414efff7dfb2f07ef"
actual="$(sha256sum LICENSE | awk '{print $1}')"

if [[ "$actual" != "$expected" ]]; then
    echo "ERROR: LICENSE has been modified." >&2
    echo "Expected: $expected" >&2
    echo "Actual:   $actual" >&2
    exit 1
fi

echo "LICENSE is unchanged (AGPL-3.0)."
