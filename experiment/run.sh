#!/usr/bin/env bash
# Usage: ./run.sh settings/<file>.json
# Runs the experiments of one settings file; results are written to results/<settings name>/.
# Afterwards, ownership of the mounted folders is restored (the Neo4j container
# changes the owner of some files).
set -e
cd "$(dirname "$0")"

if [ $# -ne 1 ] || [ ! -f "$1" ]; then
    echo "Usage: $0 settings/<file>.json" >&2
    exit 1
fi
JAR=plugins/pgschema-validation-1.0.0-SNAPSHOT.jar
if [ ! -f "$JAR" ]; then
    echo "Missing $JAR: put the validation plugin there first (see README.md)." >&2
    exit 1
fi
cp "$1" import/experiment_settings.json
export RUN_NAME="$(basename "$1" .json)"   # results go to results/<settings name>/
mkdir -p "results/$RUN_NAME"

trap 'sudo chown -R "${SUDO_USER:-$USER}" .' EXIT
docker compose up --build --abort-on-container-exit
