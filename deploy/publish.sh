#!/usr/bin/env bash
# Runs on the GitHub runner. Send only the Compose bundle, not the source tree.
set -euo pipefail
umask 077
: "${DEPLOY_HOST:?Missing DEPLOY_HOST}" "${DEPLOY_USER:?Missing DEPLOY_USER}"
: "${DEPLOY_SSH_KEY:?Missing DEPLOY_SSH_KEY}" "${DEPLOY_KNOWN_HOSTS:?Missing DEPLOY_KNOWN_HOSTS}"
: "${GHCR_TOKEN:?Missing GITHUB_TOKEN}"
: "${DEPLOY_PORT:=22}" "${WEB_PORT:=8088}" "${WEB_BIND:=0.0.0.0}"
if [[ -z ${PUBLIC_ORIGIN:-} ]]; then
  PUBLIC_ORIGIN="http://$DEPLOY_HOST"
  if [[ $WEB_PORT != 80 ]]; then PUBLIC_ORIGIN+=":$WEB_PORT"; fi
fi
[[ $DEPLOY_HOST =~ ^[A-Za-z0-9][A-Za-z0-9.-]*$ && $DEPLOY_USER =~ ^[a-z_][a-z0-9_-]*$ ]] || {
  echo 'Use an IPv4 address or DNS name and a Linux username.' >&2; exit 1;
}
for port in "$DEPLOY_PORT" "$WEB_PORT"; do
  [[ $port =~ ^[1-9][0-9]{0,4}$ && $port -le 65535 ]] || { echo 'Invalid port.' >&2; exit 1; }
done
[[ $WEB_BIND == 0.0.0.0 || $WEB_BIND == 127.0.0.1 ]] || { echo 'Invalid WEB_BIND.' >&2; exit 1; }
[[ $PUBLIC_ORIGIN =~ ^https?://[a-zA-Z0-9.-]+(:[0-9]{1,5})?$ ]] || {
  echo 'Set PUBLIC_ORIGIN to the browser origin without a path or trailing slash.' >&2; exit 1;
}

work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
printf '%s\n' "$DEPLOY_SSH_KEY" | tr -d '\r' > "$work/key"
printf '%s\n' "$DEPLOY_KNOWN_HOSTS" | tr -d '\r' > "$work/known_hosts"
unset DEPLOY_SSH_KEY DEPLOY_KNOWN_HOSTS
ssh_opts=(-i "$work/key" -p "$DEPLOY_PORT" -o BatchMode=yes -o IdentitiesOnly=yes
  -o StrictHostKeyChecking=yes -o "UserKnownHostsFile=$work/known_hosts"
  -o ConnectTimeout=20 -o ServerAliveInterval=20 -o ServerAliveCountMax=6)
remote="$DEPLOY_USER@$DEPLOY_HOST"
[[ $GITHUB_RUN_ID =~ ^[0-9]+$ && $GITHUB_RUN_ATTEMPT =~ ^[0-9]+$ && $GITHUB_ACTOR =~ ^[a-zA-Z0-9_.-]+(\[bot\])?$ ]] || {
  echo 'Invalid Actions run metadata.' >&2; exit 1;
}
release="yanxiang-v2/releases/$GITHUB_RUN_ID-$GITHUB_RUN_ATTEMPT"

bundle="$work/bundle"
export WEB_BIND WEB_PORT PUBLIC_ORIGIN
bash deploy/stage.sh "$bundle"

# Fail before the first SSH connection if the deployment bundle is invalid.
DB_PASSWORD=check MYSQL_ROOT_PASSWORD=check docker compose --env-file "$bundle/images.env" \
  -f "$bundle/compose.yaml" config --quiet
# These paths and the actor are validated runner values, expanded locally by design.
extract="umask 077 && mkdir -p yanxiang-v2/releases && mkdir '$release' && tar -xzf - -C '$release'"
activate="cd '$release' && bash deploy.sh '$GITHUB_ACTOR'"
# shellcheck disable=SC2029
tar -C "$bundle" -czf - . | ssh "${ssh_opts[@]}" "$remote" "$extract"
# shellcheck disable=SC2029
printf '%s\n' "$GHCR_TOKEN" | ssh "${ssh_opts[@]}" "$remote" "$activate"
