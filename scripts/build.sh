#!/usr/bin/env sh
set -eu
PROJECT_ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$PROJECT_ROOT/frontend"
npm ci --no-audit --no-fund
npm test
npm run build
cd "$PROJECT_ROOT"
rm -rf backend/src/main/resources/static
mkdir -p backend/src/main/resources/static releases
cp -R frontend/dist/. backend/src/main/resources/static/
cd backend
./mvnw -B verify
cp target/orquestralog-0.1.0.jar ../releases/
