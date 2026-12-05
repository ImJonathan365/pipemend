#!/usr/bin/env bash
# Five-minute demo against a running `docker compose up` stack, through the public API of docs/06 only.
# It never reads .env and stops before any call when ai-service runs a provider other than mock.
#
# Exit codes: 0 ok, 1 usage, 2 API unreachable or unhealthy, 3 missing dependency, 4 provider is not mock,
# 5 unexpected response, 6 timeout, 7 batch FAILED or REJECTED, 8 count invariant broken.
set -euo pipefail

API="${PIPEMEND_API_URL:-http://localhost:8080}"
AI="${PIPEMEND_AI_URL:-http://localhost:8000}"
TIMEOUT="${DEMO_TIMEOUT_SECONDS:-180}"
ALLOW_REAL_PROVIDER=false
SAMPLES=(clean-1k.csv dirty-1k.csv)

usage() {
    cat <<EOF
Usage: scripts/demo.sh [--allow-real-provider]

Runs clean-1k.csv and dirty-1k.csv through a running PipeMend stack and prints counts, metrics and examples.
Running it again reuses the batches of the first run (409 DUPLICATE_INGESTION).

  --allow-real-provider  run even if ai-service is not on the mock provider (real LLM calls, real cost)

Environment: PIPEMEND_API_URL (default http://localhost:8080), PIPEMEND_AI_URL (default http://localhost:8000),
DEMO_TIMEOUT_SECONDS per batch (default 180).
EOF
}

die() {
    echo "error: $2" >&2
    exit "$1"
}

for arg in "$@"; do
    case "$arg" in
        --allow-real-provider) ALLOW_REAL_PROVIDER=true ;;
        -h | --help)
            usage
            exit 0
            ;;
        *)
            usage >&2
            exit 1
            ;;
    esac
done

for tool in curl jq; do
    command -v "$tool" >/dev/null 2>&1 || die 3 "$tool is required (for example: apt install $tool, brew install $tool)"
done

BODY=""
STATUS=""

# request METHOD URL: sets BODY and STATUS; a connection failure exits 2.
request() {
    local out
    out="$(curl -sS --max-time 10 -X "$1" -w $'\n%{http_code}' "$2" 2>/dev/null)" ||
        die 2 "cannot reach $2; is the stack up? (docker compose up -d)"
    STATUS="${out##*$'\n'}"
    BODY="${out%$'\n'*}"
}

# get URL: BODY of a 200, anything else exits 5.
get() {
    request GET "$1"
    [[ "$STATUS" == 200 ]] || die 5 "GET $1 answered $STATUS"
}

# Values that come from the data are printed without control characters.
JQ_CLEAN='def clean: tostring | gsub("[\u0000-\u001f\u007f]"; "");'

echo "== Health"
request GET "$API/actuator/health"
[[ "$STATUS" == 200 && "$(jq -r '.status' <<<"$BODY")" == UP ]] || die 2 "pipeline-service is not healthy ($STATUS)"
request GET "$AI/health"
[[ "$STATUS" == 200 ]] || die 2 "ai-service is not healthy ($STATUS)"
get "$AI/v1/info"
provider="$(jq -r '.provider' <<<"$BODY")"
echo "pipeline-service UP; ai-service provider: $provider"
if [[ "$provider" != mock && "$ALLOW_REAL_PROVIDER" != true ]]; then
    die 4 "ai-service runs provider '$provider': the demo would make paid LLM calls. Use the mock provider or pass --allow-real-provider."
fi

echo "== Samples"
get "$API/api/v1/ingestions/samples"
for sample in "${SAMPLES[@]}"; do
    jq -e --arg n "$sample" 'any(.[]; .name == $n)' <<<"$BODY" >/dev/null || die 5 "sample $sample is not listed"
done
echo "available: $(jq -r '[.[].name] | join(", ")' <<<"$BODY")"

# Parallel to SAMPLES: no associative arrays, so the bash 3.2 of macOS runs it too.
BATCH_IDS=()
for i in "${!SAMPLES[@]}"; do
    sample="${SAMPLES[$i]}"
    request POST "$API/api/v1/ingestions/samples/$sample"
    case "$STATUS" in
        202) BATCH_IDS[i]="$(jq -r '.batchId' <<<"$BODY")" ;;
        409)
            BATCH_IDS[i]="$(jq -r '.existingBatchId' <<<"$BODY")"
            echo "$sample was already ingested; reusing batch ${BATCH_IDS[$i]}"
            ;;
        *) die 5 "POST samples/$sample answered $STATUS" ;;
    esac
done

for i in "${!SAMPLES[@]}"; do
    sample="${SAMPLES[$i]}"
    id="${BATCH_IDS[$i]}"
    deadline=$((SECONDS + TIMEOUT))
    while :; do
        get "$API/api/v1/ingestions/$id"
        status="$(jq -r '.status' <<<"$BODY")"
        case "$status" in
            COMPLETED) break ;;
            RECEIVED | RUNNING) ;;
            FAILED | REJECTED) die 7 "$sample ended $status: $(jq -r "$JQ_CLEAN"' .failureReason | clean' <<<"$BODY")" ;;
            *) die 5 "$sample has an unexpected status: $status" ;;
        esac
        ((SECONDS < deadline)) || die 6 "$sample did not finish within ${TIMEOUT}s (last status $status)"
        sleep 1
    done
    echo "== $sample (batch $id)"
    jq -r '.counts | "read \(.read): \(.direct) direct, \(.autoCorrected) auto-corrected, \(.quarantined) quarantined"' <<<"$BODY"
    echo "duration: $(jq -r '.durationMs' <<<"$BODY") ms"
    jq -e '.counts | .read == .direct + .autoCorrected + .quarantined' <<<"$BODY" >/dev/null ||
        die 8 "$sample breaks read = direct + autoCorrected + quarantined"
done

dirty="${BATCH_IDS[1]}" # SAMPLES[1] is dirty-1k.csv
echo "== Metrics of dirty-1k.csv"
get "$API/api/v1/metrics/summary?batchId=$dirty"
jq -r '"AI requests: \(.ai.calls) without cache, \(.ai.cacheHits) cache hits, \(.ai.llmCalls) LLM calls",
    "corrections by operation: \(.correctionsByOperation | to_entries | map(select(.value > 0) | "\(.key) \(.value)") | join(", "))",
    "quarantine by reason: \(.quarantineByReason | to_entries | map(select(.value > 0) | "\(.key) \(.value)") | join(", "))"' \
    <<<"$BODY"

echo "== Some corrections"
get "$API/api/v1/corrections?batchId=$dirty&size=3"
jq -r "$JQ_CLEAN"' def shown: if . == null then "null" else "\"\(clean)\"" end;
    .content[] | "row \(.sourceRowNumber) \(.field | clean): \(.operation) \(.originalValue | shown) -> \(.correctedValue | shown)"' \
    <<<"$BODY"

echo "== Some quarantined records"
get "$API/api/v1/quarantine?batchId=$dirty&size=2"
for qid in $(jq -r '.content[].id' <<<"$BODY"); do
    get "$API/api/v1/quarantine/$qid"
    jq -r "$JQ_CLEAN"' "row \(.sourceRowNumber): \(.quarantineReason | clean), severity \(.maxSeverity | clean)\n  \(.summary | clean)"' \
        <<<"$BODY"
done

echo "== Explore"
echo "Pipeline API: $API/swagger-ui.html"
echo "AI service:   $AI/docs"
