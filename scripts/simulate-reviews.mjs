#!/usr/bin/env node
/**
 * Posts realistic reviews to one account at an interval to demo realtime sentiment analysis.
 * Usage: node scripts/simulate-reviews.mjs [email] [count] [intervalSeconds]
 *   e.g. node scripts/simulate-reviews.mjs bob@bobsdental.demo 10 15
 * Open the dashboard for the same account to watch updates arrive live.
 */
const [email = 'bob@bobsdental.demo', count = '10', interval = '15'] = process.argv.slice(2);
const BASE = process.env.API_BASE || 'http://localhost:8080';
const PASSWORD = process.env.DEMO_PASSWORD || 'demo123';

// Includes mixed reviews and star/text mismatches, which rating-only sentiment gets wrong.
const SAMPLES = [
  [5, 'Wonderful team', 'Everyone was friendly, the place was spotless and I was seen right on time.'],
  [4, 'Good but pricey', 'Really happy with the result, though the price was higher than I expected.'],
  [2, 'Long wait', 'Waited almost an hour and nobody explained the delay. The staff seemed overwhelmed.'],
  [1, 'Billing nightmare', 'They charged my card twice and it took four phone calls to get a refund.'],
  [4, 'Great service, rude receptionist', 'The service itself was excellent, but the receptionist was rude and dismissive.'],
  [5, 'Oops', 'Clicked five stars by accident. Honestly the worst experience, dirty and slow.'],
  [3, 'It was fine', 'Nothing special. Did the job, parking was a bit of a hassle.'],
  [1, 'Great people, terrible system', 'Lovely staff but the online booking lost my appointment twice and I wasted a trip.'],
  [5, 'Above and beyond', 'They followed up the next day to check on me. Clear explanations and fair prices.'],
  [2, 'Not what I expected', 'The quality was poor for the money, though the manager tried to make it right.'],
];
const NAMES = ['Alex R.', 'Sam K.', 'Jordan P.', 'Taylor M.', 'Casey L.', 'Morgan D.', 'Riley S.', 'Jamie T.'];

const login = await fetch(`${BASE}/api/auth/login`, {
  method: 'POST', headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ email, password: PASSWORD }),
});
if (!login.ok) { console.error('Login failed', login.status); process.exit(1); }
const { token, account } = await login.json();
console.log(`Posting ${count} reviews to ${account.businessName} every ${interval}s`);

for (let i = 0; i < Number(count); i++) {
  const [rating, title, content] = SAMPLES[Math.floor(Math.random() * SAMPLES.length)];
  const res = await fetch(`${BASE}/api/reviews`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
    body: JSON.stringify({ authorName: NAMES[i % NAMES.length], rating, title, content, source: 'Google' }),
  });
  const r = await res.json();
  console.log(`#${i + 1} ${rating}★ "${title}" -> review ${r.id} (${r.analysis?.status})`);
  if (i < Number(count) - 1) await new Promise((ok) => setTimeout(ok, Number(interval) * 1000));
}
