#!/usr/bin/env bash
# This runs only on the maintainer's own computer. Never pass passwords to it.
set -euo pipefail

usage() {
    printf '%s\n' 'Usage: sign-release.sh UNSIGNED.apk SIGNED.apk KEYSTORE KEY_ALIAS [PREVIOUS.apk]' \
        'Set ANDROID_BUILD_TOOLS to the Android SDK Build Tools 35+ directory, or put its tools in PATH.'
}
die() { printf 'Error: %s\n' "$*" >&2; exit 1; }

if [[ $# -eq 1 && ( $1 == --help || $1 == -h ) ]]; then usage; exit 0; fi
[[ $# -eq 4 || $# -eq 5 ]] || { usage >&2; exit 2; }
input=$1
output=$2
keystore=$3
alias=$4
previous=${5:-}
for path_var in input output keystore previous; do
    path=${!path_var}
    if [[ -n $path && $path != /* ]]; then printf -v "$path_var" '%s/%s' "$PWD" "$path"; fi
done
[[ -f $input && -r $input ]] || die 'Unsigned APK is missing or unreadable.'
[[ -f $keystore && -r $keystore ]] || die 'Keystore is missing or unreadable.'
[[ -n $alias ]] || die 'Key alias is required.'
[[ ! -e $output && ! -L $output ]] || die 'Output already exists; choose a different output name.'
[[ -z $previous || ( -f $previous && -r $previous ) ]] || die 'Previous APK is missing or unreadable.'
[[ -t 0 ]] || die 'Run in an interactive local terminal so apksigner can prompt for passwords.'

if [[ -n ${ANDROID_BUILD_TOOLS:-} ]]; then
    apksigner="$ANDROID_BUILD_TOOLS/apksigner"
    zipalign="$ANDROID_BUILD_TOOLS/zipalign"
else
    apksigner=$(command -v apksigner) || die 'apksigner not found; set ANDROID_BUILD_TOOLS.'
    zipalign=$(command -v zipalign) || die 'zipalign not found; set ANDROID_BUILD_TOOLS.'
fi
[[ -x $apksigner && -x $zipalign ]] || die 'Build Tools executables not found.'

if "$apksigner" verify "$input" >/dev/null 2>&1; then
    die 'Input is already signed. Use the unsigned Gradle release APK.'
fi

umask 077
directory=$(dirname "$output")
[[ -d $directory ]] || die 'Create the output directory first.'
temporary=$(mktemp -d "$directory/.apk-release.XXXXXXXX")
trap 'rm -rf -- "$temporary"' EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

"$zipalign" -P 16 4 "$input" "$temporary/aligned.apk"
"$apksigner" sign --ks "$keystore" --ks-key-alias "$alias" \
    --v4-signing-enabled false --out "$temporary/signed.apk" "$temporary/aligned.apk"
"$zipalign" -c -P 16 4 "$temporary/signed.apk"
"$apksigner" verify --verbose --print-certs "$temporary/signed.apk" >"$temporary/new-certificate.txt"
cat "$temporary/new-certificate.txt"

certificate_hashes() {
    sed -n 's/^Signer #[0-9][0-9]* certificate SHA-256 digest: //p' "$1" | LC_ALL=C sort
}
new_hashes=$(certificate_hashes "$temporary/new-certificate.txt")
[[ -n $new_hashes ]] || die 'Could not identify the new signing certificate.'
if [[ -n $previous ]]; then
    "$apksigner" verify --print-certs "$previous" >"$temporary/previous-certificate.txt"
    previous_hashes=$(certificate_hashes "$temporary/previous-certificate.txt")
    [[ -n $previous_hashes && $new_hashes == "$previous_hashes" ]] ||
        die 'Signing certificate does not match the previous APK; no output was published.'
fi

# Atomic creation without overwriting an existing file, even if it appeared
# during signing. Temporary files are on the same filesystem as the output.
ln -- "$temporary/signed.apk" "$output" || die 'Could not create the output APK.'
printf 'Verified release APK: %s\n' "$output"
