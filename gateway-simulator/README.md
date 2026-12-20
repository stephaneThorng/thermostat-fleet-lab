# Thermostat gateway simulator

A WireMock server that plays the thermostat gateway for US5: `GET /devices/{serialNumber}/status` answers
`{"status": "ONLINE"}` or `{"status": "OFFLINE"}`. The behavior depends on the last digit of the serial number, so
that every case can be shown on demand:

| Last digit | Answer |
|---|---|
| 0 | `OFFLINE` |
| 8 | `ONLINE`, but after 5 s: beyond the application's read timeout (2 s) |
| 9 | 503 error |
| Any other | `ONLINE`, after 10 to 300 ms |

The same mappings serve the integration tests (`TestcontainersConfiguration`) and the Compose file.

To turn a device offline during a demo, add a stub through the admin API (it wins with priority 0):

```sh
curl -X POST http://localhost:8089/__admin/mappings -H 'Content-Type: application/json' -d '{
  "priority": 0,
  "request": { "method": "GET", "urlPath": "/devices/VT-00001234/status" },
  "response": { "status": 200, "jsonBody": { "status": "OFFLINE" } }
}'
```

`curl -X POST http://localhost:8089/__admin/mappings/reset` brings back the mappings of this folder.
