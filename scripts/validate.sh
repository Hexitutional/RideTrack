#!/usr/bin/env bash
# RideTrack validation loop.
# Usage: scripts/validate.sh [quick|full|device|reset]
#   quick  - static checks + assembleDebug            (run after every change)
#   full   - quick + lint + unit tests                (run before finishing a milestone)
#   device - full + instrumented tests on a phone     (only when a device/emulator is connected)
#   reset  - clear the failure-attempt counter        (use after you intervene manually)
# Exit code: 0 = pass, 1 = fail, 2 = script/setup problem.

set -u
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2

MODE="${1:-quick}"
OUT="build/validation"
MAX_ATTEMPTS=5
MANIFEST="app/src/main/AndroidManifest.xml"
SRC="app/src/main"
ATT_FILE="$OUT/attempts"
SIG_FILE="$OUT/last_signature"

mkdir -p "$OUT"

if [ "$MODE" = "reset" ]; then
  rm -f "$ATT_FILE" "$SIG_FILE"
  echo "Attempt counter reset."
  exit 0
fi
case "$MODE" in quick|full|device) ;; *) echo "Unknown mode: $MODE (use quick|full|device|reset)"; exit 2 ;; esac
[ -f ./gradlew ] || { echo "gradlew not found in $ROOT. Run this from the project root."; exit 2; }

: > "$OUT/failures.txt"
FAILS=0
WARNS=0

pass() { echo "[PASS] $1"; }
warn() { WARNS=$((WARNS+1)); echo "[WARN] $1"; [ -n "${2:-}" ] && printf '%s\n' "$2" | head -n 10; }
fail() {
  FAILS=$((FAILS+1))
  { echo "[FAIL] $1"; [ -n "${2:-}" ] && printf '%s\n' "$2"; echo; } | tee -a "$OUT/failures.txt"
}

# ---------- Gradle steps ----------
gradle_step() { # label, gradle args...
  local label="$1"; shift
  local log="$OUT/${label}.log"
  if sh ./gradlew "$@" --console=plain >"$log" 2>&1; then
    pass "$label"
    return
  fi
  local detail
  detail="$(grep -E '^e: |FAILED|Unresolved reference|Could not resolve|Lint found' "$log" | head -n 25)"
  local why
  why="$(sed -n '/What went wrong/,/\* Try/p' "$log" | head -n 8)"
  [ -z "$detail$why" ] && detail="$(tail -n 25 "$log")"
  fail "$label (full log: $ROOT/$log)" "$detail
$why"
}

# ---------- Static checks (fast, no Gradle) ----------
check_manifest() {
  if [ ! -f "$MANIFEST" ]; then fail "manifest" "$MANIFEST not found"; return; fi
  local problems=""
  if grep -q 'FOREGROUND_SERVICE' "$MANIFEST" && ! grep -q 'foregroundServiceType' "$MANIFEST"; then
    problems="FOREGROUND_SERVICE permission present but no service declares android:foregroundServiceType (required on Android 14+)."
  fi
  if grep -q 'foregroundServiceType="[^"]*location' "$MANIFEST" && ! grep -q 'FOREGROUND_SERVICE_LOCATION' "$MANIFEST"; then
    problems="$problems
foregroundServiceType=location is set but the FOREGROUND_SERVICE_LOCATION permission is missing."
  fi
  if grep -q 'ACCESS_BACKGROUND_LOCATION' "$MANIFEST" && ! grep -q 'ACCESS_FINE_LOCATION' "$MANIFEST"; then
    problems="$problems
ACCESS_BACKGROUND_LOCATION declared without ACCESS_FINE_LOCATION."
  fi
  if [ -n "$problems" ]; then fail "manifest checks" "$problems"; else pass "manifest checks"; fi
  if grep -q 'ACCESS_BACKGROUND_LOCATION' "$MANIFEST"; then
    warn "ACCESS_BACKGROUND_LOCATION is declared. Confirm it is truly needed; Play requires a justification video."
  fi
}

# grep helper: prints file:line:text for matches, skipping lines tagged "validate:ignore"
scan() { # extended-regex, extra grep flags...
  local pat="$1"; shift
  [ -d "$SRC" ] || return 0
  grep -rEn "$@" --include='*.kt' --include='*.xml' --include='*.kts' -e "$pat" "$SRC" 2>/dev/null \
    | grep -v 'validate:ignore' | head -n 10
}

check_secrets() {
  local hits
  hits="$(scan '(api[_-]?key|secret|token|password)[[:space:]]*=[[:space:]]*"[A-Za-z0-9_-]{16,}"' -i)"
  if [ -n "$hits" ]; then fail "hardcoded secrets (use local.properties / BuildConfig)" "$hits"; else pass "no hardcoded secrets"; fi
}

check_coordinate_logging() {
  local hits
  hits="$(scan 'Log\.[divwe]\(.*(latitude|longitude|location\.|lastLocation)')"
  if [ -n "$hits" ]; then fail "coordinates written to Logcat (privacy rule). Remove, or tag the line with // validate:ignore if debug-only and guarded" "$hits"; else pass "no coordinate logging"; fi
}

check_todo_crash() {
  local hits
  hits="$(scan '(^|[^A-Za-z_])TODO\(')"
  if [ -n "$hits" ]; then fail "Kotlin TODO() calls will crash at runtime" "$hits"; else pass "no TODO() stubs"; fi
}

check_listener_cleanup() {
  [ -d "$SRC" ] || return 0
  local problems=""
  if grep -rq 'registerListener' "$SRC" --include='*.kt' && ! grep -rq 'unregisterListener' "$SRC" --include='*.kt'; then
    problems="SensorManager.registerListener used but unregisterListener never called."
  fi
  if grep -rq 'requestLocationUpdates' "$SRC" --include='*.kt' && ! grep -rq 'removeLocationUpdates' "$SRC" --include='*.kt'; then
    problems="$problems
requestLocationUpdates used but removeLocationUpdates never called."
  fi
  if [ -n "$problems" ]; then fail "listener cleanup (battery drain)" "$problems"; else pass "listener cleanup"; fi
}

check_hardcoded_ui_strings() {
  local hits
  hits="$(scan 'Text\([[:space:]]*"[^"$]+"')"
  [ -n "$hits" ] && warn "hardcoded UI strings (move to strings.xml)" "$hits"
  return 0
}

echo "== Validation ($MODE) =="
check_manifest
check_secrets
check_coordinate_logging
check_todo_crash
check_listener_cleanup
check_hardcoded_ui_strings

gradle_step "compile" assembleDebug
if [ "$MODE" = "full" ] || [ "$MODE" = "device" ]; then
  gradle_step "lint" lintDebug
  gradle_step "unit-tests" testDebugUnitTest
fi
if [ "$MODE" = "device" ]; then
  if command -v adb >/dev/null 2>&1 && adb devices | awk 'NR>1 && $2=="device"' | grep -q .; then
    gradle_step "device-tests" connectedDebugAndroidTest
  else
    fail "device-tests" "No connected device or running emulator found (adb devices is empty)."
  fi
fi

# ---------- Result and loop guard ----------
if [ "$FAILS" -eq 0 ]; then
  echo "VALIDATION: PASS ($MODE, $WARNS warning(s))"
  rm -f "$ATT_FILE" "$SIG_FILE"
  exit 0
fi

attempts=$(( $(cat "$ATT_FILE" 2>/dev/null || echo 0) + 1 ))
echo "$attempts" > "$ATT_FILE"
sig="$(cksum "$OUT/failures.txt" | cut -d' ' -f1)"

echo "VALIDATION: FAIL ($FAILS issue(s), attempt $attempts of $MAX_ATTEMPTS)"
if [ "$sig" = "$(cat "$SIG_FILE" 2>/dev/null || true)" ]; then
  echo "NOTE: identical failure to the previous run. Your last change did not fix it. Try a different approach instead of repeating it."
fi
echo "$sig" > "$SIG_FILE"
if [ "$attempts" -ge "$MAX_ATTEMPTS" ]; then
  echo "STOP: $MAX_ATTEMPTS failed attempts in a row. Make no further edits. Summarize what you tried and what the errors say, then ask the user how to proceed."
fi
exit 1
