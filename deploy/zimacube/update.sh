#!/bin/sh
# Access Approval Tool for Omnissa — host-side updater (#83, part 3).
#
# Applies a deployment the administrator approved in the console. The
# application only ever writes a one-line file naming a version; this script
# is the only thing that touches Docker, and it runs on the host, where that
# privilege already lives — the container is never handed the socket.
#
# Triggered by omnissa-approvals-update.path when the intent file appears, or
# run by hand:  sudo sh update.sh
#
# What it does, in order, and why the order matters:
#   1. Find the compose file that actually owns the container — from the
#      container's own labels, never a hardcoded path. CasaOS adopts the app
#      into /var/lib/casaos/apps/<random-id>/ and a re-import changes the id.
#   2. Read and validate the requested version. Shape first (N.N.N), then
#      existence: ask the registry for the manifest, because 1.99.0 passes
#      the regex and would otherwise leave a rewritten compose and a stopped
#      container.
#   3. Record the current pin and keep a copy of the compose file. A rollback
#      returns to the last version this host proved, read from last-known-good,
#      which can differ from the pin.
#   4. Rewrite the pin, on the image: line and in the .env beside the compose
#      file when there is one, pull, hand the mounted directories to the user the
#      target image runs as, recreate. Releases before 1.24.0 ran as root and
#      later ones run as uid 10001; the directories outlive both, so their
#      ownership follows whichever image is about to start — on the way up
#      and again on a rollback.
#   5. Verify — and NOT with the health endpoint. /actuator/health is UP on
#      any version, so it cannot tell a successful upgrade from a pull that
#      silently did nothing. Two checks, both required: the running image's
#      digest equals the registry's digest for the target, and /actuator/info
#      reports the target version.
#   6. On any failure, restore the recorded pin and recreate. Nothing is left
#      half-done.
#   7. Write the outcome next to the request for the console to show. The
#      request itself was consumed (renamed to update-applying) at the start,
#      so the path unit cannot re-fire and a new request cannot be lost. A
#      deploy that changed nothing is a FAILURE.

set -u

APP=omnissa-approvals
REPO="${OMNISSA_UPDATE_REGISTRY_REPO:-squidlyman/omnissa-access-approvals}"
IMAGE="ghcr.io/$REPO"
FLOOR_MAJOR=1; FLOOR_MINOR=19; FLOOR_PATCH=5

log() { printf '%s update: %s\n' "$(date -u +%FT%TZ)" "$*"; }

# ZimaOS: / is read-only, so nothing docker does may touch $HOME. On any
# other host the defaults are fine and the script runs unchanged.
if [ -d "/media/ZIMARAID/$APP" ]; then
    export DOCKER_CONFIG=/media/ZIMARAID/$APP/docker-config
    export HOME=/media/ZIMARAID/$APP
fi

# The control directory: the HOST side of the container's /app/control mount.
# The unit passes it in (deploy.sh read it from the container at install time)
# so that this script can still CONSUME a request when the container is not
# running — a path unit re-fires for as long as the file exists, and a script
# that bailed out before removing it would be started again every few ms.
CONTROL="${OMNISSA_CONTROL_DIR:-}"
[ -n "$CONTROL" ] || CONTROL=$(docker inspect "$APP" --format '{{range .Mounts}}{{if eq .Destination "/app/control"}}{{.Source}}{{end}}{{end}}' 2>/dev/null || :)
[ -n "$CONTROL" ] && [ -d "$CONTROL" ] || { log "no control directory: set OMNISSA_CONTROL_DIR in the unit, or add the /app/control mount and recreate"; exit 1; }
INTENT="$CONTROL/update-requested"
RESULT="$CONTROL/update-result"

APPLYING="$CONTROL/update-applying"

[ -f "$INTENT" ] || { log "nothing requested ($INTENT absent)"; exit 0; }

# One deploy at a time on this host, whether it came from the console or from
# deploy.sh run by hand. Two of them interleaving edits to the same compose
# file is the one way to end up pinned to a version nobody chose.
# The lock lives beside the control directory — on the ZimaCube that is
# /media/ZIMARAID/omnissa-approvals/.deploy.lock, the same file deploy.sh takes.
exec 9>"$(dirname "$CONTROL")/.deploy.lock"
flock -w 900 9 || { log "another deploy has held the lock for 15 minutes; giving up"; exit 1; }

# Consume the request NOW, by renaming it: the console shows "applying" for
# as long as update-applying exists, the path unit stops re-firing, and a new
# request written during this run lands in update-requested untouched instead
# of being deleted by this run's clean-up.
TARGET=$(head -n1 "$INTENT" | tr -d '[:space:]')
CONFIRMED=no; grep -qx 'confirmed=below-floor' "$INTENT" && CONFIRMED=yes
[ -f "$APPLYING" ] && log "a previous run did not finish ($(head -n1 "$APPLYING" 2>/dev/null)); the compose pin may be unverified — the rollback target is the last PROVEN version"
mv -f "$INTENT" "$APPLYING"

# Every exit after this point goes through result(): the verdict is written
# for the console and the applying marker is removed, whatever happened.
result() { # outcome target reason [digest] [version]
    reason=$(printf '%s' "$3" | tr -d '\r\n')   # one line — the console parses key=value per line
    {
        printf 'outcome=%s\n' "$1"
        printf 'target=%s\n' "$2"
        printf 'reason=%s\n' "$reason"
        printf 'digest=%s\n' "${4:-}"
        printf 'version=%s\n' "${5:-}"
        printf 'at=%s\n' "$(date -u +%FT%TZ)"
    } > "$RESULT.tmp" && mv -f "$RESULT.tmp" "$RESULT"
    rm -f "$APPLYING"
    log "$1: $2 — $reason"
}

# ---- 1. the compose file that owns the container -----------------------------
COMPOSE=$(docker inspect "$APP" --format '{{index .Config.Labels "com.docker.compose.project.config_files"}}' 2>/dev/null || :)
PROJECT=$(docker inspect "$APP" --format '{{index .Config.Labels "com.docker.compose.project"}}' 2>/dev/null || :)
[ -n "$COMPOSE" ] && [ -f "$COMPOSE" ] && [ -n "$PROJECT" ] || { result failed "$TARGET" "cannot resolve the compose file from the container's labels — is $APP running?"; exit 1; }

# Health is checked over the LAN address, the way deploy.sh does: the LAN-only
# firewall rule in DOCKER-USER can drop a loopback probe that hairpins through
# the bridge, and a probe that cannot connect would look like a failed deploy.
# Prefer the address the container is actually published on. A host with more
# than one LAN address, such as a ZimaCube with a second NIC up, can route out
# of one while publishing on the other, and a probe at the wrong one is refused
# outright — which looked like two starts in a row that "never became healthy"
# on 2026-11-07, with the application up the whole time. The default route is
# only the fallback for a port published on every address.
PUBLISHED_IP=$(docker port "$APP" 8081/tcp 2>/dev/null | sed 's/^.*-> //' | awk -F: '$1 ~ /^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$/ && $1 != "0.0.0.0" && $1 != "127.0.0.1" {print $1; exit}')
LAN_IP="${LAN_IP:-${PUBLISHED_IP:-$(ip -4 route get 1.1.1.1 2>/dev/null | awk '{for(i=1;i<NF;i++) if($i=="src") print $(i+1)}' | head -1)}}"
if [ -z "${OMNISSA_UPDATE_HEALTH_URL:-}" ] && [ -z "$LAN_IP" ]; then
    # Falling back to loopback here would turn a network hiccup into a
    # "failed deploy" and a needless rollback. Say so and stop instead.
    result failed "$TARGET" "cannot detect the LAN address for the health probe; set OMNISSA_UPDATE_HEALTH_URL in the unit"
    exit 1
fi
HEALTH_URL="${OMNISSA_UPDATE_HEALTH_URL:-http://$LAN_IP:8081}"

# ---- 2. the request, validated ----------------------------------------------------
echo "$TARGET" | grep -Eq '^[0-9]+\.[0-9]+\.[0-9]+$' || { result refused "$TARGET" "not a release version (expected N.N.N)"; exit 1; }

# The same floor the console enforces. The console makes an administrator
# type the version to go below it and records that in the request as a second
# line; a request without that line — dropped in by hand, or from a console
# that skipped the dialog — is refused here too.
# From here on $1 $2 $3 are the TARGET's major, minor and patch — the script
# takes no arguments of its own, so the positional parameters are free.
set -- $(echo "$TARGET" | tr '.' ' ')
if [ "$1" -lt $FLOOR_MAJOR ] || { [ "$1" -eq $FLOOR_MAJOR ] && [ "$2" -lt $FLOOR_MINOR ]; } || \
   { [ "$1" -eq $FLOOR_MAJOR ] && [ "$2" -eq $FLOOR_MINOR ] && [ "$3" -lt $FLOOR_PATCH ]; }; then
    if [ "$CONFIRMED" != yes ]; then
        result refused "$TARGET" "below the rollback floor $FLOOR_MAJOR.$FLOOR_MINOR.$FLOOR_PATCH and not confirmed; approve it in the console, which asks for the version to be typed"
        exit 1
    fi
    log "$TARGET is below the floor; confirmed by the console"
fi

TOKEN=$(curl -fsS "https://ghcr.io/token?scope=repository:$REPO:pull" 2>/dev/null | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')
[ -n "$TOKEN" ] || { result failed "$TARGET" "registry token unavailable — registry unreachable?"; exit 1; }
WANT_DIGEST=$(curl -fsSI -H "Authorization: Bearer $TOKEN" \
    -H "Accept: application/vnd.oci.image.index.v1+json, application/vnd.docker.distribution.manifest.list.v2+json, application/vnd.docker.distribution.manifest.v2+json" \
    "https://ghcr.io/v2/$REPO/manifests/$TARGET" 2>/dev/null | tr -d '\r' | awk 'tolower($1)=="docker-content-digest:"{print $2}')
[ -n "$WANT_DIGEST" ] || { result refused "$TARGET" "the registry has no manifest for $IMAGE:$TARGET"; exit 1; }

# ---- 3. remember where we are -----------------------------------------------------
PREV_LINE=$(grep -E "^[[:space:]]*image:[[:space:]]*$IMAGE:" "$COMPOSE" | head -1)
[ -n "$PREV_LINE" ] || { result failed "$TARGET" "no image: line for $IMAGE in $COMPOSE"; exit 1; }
PREV_TAG=$(echo "$PREV_LINE" | sed -E "s|.*$IMAGE:([^[:space:]\"']+).*|\1|")
# The rollback target is the last version this host PROVED, not whatever the
# compose file says now: a run that died between pinning and verifying leaves
# the file pointing at a version nobody has seen work.
LKG="$CONTROL/last-known-good"
if [ -f "$LKG" ]; then
    LKG_TAG=$(awk 'NR==1{print $1}' "$LKG")
    # The file lives on the control mount the container writes to. The
    # application only ever writes a full version there; anything else is not
    # a rollback target, whoever wrote it, and it never reaches the sed below.
    if [ -n "$LKG_TAG" ] && ! echo "$LKG_TAG" | grep -Eq '^[0-9]+\.[0-9]+\.[0-9]+$'; then
        log "ignoring last-known-good '$LKG_TAG': not a full version"
        LKG_TAG=""
    fi
    [ -n "$LKG_TAG" ] && [ "$LKG_TAG" != "$PREV_TAG" ] && log "compose is pinned to $PREV_TAG but the last proven version is $LKG_TAG; rolling back to the proven one if needed"
    [ -n "$LKG_TAG" ] && PREV_TAG="$LKG_TAG"
fi
echo "$PREV_TAG" | grep -Eq '^[0-9]+\.[0-9]+\.[0-9]+$' || log "WARNING: the rollback target '$PREV_TAG' is a moving tag — pin a full version (deploy.sh <version>) so a rollback lands somewhere known"
PREV_DIGEST=$(docker image inspect --format '{{index .RepoDigests 0}}' "$(docker inspect --format '{{.Image}}' "$APP")" 2>/dev/null)
log "requested $TARGET (pin now $PREV_TAG, running ${PREV_DIGEST#*@})"
cp -p "$COMPOSE" "$COMPOSE.pre-update"

# The pin is rewritten by PATTERN, at write time, through a sibling file:
# not by a line number captured minutes earlier (CasaOS rewrites its copy on
# its own schedule), and not with sed -i, whose flags differ between GNU and
# BSD sed.
# The host side of /app/data, read now while the container still exists.
DATA_SRC=$(docker inspect "$APP" --format '{{range .Mounts}}{{if eq .Destination "/app/data"}}{{.Source}}{{end}}{{end}}' 2>/dev/null || :)

# Ownership follows the image. Up to 1.23.x the application ran as root; from
# 1.24.0 it runs as uid 10001, and that user cannot open a database root
# created (nor, with every capability dropped, can root open one that uid
# 10001 owns). So before a container is started from an image, the data and
# control directories are handed to the user THAT image declares — which makes
# an upgrade across the change work, and a rollback across it work too.
# The container is stopped first, so H2 closes its file before the owner
# changes underneath it. Nothing happens when the owner is already right,
# which is every update that does not cross the change.
align_owner() { # tag
    if grep -Eq '^[[:space:]]*user:' "$COMPOSE"; then
        log "the compose file sets user: itself; leaving directory ownership to whoever set it"
        return 0
    fi
    want=$(docker image inspect --format '{{.Config.User}}' "$IMAGE:$1" 2>/dev/null) || return 0
    case "$want" in
        "") want=0:0 ;;
        *:*) ;;
        *) want="$want:$want" ;;
    esac
    echo "$want" | grep -Eq '^[0-9]+:[0-9]+$' || { log "image user '$want' is not numeric; cannot align ownership from the host"; return 0; }
    stopped=no
    for d in "$DATA_SRC" "$CONTROL"; do
        [ -n "$d" ] && [ -d "$d" ] || continue
        have=$(stat -c '%u:%g' "$d" 2>/dev/null || :)
        db="$d/omnissa-approval.mv.db"
        [ -f "$db" ] && [ "$(stat -c '%u:%g' "$db" 2>/dev/null || :)" != "$want" ] && have="${have}+db"
        [ "$have" = "$want" ] && continue
        if [ "$stopped" = no ]; then
            docker compose -p "$PROJECT" -f "$COMPOSE" stop >/dev/null 2>&1 || :
            stopped=yes
        fi
        log "handing $d to $want for $IMAGE:$1 (was ${have:-unknown})"
        chown -R "$want" "$d" || log "WARNING: chown of $d failed; $IMAGE:$1 may not be able to write there"
    done
}

# The same version goes into the .env beside the compose file. While the
# repository's own compose file owns the container, its image: line reads
# OMNISSA_IMAGE_TAG from there, and any git reset of the checkout puts that
# line back. Until 1.25.3 only deploy.sh wrote the variable, so a reset after a
# console upgrade could quietly bring back an older release at the next recreate.
# Only an existing .env is touched, and it is copied with its mode and owner,
# because on some hosts it holds secrets.
COMPOSE_ENV="$(dirname "$COMPOSE")/.env"
PREV_ENV_TAG=$(sed -n 's/^OMNISSA_IMAGE_TAG=//p' "$COMPOSE_ENV" 2>/dev/null | tail -n 1)
pin_env() { # tag, or empty to remove the variable
    [ -f "$COMPOSE_ENV" ] || return 0
    if cp -p "$COMPOSE_ENV" "$COMPOSE_ENV.new" && {
            # awk, not grep -v: it exits 0 when nothing is left to print, and
            # ends the last line with a newline if the file did not.
            awk '!/^OMNISSA_IMAGE_TAG=/' "$COMPOSE_ENV" &&
            { [ -z "$1" ] || printf 'OMNISSA_IMAGE_TAG=%s\n' "$1"; }
        } > "$COMPOSE_ENV.new" && mv -f "$COMPOSE_ENV.new" "$COMPOSE_ENV"; then
        return 0
    fi
    rm -f "$COMPOSE_ENV.new"
    log "WARNING: could not write OMNISSA_IMAGE_TAG to $COMPOSE_ENV; a git reset of the checkout could bring back an older version"
}

pin() { sed -E "s|^([[:space:]]*image:[[:space:]]*$IMAGE:)[^[:space:]\"']+|\1$1|" "$COMPOSE" > "$COMPOSE.new" && mv -f "$COMPOSE.new" "$COMPOSE"; }
recreate() { # tag
    docker compose -p "$PROJECT" -f "$COMPOSE" pull >/dev/null 2>&1 || return 1
    align_owner "$1"
    docker compose -p "$PROJECT" -f "$COMPOSE" up -d >/dev/null 2>&1
}
running_digest() { docker image inspect --format '{{index .RepoDigests 0}}' "$(docker inspect --format '{{.Image}}' "$APP" 2>/dev/null)" 2>/dev/null; }
wait_healthy() { i=0; until curl -fsS "$HEALTH_URL/actuator/health" >/dev/null 2>&1; do i=$((i+1)); [ $i -ge 36 ] && return 1; sleep 5; done; }
reported_version() { curl -fsS "$HEALTH_URL/actuator/info" 2>/dev/null | sed -n 's/.*"version":"\([^"]*\)".*/\1/p'; }

rollback() { # reason
    log "rolling back to $PREV_TAG: $1"
    pin "$PREV_TAG"
    # A moving or interpolated pin is not a version. Writing it to .env would
    # make the variable name itself, so .env goes back to what it said before.
    if echo "$PREV_TAG" | grep -Eq '^[0-9]+\.[0-9]+\.[0-9]+$'; then pin_env "$PREV_TAG"; else pin_env "$PREV_ENV_TAG"; fi
    # The previous image is still local, so recreate even if the registry has
    # gone away between the pull and now — a failed re-pull must not leave the
    # container down.
    docker compose -p "$PROJECT" -f "$COMPOSE" pull >/dev/null 2>&1 || log "re-pull of $PREV_TAG failed; recreating from the local image"
    # Hand the directories back to the user the previous image runs as. This
    # is what makes a rollback across the 1.24.0 change land on its feet.
    align_owner "$PREV_TAG"
    back=ok
    docker compose -p "$PROJECT" -f "$COMPOSE" up -d >/dev/null 2>&1 || back="recreate of $PREV_TAG failed"
    [ "$back" = ok ] && { wait_healthy || back="$PREV_TAG never became healthy"; }
    if [ "$back" = ok ]; then
        result rolled-back "$TARGET" "$1" "$(running_digest)" "$(reported_version)"
    else
        # Not the same thing as a clean revert, and must not look like one:
        # the service may be down. Check: docker logs $APP
        result rollback-failed "$TARGET" "$1 — and the rollback did not come back up: $back" "$(running_digest)" "$(reported_version)"
    fi
    exit 1
}

# ---- 4. pin, pull, recreate ---------------------------------------------------------
pin "$TARGET"
grep -q "$IMAGE:$TARGET" "$COMPOSE" || { cp -p "$COMPOSE.pre-update" "$COMPOSE"; result failed "$TARGET" "compose rewrite did not take"; exit 1; }
pin_env "$TARGET"
recreate "$TARGET" || rollback "pull or recreate failed"

# ---- 5. prove it -------------------------------------------------------------------------
wait_healthy || rollback "container never became healthy"
GOT_DIGEST=$(running_digest)
case "$GOT_DIGEST" in
    *"$WANT_DIGEST") ;;
    *) rollback "running digest ${GOT_DIGEST#*@} does not match the registry's $WANT_DIGEST for $TARGET — the deploy changed nothing" ;;
esac
# /actuator/info exists from 1.22.0. An older target cannot report its
# version, so a rollback to one rests on the digest check alone — otherwise
# every such rollback would be reverted for a check the target cannot pass.
GOT_VERSION=$(reported_version)
if [ "$GOT_VERSION" != "$TARGET" ]; then
    if [ "$1" -gt 1 ] || { [ "$1" -eq 1 ] && [ "$2" -ge 22 ]; }; then
        rollback "the application reports version '${GOT_VERSION:-?}', not $TARGET"
    fi
    log "$TARGET predates /actuator/info; accepted on digest alone"
    GOT_VERSION="$TARGET (by digest)"
fi

# ---- 7. done ---------------------------------------------------------------------------------
rm -f "$COMPOSE.pre-update"
# Deliberately no `docker image prune`: this is a shared host, and the
# previous tag stays cached so a rollback does not depend on the registry.
printf '%s %s\n' "$TARGET" "$GOT_DIGEST" > "$LKG.tmp" && mv -f "$LKG.tmp" "$LKG"
result deployed "$TARGET" "digest and version verified" "$GOT_DIGEST" "$GOT_VERSION"
