#!/usr/bin/env bash
#
# Restore Access Approval Tool state from a backup archive.
#
#   sudo sh restore.sh /media/ZIMARAID/Backups/OmnissaApprovals/omnissa-approvals-YYYYmmdd-HHMMSS.tar.gz
#   sudo sh restore.sh <archive> --db-only     # database only, keep current env/secrets
#
# The app is stopped for the restore (the H2 file cannot be swapped underneath a
# running app) and started again afterwards. The state being replaced is copied
# aside first, so a bad restore is itself recoverable.
#
set -eu

ARCHIVE="${1:-}"
APP_DIR="${APP_DIR:-/media/ZIMARAID/omnissa-approvals}"
CONTAINER="${CONTAINER:-omnissa-approvals}"
DB_ONLY=0
ENV_RESTORED=0

[ -n "$ARCHIVE" ] || { sed -n '2,12p' "$0"; exit 2; }
[ -f "$ARCHIVE" ] || { echo "ERROR: no such archive: $ARCHIVE" >&2; exit 1; }
shift || true
while [ $# -gt 0 ]; do
  case "$1" in
    --db-only) DB_ONLY=1 ;;
    *) echo "Unknown option: $1" >&2; exit 2 ;;
  esac
  shift
done

STAGE="$(mktemp -d)"
trap 'rm -rf "$STAGE"' EXIT
tar -xzf "$ARCHIVE" -C "$STAGE"

[ -f "$STAGE/data/omnissa-approval.mv.db" ] || {
  echo "ERROR: archive contains no database" >&2; exit 1; }

echo "=== Archive ==="
cat "$STAGE/MANIFEST.txt" 2>/dev/null || echo "(no manifest)"
echo
printf 'Restore this over the CURRENT state? Type RESTORE to continue: '
read -r answer
[ "$answer" = "RESTORE" ] || { echo "Aborted."; exit 1; }

SAFETY="$APP_DIR/pre-restore-$(date +%Y%m%d-%H%M%S)"
mkdir -p "$SAFETY"
cp "$APP_DIR/data/omnissa-approval.mv.db" "$SAFETY/" 2>/dev/null || true
cp "$APP_DIR/omnissa-approvals.env" "$SAFETY/" 2>/dev/null || true
chmod 700 "$SAFETY"
echo "Current state copied to $SAFETY"

# Which compose file owns the container? Ask the container, as update.sh and
# deploy.sh do. Once CasaOS has adopted the app, its copy under
# /var/lib/casaos/apps/<id>/ is in charge and this repository's file governs
# nothing. Until 1.25.2 this script pointed compose at the repository's file:
# its "stop" found no container in that project and succeeded, so the database
# was replaced under the running app, and its "up" worked from the
# repository's image pin, which can be older than the one running.
COMPOSE=$(docker inspect "$CONTAINER" --format '{{index .Config.Labels "com.docker.compose.project.config_files"}}' 2>/dev/null || :)
PROJECT=$(docker inspect "$CONTAINER" --format '{{index .Config.Labels "com.docker.compose.project"}}' 2>/dev/null || :)
[ -n "$COMPOSE" ] && [ -f "$COMPOSE" ] && [ -n "$PROJECT" ] || { COMPOSE=""; PROJECT=""; }

# No container at all (a rebuilt host, or one removed after a wedge): restore
# the files and say how to bring the app up, rather than wait two minutes on a
# health check for a container that does not exist.
HAVE_CONTAINER=0
docker inspect "$CONTAINER" >/dev/null 2>&1 && HAVE_CONTAINER=1
[ "$HAVE_CONTAINER" = "1" ] || echo "NOTE: there is no container named $CONTAINER. The files will be restored, and nothing started."

echo "Stopping $CONTAINER…"
# The container itself, not a compose project: it is the one thing that has
# to be stopped, whoever owns it. Up to 60 s, because an open event stream
# holds a graceful shutdown for about 30 s.
docker stop -t 60 "$CONTAINER" >/dev/null 2>&1 || true
if [ "$(docker inspect --format '{{.State.Running}}' "$CONTAINER" 2>/dev/null)" = "true" ]; then
  echo "ERROR: $CONTAINER is still running. Nothing was restored." >&2
  exit 1
fi

cp "$STAGE/data/omnissa-approval.mv.db" "$APP_DIR/data/omnissa-approval.mv.db"
# This script runs as root, so the restored file is root's. From 1.24.0 the
# container runs as uid 10001 and could not open it; give it to whoever owns
# the data directory, which deploy.sh and update.sh keep matched to the image.
chown "$(stat -c '%u:%g' "$APP_DIR/data")" "$APP_DIR/data/omnissa-approval.mv.db"
if [ "$DB_ONLY" = "0" ] && [ -f "$STAGE/omnissa-approvals.env" ]; then
  cp "$STAGE/omnissa-approvals.env" "$APP_DIR/omnissa-approvals.env"
  chmod 600 "$APP_DIR/omnissa-approvals.env"
  ENV_RESTORED=1
  echo "Restored env file (secrets)."
else
  echo "Kept the current env file."
fi

if [ "$HAVE_CONTAINER" = "0" ]; then
  echo "Restored. Create the container with deploy.sh to start the app on this data."
  echo "Previous state is preserved in $SAFETY"
  exit 0
fi

echo "Starting $CONTAINER…"
if [ "$ENV_RESTORED" = "1" ] && [ -n "$COMPOSE" ]; then
  # A container reads its env file only when it is created, so a restored one
  # needs a recreate, from the compose file that owns the container. On a
  # CasaOS-adopted install that file carries the running image pin. On one
  # CasaOS has not adopted it is the file in src, whose pin a git reset undoes,
  # so the docs say to run deploy.sh <version> before restoring there.
  docker compose -p "$PROJECT" -f "$COMPOSE" up -d >/dev/null 2>&1 || docker start "$CONTAINER" >/dev/null 2>&1 || true
else
  docker start "$CONTAINER" >/dev/null 2>&1 || true
  if [ "$ENV_RESTORED" = "1" ]; then
    echo "NOTE: no compose file owns $CONTAINER, so the restored env file applies only once the container is recreated." >&2
  fi
fi

echo "Waiting for health…"
i=0
while [ "$i" -lt 24 ]; do
  s="$(docker inspect --format '{{.State.Health.Status}}' "$CONTAINER" 2>/dev/null || echo unknown)"
  [ "$s" = "healthy" ] && { echo "Restore complete — app is healthy."; exit 0; }
  i=$((i + 1)); sleep 5
done
echo "WARN: app did not report healthy within 2 minutes — check: docker logs $CONTAINER" >&2
echo "Previous state is preserved in $SAFETY"
exit 1
