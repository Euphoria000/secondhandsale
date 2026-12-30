#!/usr/bin/env bash
# Runs on Ubuntu, in a fresh directory under ~/yanxiang-v2/releases/.
set -euo pipefail
umask 077
cd -- "$(dirname -- "$0")"
release=$PWD
root=$(cd ../.. && pwd -P)
[[ $release == "$root"/releases/* && -f images.env && -f compose.yaml && -d initdb ]] || {
  echo 'Expected a staged Yanxiang release.' >&2; exit 1;
}
exec 9>"$root/deploy.lock"
flock -w 60 9 || { echo 'Another deployment is running.' >&2; exit 1; }

# Receive the short-lived, read-only package token on stdin, never on the command line.
export DOCKER_CONFIG
DOCKER_CONFIG=$(mktemp -d)
trap 'rm -rf -- "$DOCKER_CONFIG"' EXIT
docker login ghcr.io --username "${1:?GitHub actor required}" --password-stdin
docker compose version
docker info --format 'Docker Engine {{.ServerVersion}}'

# Keep database credentials outside both the release tree and the runner.
if [[ ! -f $root/.env ]]; then
  if [[ -L $root/current ]] || docker volume inspect yanxiang-v2-prod_mysql_data >/dev/null 2>&1; then
    echo 'Existing installation: restore ~/yanxiang-v2/.env from backup.' >&2
    exit 1
  fi
  openssl rand -hex 32 | sed 's/^/MYSQL_ROOT_PASSWORD=/' > "$root/.env.new"
  openssl rand -hex 32 | sed 's/^/DB_PASSWORD=/' >> "$root/.env.new"
  mv -- "$root/.env.new" "$root/.env"
fi
chmod 600 "$root/.env"

# Reuse the initial schema directory across releases: no DB recreation on an app update.
if [[ ! -d $root/initdb ]]; then
  chmod 755 initdb
  chmod 644 initdb/*.sql
  mv -- initdb "$root/initdb"
fi

compose() {
  local dir=$1
  shift
  docker compose --project-directory "$root" --env-file "$root/.env" \
    --env-file "$dir/images.env" -f "$dir/compose.yaml" "$@"
}

compose "$release" config --quiet
# Resolve both immutable images before touching any running containers.
compose "$release" pull backend frontend
compose "$release" up -d --wait --wait-timeout 240 mysql
if ! compose "$release" up -d --pull never --wait --wait-timeout 210; then
  echo 'Deployment failed; checking the last healthy release.' >&2
  compose "$release" ps -a || true
  if [[ -L $root/current ]]; then
    compose "$root/current" up -d --pull never --wait --wait-timeout 210 || {
      echo 'Rollback failed; inspect the server logs.' >&2; exit 1;
    }
    echo 'Previous application release restored.' >&2
  fi
  exit 1
fi

if [[ -L $root/current ]]; then
  ln -sfn -- "$(readlink "$root/current")" "$root/previous"
fi
ln -sfn -- "$release" "$root/current.next"
mv -Tf -- "$root/current.next" "$root/current"
compose "$release" ps
