#!/usr/bin/env bash

set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
README_PATH="$ROOT_DIR/README.md"
ENGINE_README_PATH="$ROOT_DIR/game-engine-service/README.md"
SESSION_README_PATH="$ROOT_DIR/game-session-service/README.md"

RUN_TESTS=1
UPDATE_READMES=1

usage() {
  cat <<'USAGE'
Usage:
  ./scripts/update-coverage.sh [--no-tests] [--no-readmes]

Options:
  --no-tests    Do not run Maven tests; use existing jacoco.xml reports.
  --no-readmes  Skip README updates.
USAGE
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --no-tests)
      RUN_TESTS=0
      shift
      ;;
    --no-readmes)
      UPDATE_READMES=0
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "Unknown option: $1"
      usage
      exit 1
      ;;
  esac
done

if [[ "$RUN_TESTS" == "1" ]]; then
  echo "Running backend tests to refresh jacoco reports ..."
  (cd "$ROOT_DIR" && mvn -pl game-engine-service,game-session-service -DskipITs test)
fi

extract_line_coverage() {
  local module_dir=$1
  local report_file="$ROOT_DIR/${module_dir}/target/site/jacoco/jacoco.xml"

  if [[ ! -f "$report_file" ]]; then
    echo "Missing jacoco report at: $report_file" >&2
    return 1
  fi

  local stats
  stats="$(grep -o 'type=\"LINE\"[^>]*missed=\"[0-9]*\"[^>]*covered=\"[0-9]*\"' "$report_file" | tail -n 1)"

  if [[ -z "$stats" ]]; then
    echo "Could not parse LINE counter from: $report_file" >&2
    return 1
  fi

  local missed covered
  missed="$(printf '%s' "$stats" | sed -E 's/.*missed=\"([0-9]+)\".*/\1/')"
  covered="$(printf '%s' "$stats" | sed -E 's/.*covered=\"([0-9]+)\".*/\1/')"

  awk -v missed="$missed" -v covered="$covered" 'BEGIN {
    if ((missed + covered) == 0) {
      printf "0.00"
    } else {
      printf "%.2f", (covered * 100.0) / (missed + covered)
    }
  }'
}

GAME_ENGINE_COVERAGE="$(extract_line_coverage game-engine-service)"
GAME_SESSION_COVERAGE="$(extract_line_coverage game-session-service)"

echo "Game Engine Service line coverage: ${GAME_ENGINE_COVERAGE}%"
echo "Game Session Service line coverage: ${GAME_SESSION_COVERAGE}%"

if [[ "$UPDATE_READMES" == "0" ]]; then
  echo "Skipping README updates by request."
  exit 0
fi

tmp="$(mktemp)"
awk -v engine="$GAME_ENGINE_COVERAGE" -v session="$GAME_SESSION_COVERAGE" '
{
  sub(/\* \*\*Game Engine Service:\*\* `[^`]+%/, "* **Game Engine Service:** `" engine "%");
  sub(/\* \*\*Game Session Service:\*\* `[^`]+%/, "* **Game Session Service:** `" session "%");
  print;
}' "$README_PATH" > "$tmp" && mv "$tmp" "$README_PATH"

tmp="$(mktemp)"
awk -v engine="$GAME_ENGINE_COVERAGE" '
{
  sub(/currently achieving \*\*[^*]+%\*\* line coverage/, "currently achieving **" engine "%** line coverage");
  print;
}' "$ENGINE_README_PATH" > "$tmp" && mv "$tmp" "$ENGINE_README_PATH"

tmp="$(mktemp)"
awk -v session="$GAME_SESSION_COVERAGE" '
{
  sub(/currently achieving \*\*[^*]+%\*\* line coverage/, "currently achieving **" session "%** line coverage");
  print;
}' "$SESSION_README_PATH" > "$tmp" && mv "$tmp" "$SESSION_README_PATH"

echo "Updated test coverage values in README files."
echo "Done."
