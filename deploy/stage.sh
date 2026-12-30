#!/usr/bin/env bash
# Package exactly the same images and empty-database schema for CI and Ubuntu.
set -euo pipefail
bundle=${1:?Missing bundle directory}
[[ $BACKEND_DIGEST =~ ^sha256:[0-9a-f]{64}$ && $FRONTEND_DIGEST =~ ^sha256:[0-9a-f]{64}$ ]] || {
  echo 'Missing or invalid build digest.' >&2; exit 1;
}
mkdir -p "$bundle/initdb"
cp deploy/{compose.yaml,deploy.sh} "$bundle/"
sql=backend/src/main/resources/sql
cp "$sql/schema.sql" "$bundle/initdb/01-schema.sql"
cp "$sql/inspection-v2.sql" "$bundle/initdb/02-inspection.sql"
cp "$sql/trade-v2.sql" "$bundle/initdb/03-trade.sql"
cp deploy/04-catalog.sql "$bundle/initdb/"
cat > "$bundle/images.env" <<EOF
BACKEND_IMAGE=ghcr.io/${GITHUB_REPOSITORY,,}-backend@$BACKEND_DIGEST
FRONTEND_IMAGE=ghcr.io/${GITHUB_REPOSITORY,,}-frontend@$FRONTEND_DIGEST
WEB_BIND=$WEB_BIND
WEB_PORT=$WEB_PORT
PUBLIC_ORIGIN=$PUBLIC_ORIGIN
EOF
