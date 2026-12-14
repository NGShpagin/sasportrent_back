#!/usr/bin/env bash
# Exercise the release state machine in a disposable project with a fake Docker CLI.
set -euo pipefail
root=$PWD
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
cd "$work"
export PATH="$work:$PATH"
cat > docker <<'MOCK'
#!/usr/bin/env bash
set -eu
if [[ $1 == compose ]]; then
  versions=$5
  shift 7
  echo "$(grep '^DEPLOYED_SHA=' "$versions") $*" >> calls
  case $1 in
    ps)
      if [[ ${MISSING_SHA:-} != "" ]] && grep -Fxq "DEPLOYED_SHA=$MISSING_SHA" "$versions"; then exit 0; fi
      awk '/^  [a-z-]+:$/ && $1 != "caddy:" {sub(":", "", $1); print $1, "running healthy"}' docker-compose.prod.yml
      echo "caddy running"
      ;;
    exec) if [[ $2 == -T && $3 == api-gateway && ${FAIL_SHA:-} != "" ]] &&
      grep -Fxq "DEPLOYED_SHA=$FAIL_SHA" "$versions"; then exit 1; fi;;
  esac
fi
MOCK
chmod +x docker
stage=.release-1-1
first=$(printf '%040d' 1)
second=$(printf '%040d' 2)
third=$(printf '%040d' 3)
release() {
  mkdir "$stage"
  cp -R "$root/deploy" "$root/docker-compose.prod.yml" "$stage/"
  printf 'test\n\n\n' | bash "$root/.github/ci/release.sh" "$stage" "$1" "$2" local actor "${@:3}"
}
release "$first" '' true eureka-server api-gateway user-service cart-service order-service catalog-service auth-service authz-service promocode-service
grep -Fxq "DEPLOYED_SHA=$first" .env.versions
release "$second" "$first" false order-service
grep -Fxq "ORDER_SERVICE_TAG=$second" .env.versions
grep -Fxq "USER_SERVICE_TAG=$first" .env.versions
grep -Eq "^DEPLOYED_SHA=$second up .*--no-deps .* order-service$" calls
cp .env.versions expected
: > calls
if FAIL_SHA=$third release "$third" "$second" false user-service; then exit 1; fi
cmp expected .env.versions
grep -Eq "^DEPLOYED_SHA=$second up .* user-service$" calls
if MISSING_SHA=$third release "$third" "$second" false cart-service; then exit 1; fi
cmp expected .env.versions
grep -Eq "^DEPLOYED_SHA=$second up .* cart-service$" calls
if release "$third" "$first" false cart-service; then exit 1; fi
cmp expected .env.versions
: > calls
release "$third" "$second" true
grep -Fxq "DEPLOYED_SHA=$third" .env.versions
grep -Fxq "ORDER_SERVICE_TAG=$second" .env.versions
grep -Fxq "DEPLOYED_SHA=$third pull db caddy" calls
