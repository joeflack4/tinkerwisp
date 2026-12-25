#!/usr/bin/env bash
# One-time Google Cloud setup for the relay. Safe to run again: it only adds what is missing.
# Creates: a service account, three secrets, a Firestore database. Prints names, never values.
#   PROJECT_ID=... REGION=us-central1 DEPLOYER_SA=... bash scripts/setup-relay-gcp.sh
# The model token is read from standard input if HF_TOKEN_STDIN=1, else from the saved Hugging Face login.
set -euo pipefail
: "${PROJECT_ID:?}" "${DEPLOYER_SA:?}"
REGION="${REGION:-us-central1}"
SA_NAME=tinkerwisp-relay
SA="$SA_NAME@$PROJECT_ID.iam.gserviceaccount.com"
DB=tinkerwisp
g() { gcloud --project "$PROJECT_ID" --quiet "$@"; }

g iam service-accounts describe "$SA" >/dev/null 2>&1 || g iam service-accounts create "$SA_NAME" --display-name "Tinkerwisp relay (runtime)"
# The deploy workflow starts the service as this account.
g iam service-accounts add-iam-policy-binding "$SA" --member "serviceAccount:$DEPLOYER_SA" --role roles/iam.serviceAccountUser >/dev/null

secret() { # name, then the value on standard input. An existing secret is left alone.
  if g secrets describe "$1" >/dev/null 2>&1; then echo "secret $1: already there"; cat >/dev/null; return; fi
  g secrets create "$1" --replication-policy automatic --data-file=- >/dev/null
  echo "secret $1: created"
}
grant() { g secrets add-iam-policy-binding "$1" --member "serviceAccount:$SA" --role roles/secretmanager.secretAccessor >/dev/null; }

openssl rand -hex 32 | tr -d '\n' | secret tinkerwisp-relay-signing-key
openssl rand -hex 32 | tr -d '\n' | secret tinkerwisp-relay-hash-key
if [ "${HF_TOKEN_STDIN:-}" = 1 ]; then tr -d '\r\n' | secret tinkerwisp-relay-hf-token
else tr -d '\r\n' < "${HF_HOME:-$HOME/.cache/huggingface}/token" | secret tinkerwisp-relay-hf-token; fi
for s in tinkerwisp-relay-signing-key tinkerwisp-relay-hash-key tinkerwisp-relay-hf-token; do grant "$s"; done

g services enable firestore.googleapis.com >/dev/null
g firestore databases describe --database "$DB" >/dev/null 2>&1 || g firestore databases create --database "$DB" --location "$REGION" --type firestore-native >/dev/null
# Only this database, not every one in the project.
g projects add-iam-policy-binding "$PROJECT_ID" --member "serviceAccount:$SA" --role roles/datastore.user \
  --condition "expression=resource.name.startsWith('projects/$PROJECT_ID/databases/$DB'),title=tinkerwisp-db-only" >/dev/null

echo "Done: service account $SA, database $DB in $REGION."
