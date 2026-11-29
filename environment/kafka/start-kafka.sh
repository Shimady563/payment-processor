set -Eeuo pipefail

TOPICS_FILE="/config/topics.txt"
BOOTSTRAP_SERVER="localhost:9092"
STARTUP_TIMEOUT=120

echo "Starting Kafka..."

/etc/confluent/docker/run &
KAFKA_PID=$!

cleanup() {
    echo "Stopping Kafka..."
    kill -TERM "$KAFKA_PID" 2>/dev/null || true
    wait "$KAFKA_PID" || true
}

trap cleanup TERM INT

# Check that the topic configuration file exists.
if [[ ! -f "$TOPICS_FILE" ]]; then
    echo "ERROR: Topics file not found: $TOPICS_FILE"
    exit 1
fi

echo "Topics file contents:"
cat -A "$TOPICS_FILE"

# Wait for Kafka to become ready.
echo "Waiting for Kafka to become ready..."

ready=false
for ((i = 1; i <= STARTUP_TIMEOUT / 2; i++)); do
    if ! kill -0 "$KAFKA_PID" 2>/dev/null; then
        echo "ERROR: Kafka process exited unexpectedly."
        wait "$KAFKA_PID" || true
        exit 1
    fi

    if kafka-broker-api-versions \
        --bootstrap-server "$BOOTSTRAP_SERVER" \
        >/dev/null 2>&1; then
        ready=true
        break
    fi

    sleep 2
done

if [[ "$ready" != "true" ]]; then
    echo "ERROR: Kafka did not become ready within ${STARTUP_TIMEOUT}s."
    exit 1
fi

echo "Kafka is ready. Creating topics..."

line_number=0

while IFS='|' read -r topic partitions replication_factor <&3 || [[ -n "${topic:-}" ]]; do
    ((line_number += 1))

    # Remove Windows carriage returns.
    topic="${topic//$'\r'/}"
    partitions="${partitions//$'\r'/}"
    replication_factor="${replication_factor//$'\r'/}"

    # Trim whitespace.
    topic="${topic#"${topic%%[![:space:]]*}"}"
    topic="${topic%"${topic##*[![:space:]]}"}"

    # Skip empty lines and comments.
    [[ -z "$topic" ]] && continue
    [[ "$topic" == \#* ]] && continue

    partitions="${partitions//[[:space:]]/}"
    replication_factor="${replication_factor//[[:space:]]/}"

    # Validate the definition.
    if [[ -z "$partitions" || -z "$replication_factor" ]]; then
        echo "ERROR: Invalid definition at line $line_number: $topic"
        exit 1
    fi

    if ! [[ "$partitions" =~ ^[1-9][0-9]*$ ]]; then
        echo "ERROR: Invalid partition count at line $line_number: $partitions"
        exit 1
    fi

    if ! [[ "$replication_factor" =~ ^[1-9][0-9]*$ ]]; then
        echo "ERROR: Invalid replication factor at line $line_number: $replication_factor"
        exit 1
    fi

    kafka-topics \
        --bootstrap-server "$BOOTSTRAP_SERVER" \
        --create \
        --if-not-exists \
        --topic "$topic" \
        --partitions "$partitions" \
        --replication-factor "$replication_factor" \
        </dev/null

done 3< "$TOPICS_FILE"

echo "Topic initialization completed."

# Keep the container alive while Kafka is running.
wait "$KAFKA_PID"
