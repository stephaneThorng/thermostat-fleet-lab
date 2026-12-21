#!/bin/sh
# Runs once Kibana is up: creates the data view, the saved searches, the dashboard and the alert rule from the files of
# monitoring/elk/kibana, the same way at every start (each object has a fixed id and is overwritten).
set -eu
KIBANA=http://kibana:5601
until curl -s -u "elastic:$ELASTIC_PASSWORD" "$KIBANA/api/status" | grep -q '"level":"available"'; do
  sleep 3
done

send() { # method, path, file
  code=$(curl -s -o /tmp/answer -w '%{http_code}' -u "elastic:$ELASTIC_PASSWORD" -H 'kbn-xsrf: true' \
    -H 'Content-Type: application/json' -X "$1" "$KIBANA$2" --data-binary "@/setup/kibana/$3")
  echo "$1 $2 -> $code"
  case "$code" in 2*) ;; *) cat /tmp/answer; echo; exit 1 ;; esac
}

send POST /api/data_views/data_view data-view.json
send POST /api/data_views/data_view infrastructure-data-view.json
send POST '/api/saved_objects/search/device-history?overwrite=true' device-history.search.json
send POST '/api/saved_objects/search/errors-and-warnings?overwrite=true' errors-and-warnings.search.json
send POST '/api/saved_objects/lens/errors-by-context?overwrite=true' errors-by-context.lens.json
send POST '/api/saved_objects/dashboard/errors-by-context?overwrite=true' errors.dashboard.json
# A rule cannot be overwritten: deleted first (404 the first time), then created.
curl -s -o /dev/null -u "elastic:$ELASTIC_PASSWORD" -H 'kbn-xsrf: true' -X DELETE "$KIBANA/api/alerting/rule/lab-errors-burst"
send POST /api/alerting/rule/lab-errors-burst errors-burst.rule.json
echo "Kibana objects ready"
