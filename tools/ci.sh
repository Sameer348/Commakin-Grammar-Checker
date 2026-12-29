#!/bin/bash
# Waits for the newest cloud run, prints what failed, and fetches the screenshots. Usage: tools/ci.sh [folder]
cd "$(dirname "$0")/.."
run=$(gh run list -w apk.yml -L1 --json databaseId -q '.[0].databaseId')
while [ "$(gh run view "$run" --json status -q .status)" != completed ]; do sleep 20; done
gh run view "$run" --json jobs -q '.jobs[]|"\(.name): \(.conclusion)"'
gh run view "$run" --log 2>/dev/null | cut -f1,3- | sed -E 's/\t[0-9TZ:.-]+ /\t/' | grep -E "^.*\t(e: |error|FAILURE|\* What went|test .*(FAILED|panicked)|.*FAILED|.*AssertionError|.*Not on screen|OK \(|Tests run|Release build|RELEASE|There w|[0-9]+\) |.*libcommakin.so|.*Lint found|.*errors, )" | head -60
[ -n "${1:-}" ] && mkdir -p "$1" && gh run download "$run" -p "shots-*" -D "$1" 2>/dev/null
true
