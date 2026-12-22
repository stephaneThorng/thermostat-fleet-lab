// Traffic through HAProxy for a given time, as customers and technicians would make it: setpoint changes (some refused
// by the debounce, by an offline thermostat, or out of range), reads, new installations, a few cancellations.
// k6 (https://grafana.com/docs/k6/) runs it in a container: docker compose run --rm load (see compose.yaml).
//
//   DURATION  how long to send traffic (k6 duration: 30s, 5m, 1h)         default 2m
//   RATE      actions started per second, whatever the response time      default 10
//   DEVICES   thermostats installed before the traffic, then reused       default 100
//             (one command per 30 s each: fewer thermostats, more debounce refusals)
//   BASE_URL  where to send it                                            default http://haproxy:8080
//
// Each virtual user keeps its cookies: its actions share one lab_session, as a browser's would (session.id in Kibana).
// The run fails (exit code 99) when a threshold below is crossed: more than 1 % of unexpected answers, or a p95 too high.
import http from 'k6/http';
import { check, fail, sleep } from 'k6';
import { Counter } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://haproxy:8080';
const DURATION = __ENV.DURATION || '2m';
const RATE = Number(__ENV.RATE || 10);
const DEVICES = Number(__ENV.DEVICES || 100);

const JSON_HEADERS = { 'Content-Type': 'application/json' };

// What became of the setpoint commands: refusals are expected answers, counted apart from failures.
const setpointAccepted = new Counter('setpoint_accepted');
const setpointRefusedTooSoon = new Counter('setpoint_refused_too_soon');
const setpointRefusedOffline = new Counter('setpoint_refused_offline');
const setpointRefusedOutOfRange = new Counter('setpoint_refused_out_of_range');

export const options = {
  setupTimeout: '3m',
  scenarios: {
    traffic: {
      // A steady flow of actions: when the application slows down, k6 starts more users instead of sending less.
      executor: 'constant-arrival-rate',
      rate: RATE,
      timeUnit: '1s',
      duration: DURATION,
      preAllocatedVUs: Math.max(10, RATE * 2),
      maxVUs: Math.max(50, RATE * 20),
      exec: 'act',
    },
  },
  thresholds: {
    // Unexpected answers only (5xx, 404...): refusals and validation errors are expected for the requests that ask
    // for them (see the responseCallback of each request).
    http_req_failed: ['rate<0.01'],
    'http_req_duration{expected_response:true}': ['p(95)<300'],
    'http_req_duration{name:PUT /devices/{id}/setpoint}': ['p(95)<300'],
    'http_req_duration{name:GET /customers/{id}/devices}': ['p(95)<300'],
    'http_req_duration{name:POST /installations}': ['p(95)<300'],
  },
};

// Installs the thermostats the traffic will use, and waits until Fleet has created them (outbox, then RabbitMQ).
export function setup() {
  const devices = [];
  for (let i = 0; i < DEVICES; i++) {
    // About one in ten ends in 0: the simulated gateway reports it offline, so the status synchronization marks it
    // offline within a minute and its commands are refused.
    const lastDigit = i % 10 === 0 ? 0 : 1 + (i % 7);
    devices.push(installDevice(lastDigit));
  }
  for (const device of devices) {
    device.id = waitForDevice(device.serialNumber);
  }
  return { devices };
}

export function act(data) {
  const roll = Math.random();
  if (roll < 0.5) {
    changeSetpoint(pick(data.devices), randomSetpoint());
  } else if (roll < 0.55) {
    changeSetpoint(pick(data.devices), 35);
  } else if (roll < 0.8) {
    read(pick(data.devices));
  } else if (roll < 0.95) {
    installDevice(1 + Math.floor(Math.random() * 7));
  } else {
    scheduleThenCancel();
  }
}

function changeSetpoint(device, setpoint) {
  const response = http.put(`${BASE_URL}/devices/${device.id}/setpoint`, JSON.stringify({ setpoint }), {
    headers: JSON_HEADERS,
    tags: { name: 'PUT /devices/{id}/setpoint' },
    responseCallback: http.expectedStatuses(204, 400, 409, 429),
  });
  if (response.status === 204) {
    setpointAccepted.add(1);
  } else if (response.status === 429) {
    setpointRefusedTooSoon.add(1);
  } else if (response.status === 409) {
    setpointRefusedOffline.add(1);
  } else if (response.status === 400) {
    setpointRefusedOutOfRange.add(1);
  }
}

function read(device) {
  if (Math.random() < 0.5) {
    http.get(`${BASE_URL}/devices/${device.id}`, { tags: { name: 'GET /devices/{id}' } });
  } else {
    http.get(`${BASE_URL}/customers/${device.customerId}/devices`, { tags: { name: 'GET /customers/{id}/devices' } });
  }
}

function installDevice(lastDigit) {
  const customerId = crypto.randomUUID();
  const serialNumber = randomSerialNumber(lastDigit);
  const installationId = schedule(customerId, serialNumber);
  const completed = http.post(`${BASE_URL}/installations/${installationId}/complete`, null, {
    tags: { name: 'POST /installations/{id}/complete' },
  });
  check(completed, { 'installation completed': (r) => r.status === 204 });
  return { customerId, serialNumber };
}

function scheduleThenCancel() {
  const installationId = schedule(crypto.randomUUID(), randomSerialNumber(1));
  const cancelled = http.post(`${BASE_URL}/installations/${installationId}/cancel`, null, {
    tags: { name: 'POST /installations/{id}/cancel' },
  });
  check(cancelled, { 'installation cancelled': (r) => r.status === 204 });
}

function schedule(customerId, serialNumber) {
  const response = http.post(
    `${BASE_URL}/installations`,
    JSON.stringify({
      customerId,
      street: '12 rue des Lilas',
      postalCode: '75011',
      city: 'Paris',
      serialNumber,
      scheduledAt: new Date(Date.now() + 86_400_000).toISOString(),
    }),
    { headers: JSON_HEADERS, tags: { name: 'POST /installations' } },
  );
  if (!check(response, { 'installation scheduled': (r) => r.status === 201 })) {
    fail(`scheduling failed: ${response.status} ${response.body}`);
  }
  return response.json('id');
}

function waitForDevice(serialNumber) {
  for (let attempt = 0; attempt < 60; attempt++) {
    const response = http.get(`${BASE_URL}/devices/by-serial-number/${serialNumber}`, {
      tags: { name: 'GET /devices/by-serial-number/{serialNumber}' },
      responseCallback: http.expectedStatuses(200, 404),
    });
    if (response.status === 200) {
      return response.json('id');
    }
    sleep(1);
  }
  fail(`device ${serialNumber} not created after 60 s: is the outbox relay or RabbitMQ down?`);
}

// VT- and 8 digits; the last one tells the simulated gateway how to answer (0 offline, 8 slow, 9 error).
function randomSerialNumber(lastDigit) {
  const digits = String(Math.floor(Math.random() * 1e7)).padStart(7, '0');
  return `VT-${digits}${lastDigit}`;
}

function randomSetpoint() {
  return 15 + Math.floor(Math.random() * 21) / 2;
}

function pick(items) {
  return items[Math.floor(Math.random() * items.length)];
}
