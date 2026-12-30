#!/usr/bin/env bash
# Publish the ALGER dashboard site onto the `dashboard` branch (GitHub Pages).
# Automated by .github/workflows/publish-pages.yml (path-filtered push + manual dispatch).
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

branch="${PAGES_BRANCH:-dashboard}"
repo_url="${PAGES_REPO_URL:-$(git remote get-url origin)}"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

# 1. Resolve the pre-crawled pivot: explicit override, else previous published branch.
data_file="${DASHBOARD_DATA_FILE:-}"
if [ -z "$data_file" ]; then
  git fetch --quiet --depth 1 origin "$branch"
  git show "FETCH_HEAD:dashboard-data.json" > "$work/dashboard-data.json"
  data_file="$work/dashboard-data.json"
fi
test -s "$data_file" || { printf 'missing dashboard-data.json\n' >&2; exit 1; }

# 2. Publish plugin HEAD locally and render from the pivot (no workspace crawl in CI).
(cd dashboard-plugin && ./gradlew publishToMavenLocal --no-daemon --console=plain)
./gradlew renderDashboard -Pdashboard.dataFile="$data_file" --no-daemon --console=plain

site="build/dashboard"
test -f "$site/index.html" || { printf 'missing generated index.html\n' >&2; exit 1; }

# 3. Snapshot site-only orphan branch (force push = deployment snapshot).
snapshot="$work/snapshot"
mkdir -p "$snapshot"
cp "$site/index.html" "$snapshot/index.html"
cp "$site/styles.css" "$snapshot/styles.css"
cp "$site/dashboard.js" "$snapshot/dashboard.js"
cp -R "$site/vendor" "$snapshot/vendor"
for page in "$site"/borough-*.html; do
  [ -f "$page" ] && cp "$page" "$snapshot/"
done
cp "$data_file" "$snapshot/dashboard-data.json"
if [ -f "$site/release-integrity.json" ]; then
  cp "$site/release-integrity.json" "$snapshot/release-integrity.json"
fi
touch "$snapshot/.nojekyll"

cd "$snapshot"
git init --quiet -b "$branch"
git config user.name "cccp-education-bot"
git config user.email "cccp-education@users.noreply.github.com"
git add .
git commit --quiet -m "chore(pages): publish ALGER dashboard ${GITHUB_SHA:-local}"
if [ "${PAGES_PUSH:-1}" = "1" ]; then
  git push --force "$repo_url" "$branch"
fi
printf 'PUBLISHED %s branch: %s files\n' "$branch" "$(find . -type f -not -path './.git/*' | wc -l)"
