#!/usr/bin/env bash
# The fast fix loop (specs/dev-loop.md): tests what changed, then builds the DEV build here and
# installs it on this Mac and on the phone and Google TV connected over adb. Nothing is pushed.
#
#   scripts/dev-loop.sh [mac] [phone] [tv]   those targets; none named: the ones the changes touch
#   --all-tests   every test, not only the affected ones
#   --plan        only say what would be tested and installed
#
# Changes are counted from origin/dev (KS_BASE picks another commit), committed or not.
# Android installs need the DEV signing key: KS_DEV_SIGNING, a properties file outside the
# repository (default ~/.ks/jaiplayer-dev-signing.properties). Its values are never printed.
set -euo pipefail
cd "$(dirname "$0")/.."

plan_only= all_tests= asked=""
for arg in "$@"; do
    case "$arg" in
        mac | phone | tv) asked="$asked $arg" ;;
        --all-tests) all_tests=1 ;;
        --plan) plan_only=1 ;;
        *) sed -n '2,12p' "$0" >&2; exit 2 ;;
    esac
done

# ---- What changed -------------------------------------------------------------------------------
base="${KS_BASE:-origin/dev}"
changed="$( { git diff --name-only "$base" --; git ls-files --others --exclude-standard; } | sort -u)"

shared_tests= playback_tests= mac= phone= tv= windows=
everything() { shared_tests=1 playback_tests=1 mac=1 phone=1 tv=1; }
while IFS= read -r file; do
    case "$file" in
        "" | *.md | specs/* | .github/* | .claude/* | scripts/*) ;;
        shared/playback/src/*Test/*) playback_tests=1 ;;
        shared/playback/src/desktopMain/* | shared/playback/native/*) playback_tests=1 shared_tests=1 mac=1 ;;
        shared/playback/src/androidMain/* | shared/ffmpeg/*) phone=1 tv=1 ;;
        shared/playback/*) everything ;;
        shared/src/*Test/*) shared_tests=1 ;;
        shared/src/desktopMain/*) shared_tests=1 mac=1 ;;
        shared/src/androidMain/* | shared/android*) shared_tests=1 phone=1 tv=1 ;;
        shared/src/*) shared_tests=1 mac=1 phone=1 tv=1 ;;
        mobile/android/*) phone=1 ;;
        tv/google-tv/*) tv=1 ;;
        desktop/mac/*) mac=1 ;;
        desktop/windows/*) windows=1 ;;
        *) everything ;; # Gradle files, the version catalog, ks-utility, anything unknown.
    esac
done <<< "$changed"
if [[ -n "$all_tests" ]]; then shared_tests=1 playback_tests=1; fi
if [[ -n "$asked" ]]; then
    mac= phone= tv=
    for target in $asked; do printf -v "$target" 1; done
fi

tests=()
[[ -z "$shared_tests" ]] || tests+=(":shared:desktopTest" ":shared:check")
[[ -z "$playback_tests" ]] || tests+=(":shared:playback:desktopTest")

# ---- Where to install ---------------------------------------------------------------------------
ADB="$(command -v adb || echo "${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb")"
phone_serial= tv_serial=
if [[ -n "$phone$tv" && -x "$ADB" ]]; then
    # Real devices before emulators.
    for serial in $("$ADB" devices | awk 'NR > 1 && $2 == "device" { print $1 }' | awk '/^emulator-/ { e = e $0 "\n"; next } { print } END { printf "%s", e }'); do
        if "$ADB" -s "$serial" shell pm list features < /dev/null | grep -q 'android.software.leanback'; then
            tv_serial="${tv_serial:-$serial}"
        else
            phone_serial="${phone_serial:-$serial}"
        fi
    done
fi
skipped=()
if [[ -n "$phone" && -z "$phone_serial" ]]; then phone=; skipped+=("phone: none connected"); fi
if [[ -n "$tv" && -z "$tv_serial" ]]; then tv=; skipped+=("Google TV: none connected"); fi

signing="${KS_DEV_SIGNING:-$HOME/.ks/jaiplayer-dev-signing.properties}"
if [[ -n "$phone$tv" && ! -f "$signing" ]]; then
    phone= tv=
    skipped+=("Android: no DEV signing file at $signing (specs/dev-loop.md)")
fi
[[ -z "$windows" ]] || skipped+=("Windows: built and checked only by CI")

echo "Tests:   ${tests[*]:-none affected}"
echo "Install: $([[ -z "$mac" ]] || printf 'mac ')$([[ -z "$phone" ]] || printf 'phone(%s) ' "$phone_serial")$([[ -z "$tv" ]] || printf 'tv(%s)' "$tv_serial")"
for reason in ${skipped[@]+"${skipped[@]}"}; do echo "Skipped: $reason"; done
[[ -z "$plan_only" ]] || exit 0

# ---- Test, build, install -----------------------------------------------------------------------
start=$SECONDS
phase() { echo "== $1 ($((SECONDS - start))s so far)"; }

# A failed test stops here: nothing is built or installed.
if ((${#tests[@]})); then
    phase "Tests"
    ./gradlew -q "${tests[@]}"
fi

tag="$(git describe --tags --abbrev=0 --match 'v[0-9]*')"
version="${tag#v}"
IFS=. read -r major minor patch <<< "$version"
# The release workflow's version code (major, minor, patch), raised to what a device already has:
# a CI DEV build of a later version must not make this one a downgrade, which Android refuses.
code=$((major * 10000 + minor * 100 + patch))
for serial in ${phone:+"$phone_serial"} ${tv:+"$tv_serial"}; do
    installed_code="$("$ADB" -s "$serial" shell dumpsys package com.ks.jaiplayer.dev < /dev/null |
        sed -n 's/.*versionCode=\([0-9]*\).*/\1/p' | head -n 1)"
    installed_code=$((${installed_code:-0} % 1000000000)) # the TV app's code is offset by this
    ((installed_code <= code)) || code=$installed_code
done
version="$((code / 10000)).$((code / 100 % 100)).$((code % 100))"
dev_version="$version-dev+$(git rev-parse --short=7 HEAD)"
[[ -z "$(git status --porcelain)" ]] || dev_version="${dev_version}local"
props=("-PksVariant=dev" "-PksDevVersion=$dev_version" "-PversionName=$version" "-PversionCode=$code")

builds=()
[[ -z "$mac" ]] || builds+=(":desktop:mac:vlcPluginCache") # the app image, without ProGuard or a dmg
[[ -z "$phone" ]] || builds+=(":mobile:android:assembleRelease")
[[ -z "$tv" ]] || builds+=(":tv:google-tv:assembleRelease")
if ((${#builds[@]} == 0)); then phase "Nothing to install"; exit 0; fi

if [[ -n "$phone$tv" ]]; then
    value() { sed -n "s/^$1=//p" "$signing" | head -n 1; }
    SIGNING_STORE_FILE="$(value storeFile)"
    SIGNING_STORE_PASSWORD="$(value storePassword)"
    SIGNING_KEY_ALIAS="$(value keyAlias)"
    SIGNING_KEY_PASSWORD="$(value keyPassword)"
    # All four, or Gradle would take a missing one from keystore.properties: the production key.
    for name in SIGNING_STORE_FILE SIGNING_STORE_PASSWORD SIGNING_KEY_ALIAS SIGNING_KEY_PASSWORD; do
        [[ -n "${!name}" ]] || { echo "The DEV signing file is missing a value for $name." >&2; exit 1; }
        export "${name?}"
    done
    [[ -f "$SIGNING_STORE_FILE" ]] || { echo "The DEV signing file names a keystore that does not exist." >&2; exit 1; }
fi

phase "Build $dev_version"
./gradlew -q "${builds[@]}" "${props[@]}"

install_apk() { # <serial> <module folder>
    local apk
    apk="$(find "$2/build/outputs/apk/release" -name '*.apk' | head -n 1)"
    # -r keeps the app's data. A signature mismatch fails here; nothing is ever uninstalled.
    "$ADB" -s "$1" install -r "$apk"
}
if [[ -n "$phone" ]]; then phase "Install on the phone"; install_apk "$phone_serial" mobile/android; fi
if [[ -n "$tv" ]]; then phase "Install on the TV"; install_apk "$tv_serial" tv/google-tv; fi
if [[ -n "$mac" ]]; then
    phase "Install on the Mac"
    app="desktop/mac/build/compose/binaries/main/app/KS JaiPlayer DEV.app"
    installed="/Applications/KS JaiPlayer DEV.app"
    running="$installed/Contents/MacOS/"
    if pgrep -f "$running" > /dev/null; then
        osascript -e 'tell application id "com.ks.jaiplayer.dev" to quit' || true
        for _ in 1 2 3 4 5 6 7 8 9 10; do pgrep -f "$running" > /dev/null || break; sleep 0.5; done
        ! pgrep -f "$running" > /dev/null || { echo "KS JaiPlayer DEV is still running: quit it and run again." >&2; exit 1; }
    fi
    # The app replaced is kept until the next run.
    previous="build/dev-loop/previous"
    rm -rf "$previous"
    mkdir -p "$previous"
    [[ ! -d "$installed" ]] || mv "$installed" "$previous/"
    ditto "$app" "$installed"
fi
phase "Done"
