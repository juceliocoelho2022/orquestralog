#!/usr/bin/env sh
set -eu
PROJECT_ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
cd "$PROJECT_ROOT"
exec java -Xms128m -Xmx768m -jar releases/orquestralog-0.1.0.jar --spring.profiles.active=demo --server.address=127.0.0.1 --server.port=8090
