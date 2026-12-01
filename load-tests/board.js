import http from 'k6/http';
import { check, sleep } from 'k6';

// Supply a short-lived access token for a dedicated test user; never commit it.
const base = (__ENV.BASE_URL || 'http://localhost:8080').replace(/\/$/, '');
const token = __ENV.ACCESS_TOKEN;
if (!token) throw new Error('ACCESS_TOKEN is required');

export const options = {
  vus: 5,
  duration: '30s',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<1000'],
    checks: ['rate>0.99'],
  },
};

export default function () {
  const response = http.get(`${base}/api/applications`, {
    headers: { Authorization: `Bearer ${token}` },
    tags: { name: 'board_applications' },
  });
  check(response, { 'board returns 200': (r) => r.status === 200 });
  sleep(1);
}
