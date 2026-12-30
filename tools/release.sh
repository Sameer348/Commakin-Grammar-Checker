#!/bin/bash
# Signs the newest successful cloud build with the upload key on this Mac. Output goes to release/.
set -euo pipefail
cd "$(dirname "$0")/.."
get() { sed -n "s/^$1=//p" key.properties; }
v=$(sed -n 's/.*versionName = "\(.*\)"/\1/p' app/build.gradle.kts)
run=$(gh run list -w apk.yml -b main -s success -L1 --json databaseId,headSha -q '.[0]|"\(.databaseId) \(.headSha)"')
[ "${run#* }" = "$(git rev-parse HEAD)" ] || echo "Note: this build is from ${run#* }, not the current commit."
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
bt=$(ls -d "$HOME"/Library/Android/sdk/build-tools/*/ | tail -1); t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
gh run download "${run% *}" -n apk -D "$t"; gh run download "${run% *}" -n aab -D "$t"
(umask 077; printf %s "$(get storePassword)" > "$t/p")
"$bt/aapt2" dump badging "$t/app-release.apk" | grep native-code
zip -qd "$t/app-release.aab" 'META-INF/*.SF' 'META-INF/*.RSA' 'META-INF/MANIFEST.MF' >/dev/null || [ $? -eq 12 ]
"$JAVA_HOME/bin/jarsigner" -keystore "$(get storeFile)" -storepass:file "$t/p" -sigalg SHA256withRSA -digestalg SHA-256 -signedjar "release/commakin-$v.aab" "$t/app-release.aab" upload >/dev/null
"$bt/apksigner" sign --ks "$(get storeFile)" --ks-pass "file:$t/p" --ks-key-alias upload --v4-signing-enabled false --out "release/commakin-$v.apk" "$t/app-release.apk" 2>/dev/null
"$JAVA_HOME/bin/jarsigner" -verify "release/commakin-$v.aab" | grep "jar verified"; "$bt/apksigner" verify "release/commakin-$v.apk" 2>/dev/null && echo "apk verified"
