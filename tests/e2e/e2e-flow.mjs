import assert from 'node:assert/strict';

const GATEWAY_URL = process.env.GATEWAY_URL || 'http://localhost:9000/api/v1';

async function waitForGatewayReady() {
  for (let attempt = 1; attempt <= 12; attempt++) {
    try {
      const probe = await fetch(`${GATEWAY_URL}/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: 'probe@test.com', password: 'InvalidPassword123!' }),
      });
      if (probe.status !== 503 && probe.status !== 502) {
        console.log(`API Gateway routing ready (status ${probe.status}) on attempt ${attempt}`);
        return;
      }
    } catch {
      // Gateway still warming up
    }
    await new Promise((r) => setTimeout(r, 5000));
  }
  throw new Error('API Gateway did not become ready in time (503)');
}

async function runE2E() {
  console.log(`Starting E2E test suite against ${GATEWAY_URL}...`);
  await waitForGatewayReady();
  const uniqueEmail = `e2e_${Date.now()}@ecodumpradar.com`;

  // Step 1: Register citizen via API Gateway
  const registerRes = await fetch(`${GATEWAY_URL}/auth/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      fullName: 'E2E Automated Tester',
      email: uniqueEmail,
      password: 'Password123!',
      role: 'CITIZEN',
    }),
  });
  assert.equal(registerRes.status, 201, 'Expected 201 Created on user registration');
  const registerBody = await registerRes.json();
  assert.equal(registerBody.success, true);
  const token = registerBody.data.accessToken;
  assert.ok(token, 'JWT accessToken must be returned');

  // Step 2: Submit CRITICAL waste report through Gateway -> Report Command Service
  const reportRes = await fetch(`${GATEWAY_URL}/reports`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${token}`,
    },
    body: JSON.stringify({
      latitude: -0.1807,
      longitude: -78.4678,
      addressReference: 'E2E Sector Norte, Quito',
      description: 'Automated E2E critical waste verification',
      severity: 'CRITICAL',
    }),
  });
  assert.equal(reportRes.status, 201, 'Expected 201 Created on report submission');
  const reportBody = await reportRes.json();
  const createdId = reportBody.data.id;

  // Step 3: Verify report appears in live feed
  const listRes = await fetch(`${GATEWAY_URL}/reports`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  assert.equal(listRes.status, 200, 'Expected 200 OK on report listing');
  const listBody = await listRes.json();
  const found = listBody.data.some((r) => r.id === createdId);
  assert.equal(found, true, 'Created report must be visible in live feed');

  console.log(`E2E suite PASSED! Verified user ${uniqueEmail} and report ${createdId}`);
}

runE2E().catch((err) => {
  console.error('E2E suite FAILED:', err);
  process.exit(1);
});