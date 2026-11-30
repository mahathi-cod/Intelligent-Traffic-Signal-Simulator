#!/usr/bin/env sh
# ./run.sh            -> GUI
# ./run.sh --console  -> console menu version
cd "$(dirname "$0")"
JAVA=java
if ! command -v java >/dev/null 2>&1; then
    for d in "/c/Program Files/Eclipse Adoptium"/jdk-*; do JAVA="$d/bin/java"; done
fi
[ -f TrafficSimulator.jar ] || sh ./build.sh
exec "$JAVA" -jar TrafficSimulator.jar "$@"
