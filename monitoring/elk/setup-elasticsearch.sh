#!/bin/sh
# Runs once, before Kibana: gives the built-in kibana_system user the password Kibana connects with.
set -eu
until curl -sf -u "elastic:$ELASTIC_PASSWORD" 'http://elasticsearch:9200/_cluster/health?wait_for_status=yellow&timeout=1s' >/dev/null; do
  sleep 2
done
curl -sf -u "elastic:$ELASTIC_PASSWORD" -X POST http://elasticsearch:9200/_security/user/kibana_system/_password \
  -H 'Content-Type: application/json' -d "{\"password\":\"$KIBANA_SYSTEM_PASSWORD\"}"
echo "kibana_system password set"
