#!/usr/bin/env bash
set -Eeuo pipefail
umask 077

DEPLOY_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
APP=/var/lib/church/app.jar
WEB=/var/www/church
BACKUP=
STAGE=

fail() { echo "ERROR: $*" >&2; exit 1; }
trap 'code=$?; echo "ERROR: command failed (exit $code). Backup: ${BACKUP:-none}; staging: ${STAGE:-none}. Do not delete these paths." >&2; exit "$code"' ERR

[[ $(id -un) == churchadmin ]] || fail 'Run as churchadmin, not root or churchsvc.'
[[ $# -ge 1 ]] || fail 'Usage: deploy.sh status|stop|start|deploy backend|frontend|rollback backend|frontend backup.NAME'
UID_SERVICE=$(id -u churchsvc)

service() {
    sudo -u churchsvc env XDG_RUNTIME_DIR="/run/user/$UID_SERVICE" \
        DBUS_SESSION_BUS_ADDRESS="unix:path=/run/user/$UID_SERVICE/bus" \
        systemctl --user "$@" church.service
}

status() {
    service show -p ActiveState -p SubState -p Result -p MainPID \
        -p ExecMainStatus -p ExecMainExitTimestamp
}

site_url() {
    IFS= read -r SITE < "$DEPLOY_DIR/deploy-site.conf"
    SITE=${SITE%$'\r'}
    [[ $SITE =~ ^https://[A-Za-z0-9.-]+(:[0-9]+)?/?$ ]] || fail 'deploy-site.conf must contain one HTTPS origin.'
    SITE=${SITE%/}
}

check_api() {
    site_url
    local code
    code=$(curl --fail --silent --show-error --connect-timeout 5 --max-time 15 \
        --output /dev/null --write-out '%{http_code}' "$SITE/api/official/index") || return 1
    [[ $code == 200 ]] || { echo "Unexpected HTTP $code" >&2; return 1; }
    echo 'HTTP 200'
}

start() {
    service start
    local attempt
    for attempt in {1..12}; do
        if service is-active --quiet && check_api; then
            echo 'BACKEND_START_OK'
            return
        fi
        echo "Waiting for API readiness: $attempt/12" >&2
        sleep 5
    done
    status
    fail 'Backend readiness failed; no automatic relaunch. Inspect the service.'
}

stop() {
    service stop
    local state
    state=$(service show -p ActiveState --value)
    if [[ $state != inactive ]]; then
        status
        fail 'Stop did not produce inactive. No file replacement. Investigate exit 143 before retrying.'
    fi
    echo 'BACKEND_STOP_OK'
}

hash() { sudo sha256sum -- "$1" | cut -d ' ' -f 1; }

new_backup() {
    BACKUP=$(mktemp -d "$DEPLOY_DIR/backup.XXXXXXXX")
    echo "Backup: $BACKUP"
}

verify_upload() {
    local actual expected
    [[ -f $1 && ! -L $1 && -s $1 ]] || fail "Missing or invalid upload: $1"
    actual=$(hash "$1")
    echo "Uploaded SHA-256: $actual"
    read -r -p 'Paste the SHA-256 printed by the local build: ' expected
    [[ $expected =~ ^[0-9a-fA-F]{64}$ ]] || fail 'Expected a 64-digit SHA-256.'
    [[ ${expected,,} == "$actual" ]] || fail 'Upload hash mismatch; nothing deployed.'
}

prepare_backend() {
    local source=$1
    STAGE=$(sudo mktemp /var/lib/church/.app-deploy.XXXXXXXX)
    sudo install -o churchsvc -g churchsvc -m 600 -- "$source" "$STAGE"
    [[ $(hash "$source") == "$(hash "$STAGE")" ]] || fail 'Staged JAR hash mismatch.'
}

replace_backend() {
    stop
    sudo mv -T -- "$STAGE" "$APP"
    STAGE=
    start
}

prepare_frontend() {
    local source=$1 entries entry types
    entries=$(sudo tar -tzf "$source")
    while IFS= read -r entry; do
        [[ $entry != /* && "/$entry/" != *"/../"* ]] || fail 'Unsafe archive path.'
    done <<< "$entries"
    types=$(sudo tar -tvzf "$source" | cut -c 1 | sort -u)
    [[ $types == '-' || $types == d || $types == $'-\nd' ]] || fail 'Archive must contain only regular files and directories.'
    STAGE=$(sudo mktemp -d /var/www/.church-stage.XXXXXXXX)
    sudo chmod 755 "$STAGE"
    sudo tar --no-same-owner --no-same-permissions -xzf "$source" -C "$STAGE"
    sudo test -s "$STAGE/index.html"
    sudo find "$STAGE" -type d -exec chmod 755 {} +
    sudo find "$STAGE" -type f -exec chmod 644 {} +
}

replace_frontend() {
    local displaced
    displaced=$(sudo mktemp -d /var/www/.church-before.XXXXXXXX)
    sudo mv -T -- "$WEB" "$displaced/web"
    if ! sudo mv -T -- "$STAGE" "$WEB"; then
        sudo mv -T -- "$displaced/web" "$WEB"
        fail 'Frontend switch failed; previous web root restored.'
    fi
    STAGE=
    echo "Previous web root retained: $displaced/web"
    check_api
}

deploy() {
    local target=$1 upload
    site_url
    case $target in
        backend)
            upload="$DEPLOY_DIR/app-next.jar"
            verify_upload "$upload"
            if [[ $(hash "$APP") == "$(hash "$upload")" ]]; then
                service is-active --quiet
                check_api
                new_backup
                mv -- "$upload" "$BACKUP/app-next.jar"
                echo 'BACKEND_UNCHANGED'
                return
            fi
            new_backup
            sudo cp -p -- "$APP" "$BACKUP/app-before.jar"
            [[ $(hash "$APP") == "$(hash "$BACKUP/app-before.jar")" ]] || fail 'Backup hash mismatch.'
            prepare_backend "$upload"
            replace_backend
            ;;
        frontend)
            upload="$DEPLOY_DIR/frontend-next.tar.gz"
            verify_upload "$upload"
            service is-active --quiet
            check_api
            new_backup
            sudo tar -C "$WEB" -czf "$BACKUP/frontend-before.tar.gz" .
            prepare_frontend "$upload"
            replace_frontend
            echo 'Check the browser, login and history images before declaring success.'
            ;;
        *) fail 'Target must be backend or frontend.' ;;
    esac
    mv -- "$upload" "$BACKUP/$(basename -- "$upload")"
    echo "DEPLOY_OK: $target; backup $BACKUP"
}

rollback() {
    local target=$1 name=$2 source
    [[ $name =~ ^backup\.[A-Za-z0-9]{8}$ ]] || fail 'Specify the backup.NAME printed by deploy.'
    source="$DEPLOY_DIR/$name"
    [[ -d $source && ! -L $source ]] || fail 'Backup directory not found.'
    case $target in
        backend)
            sudo test -s "$source/app-before.jar"
            new_backup
            sudo cp -p -- "$APP" "$BACKUP/app-before.jar"
            [[ $(hash "$APP") == "$(hash "$BACKUP/app-before.jar")" ]] || fail 'Pre-rollback backup hash mismatch.'
            prepare_backend "$source/app-before.jar"
            replace_backend
            ;;
        frontend)
            sudo test -s "$source/frontend-before.tar.gz"
            new_backup
            sudo tar -C "$WEB" -czf "$BACKUP/frontend-before.tar.gz" .
            prepare_frontend "$source/frontend-before.tar.gz"
            replace_frontend
            ;;
        *) fail 'Target must be backend or frontend.' ;;
    esac
    echo "ROLLBACK_OK: $target; pre-rollback backup $BACKUP"
}

case "$1:$#" in
    status:1) status ;;
    stop:1|start:1|deploy:2|rollback:3)
        exec 9>"$DEPLOY_DIR/.deploy.lock"
        flock -n 9 || fail 'Another deployment command is running.'
        case $1 in
            stop) stop ;;
            start) start ;;
            deploy) deploy "$2" ;;
            rollback) rollback "$2" "$3" ;;
        esac
        ;;
    *) fail 'Usage: deploy.sh status|stop|start|deploy backend|frontend|rollback backend|frontend backup.NAME' ;;
esac
