#!/usr/bin/env bash
# Run from the existing Compose project directory. Keep its network and volume names.
set -euo pipefail
umask 077
stage=$1 sha=$2 base=$3 prefix=$4 actor=$5 reconcile=$6
shift 6
changed=("$@")
[[ $stage =~ ^\.release-[0-9]+-[0-9]+$ && $sha =~ ^[a-f0-9]{40}$ ]]
exec 9>.deploy.lock
flock -w 30 9
previous="$stage/previous"
mkdir "$previous"
export DOCKER_CONFIG="$stage/docker"
mkdir "$DOCKER_CONFIG"
restore=false
cleanup() {
  local code=$?
  trap - EXIT INT TERM
  set +e
  if [[ $restore == true ]]; then rollback; fi
  docker logout ghcr.io >/dev/null 2>&1 || true
  rm -rf -- "$stage"
  exit "$code"
}
trap cleanup EXIT
trap 'exit 1' INT TERM

IFS= read -r registry
IFS= read -r access
IFS= read -r secret
printf '%s' "$registry" | docker login ghcr.io -u "$actor" --password-stdin
unset registry

# Read the tag inventory from Compose. Never source the production .env as shell code.
mapfile -t services < <(awk '/^    image: .*IMAGE_PREFIX/ {split($2,a,"/"); split(a[2],b,":"); print b[1]}' "$stage/docker-compose.prod.yml")
(( ${#services[@]} > 0 ))
full=true
for service in "${services[@]}"; do
  if [[ " ${changed[*]} " != *" $service "* ]]; then full=false; fi
done
if [[ $full == false ]]; then
  if [[ -z $base ]] || ! grep -Fxq "DEPLOYED_SHA=$base" .env.versions; then
    echo "Production differs from the planned base. Run ci-cd manually for a full release." >&2
    exit 1
  fi
fi

versions="$stage/versions"
# shellcheck source=deploy/vendor.env
source "$stage/deploy/vendor.env"
{
  echo "DEPLOYED_SHA=$sha"
  echo "IMAGE_PREFIX=$prefix"
  echo "POSTGRES_IMAGE=$prefix/postgres:$POSTGRES_TAG"
  echo "CADDY_IMAGE=$prefix/caddy:$CADDY_TAG"
  for service in "${services[@]}"; do
    key="${service^^}_TAG"
    key=${key//-/_}
    if [[ " ${changed[*]} " == *" $service "* ]]; then
      echo "$key=$sha"
    else
      grep -E "^${key}=[0-9a-f]{40}$" .env.versions
    fi
  done
} > "$versions"

compose() {
  docker compose --env-file .env --env-file "$versions" -f docker-compose.prod.yml "$@"
}

# Snapshot the last release before touching live files, including pre-migration deployments.
files=(docker-compose.prod.yml deploy/Caddyfile deploy/db/init-schemas.sh deploy/ensure-schemas.sh)
mkdir -p "$previous/deploy/db" deploy/db
for file in "${files[@]}" .env; do
  if [[ -f $file ]]; then cp -p "$file" "$previous/$file"; fi
done
if [[ -f .env.versions ]]; then
  cp .env.versions "$previous/versions"
elif [[ -f docker-compose.prod.yml && -f .env ]]; then
  gateway=$(docker compose -f docker-compose.prod.yml ps -q api-gateway)
  if [[ -n $gateway ]]; then
    old=$(docker inspect -f '{{.Config.Image}}' "$gateway")
    [[ ${old##*:} =~ ^[0-9a-f]{40}$ ]]
    printf 'IMAGE_PREFIX=%s\nIMAGE_TAG=%s\nPOSTGRES_IMAGE=%s/postgres:%s\nCADDY_IMAGE=%s/caddy:%s\n' \
      "$prefix" "${old##*:}" "$prefix" "$POSTGRES_TAG" "$prefix" "$CADDY_TAG" > "$previous/versions"
  fi
fi

check_stack() {
  local service states
  states=$(compose ps --all --format '{{.Service}} {{.State}} {{.Health}}') || return 1
  for service in db "${services[@]}"; do
    if ! grep -Fxq "$service running healthy" <<< "$states"; then
      echo "Missing or unhealthy: $service" >&2
      return 1
    fi
  done
  grep -Eq '^caddy running( |$)' <<< "$states" || return 1
  # The public proxy deliberately excludes actuator. Exercise the API via the gateway.
  compose exec -T api-gateway curl -fsS --retry 8 --retry-all-errors --retry-delay 4 \
    --max-time 6 --retry-max-time 60 http://localhost:8080/v3/api-docs -o /dev/null
}

start() {
  if [[ $reconcile == true ]]; then
    compose up -d --no-build --pull never --wait --wait-timeout 300 || return 1
    compose exec -T caddy caddy reload --config /etc/caddy/Caddyfile --adapter caddyfile || return 1
  elif (( ${#changed[@]} )); then
    compose up -d --no-build --no-deps --pull never --wait --wait-timeout 180 "${changed[@]}" || return 1
  fi
  check_stack
}

started=false
rollback() {
  echo "Deployment failed. Restoring previous configuration." >&2
  for file in "${files[@]}" .env; do
    if [[ -f $previous/$file ]]; then cp -p "$previous/$file" "$file"; fi
  done
  if [[ $started == true && -f $previous/versions ]]; then
    versions="$previous/versions"
    if start; then echo "Rollback complete"; else echo "Rollback failed. Check Compose immediately." >&2; fi
  elif [[ $started == true ]]; then
    echo "First deployment: no previous release available." >&2
  fi
}
restore=true

touch .env
chmod 600 .env
has_key() { grep -qE "^$1=" .env; }

# usage: ensure_key KEY [generator-command...]
ensure_key() {
  local key="$1"; shift
  if has_key "$key"; then
    return 0
  fi
  local value
  value="$("$@")"
  printf '%s=%s\n' "$key" "$value" >> .env
  echo "appended missing $key"
}

ensure_key DB_ADMIN_PASSWORD     openssl rand -base64 24
ensure_key USERS_DB_PASSWORD     openssl rand -base64 24
ensure_key AUTH_DB_PASSWORD      openssl rand -base64 24
ensure_key AUTHZ_DB_PASSWORD     openssl rand -base64 24
ensure_key CART_DB_PASSWORD      openssl rand -base64 24
ensure_key ORDER_DB_PASSWORD     openssl rand -base64 24
ensure_key PROMOCODE_DB_PASSWORD openssl rand -base64 24
ensure_key CATALOG_DB_PASSWORD   openssl rand -base64 24
ensure_key READONLY_DB_PASSWORD  openssl rand -base64 24
ensure_key INTERNAL_API_KEY      openssl rand -hex 32
ensure_key JWT_SECRET            openssl rand -base64 48
ensure_key ADMIN_PASSWORD        openssl rand -base64 18

if [[ -n $access && -n $secret ]]; then
  sed '/^S3_ACCESS_KEY=/d; /^S3_SECRET_KEY=/d' .env > "$stage/env"
  printf 'S3_ACCESS_KEY=%s\nS3_SECRET_KEY=%s\n' "$access" "$secret" >> "$stage/env"
  mv "$stage/env" .env
  if ! cmp -s .env "$previous/.env" && [[ " ${changed[*]} " != *" catalog-service "* ]]; then
    changed+=(catalog-service)
  fi
fi
unset access secret
for file in "${files[@]}"; do cp -p "$stage/$file" "$file"; done
compose config -q
if [[ $reconcile == true ]]; then
  compose pull db caddy
fi
if (( ${#changed[@]} )); then compose pull "${changed[@]}"; fi
started=true
if [[ $reconcile == true ]]; then
  compose up -d --no-build --pull never --wait --wait-timeout 90 db
  compose exec -T db bash < deploy/ensure-schemas.sh
fi
start
mv "$versions" .env.versions
restore=false
echo "Deployed $sha"
