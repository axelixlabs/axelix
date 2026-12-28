#!/usr/bin/env bash
# Run from the production Compose directory after uploading axelix-docs-next.
set -euo pipefail

# Probe this VM's TLS listener directly, bypassing external caches and redirects.
live_service() {
    curl --silent --show-error "$@" --max-time 5 --insecure --noproxy '*' \
        --resolve axelix.io:443:127.0.0.1 https://axelix.io/docs -D - -o /dev/null |
        awk 'tolower($1) == "x-docs-service:" {print $2}' | tr -d '\r'
}

switch_to() {
    local service
    printf "set \$docs_service %s;\n" "$1" > docs-upstream/active.tmp
    mv docs-upstream/active.tmp docs-upstream/active.conf

    # The original Nginx container predates the directory mount. Mirror the
    # include there until its next recreation, without restarting the proxy.
    if ! docker compose exec -T nginx cat /etc/nginx/docs/active.conf 2>/dev/null |
        cmp -s - docs-upstream/active.conf; then
        docker compose exec -T nginx sh -ec '
            mkdir -p /etc/nginx/docs
            cat > /etc/nginx/docs/active.tmp
            mv /etc/nginx/docs/active.tmp /etc/nginx/docs/active.conf
        ' < docs-upstream/active.conf
    fi

    docker compose exec -T nginx nginx -t
    docker compose exec -T nginx nginx -s reload
    # Reload is asynchronous. Confirm that new connections reach the intended slot.
    for _ in {1..15}; do
        if service=$(live_service --fail) && [[ "$service" == "$1" ]]; then return 0; fi
        sleep 1
    done
    echo "Nginx did not switch to $1" >&2
    return 1
}

# Keep the old service running until every old worker has finished its requests.
stop_after_drain() {
    local workers
    for _ in {1..60}; do
        workers=$(docker compose top nginx)
        if [[ "$workers" != *"worker process is shutting down"* ]]; then
            docker compose stop "$1"
            return
        fi
        sleep 1
    done
    echo "Nginx is still draining connections. Leaving $1 running." >&2
}

mkdir -p docs-upstream
active=$(live_service)
# Before the first reload the original Nginx config has no service header.
if [[ -z "$active" && ! -f docs-upstream/active.conf ]]; then active=docs; fi
case "$active" in
    docs) next=docs-green ;;
    docs-green) next=docs ;;
    *) echo "Cannot identify the active docs service" >&2; exit 1 ;;
esac

# Keep one generation of hashed assets for browsers still using the old HTML.
# Save a clean copy before merging so older generations do not accumulate.
static=.next/standalone/.next/static
cp -a "axelix-docs-next/$static" axelix-docs-next/current-static
previous="axelix-$active/current-static"
if [[ ! -d "$previous" ]]; then previous="axelix-$active/$static"; fi
cp -an "$previous/." "axelix-docs-next/$static/"
rm -rf "axelix-$next"
mv axelix-docs-next "axelix-$next"

if ! docker compose up --build --no-deps --wait --wait-timeout 120 "$next"; then
    docker compose stop "$next"
    exit 1
fi
trap 'echo "Restoring $active" >&2; switch_to "$active"; stop_after_drain "$next"' EXIT
switch_to "$next"
trap - EXIT
stop_after_drain "$active"
