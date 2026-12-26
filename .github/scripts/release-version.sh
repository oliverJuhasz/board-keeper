#!/usr/bin/env bash
# Prints the version to release, such as 1.2.3: the newest one CHANGELOG.md has a section for.
# Fails when that section is empty, or when there are lines under Unreleased, because those changes
# would be released without the release saying so.
#
#   .github/scripts/release-version.sh
set -euo pipefail

scripts="$(dirname "$0")"

if "$scripts/release-notes.sh" Unreleased > /dev/null 2>&1; then
  echo "CHANGELOG.md still has lines under Unreleased. Give them a version first." >&2
  exit 1
fi

version="$(sed -nE 's/^## \[([0-9]+\.[0-9]+\.[0-9]+)\].*/\1/p' "$scripts/../../CHANGELOG.md" | sed -n 1p)"
if [[ -z "$version" ]]; then
  echo "CHANGELOG.md has no section for a version." >&2
  exit 1
fi

"$scripts/release-notes.sh" "$version" > /dev/null
echo "$version"
