import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.GATEWAY_URL || 'http://localhost:9000/api/v1';

export const options = {
  stages: [
    { duration: '10s', target: 10 }, // Ramp up to 10 virtual users
    { duration: '20s', target: 25 }, // Sustained load of 25 concurrent users
    { duration: '10s', target: 0 },  // Ramp down
  ],
  thresholds: {
    http_req_duration: ['p(95)<800'], // 95% of requests must complete under 800ms
    http_req_failed: ['rate<0.01'],   // Less than 1% error rate
  },
};

export function setup() {
  const email = `k6_load_${Date.now()}@ecodumpradar.com`;
  const res = http.post(
    `${BASE_URL}/auth/register`,
    JSON.stringify({
      fullName: 'k6 Load Tester',
      email: email,
      password: 'Password123!',
      role: 'CITIZEN',
    }),
    { headers: { 'Content-Type': 'application/json' } }
  );

  const body = JSON.parse(res.body);
  return { token: body.data.accessToken };
}

export default function (data) {
  const headers = {
    'Content-Type': 'application/json',
    Authorization: `Bearer ${data.token}`,
  };

  // 1. Submit waste report
  const createRes = http.post(
    `${BASE_URL}/reports`,
    JSON.stringify({
      latitude: -0.1807,
      longitude: -78.4678,
      addressReference: 'Av. 6 de Diciembre, Quito',
      description: 'Load test waste accumulation report',
      severity: 'MEDIUM',
    }),
    { headers }
  );

  check(createRes, {
    'report created (201)': (r) => r.status === 201,
  });

  // 2. Query live reports feed
  const listRes = http.get(`${BASE_URL}/reports`, { headers });

  check(listRes, {
    'reports fetched (200)': (r) => r.status === 200,
  });

  sleep(1);
}