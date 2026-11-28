// Multi-label: "POSITIVE" / "NEGATIVE" filters include reviews that are on both sides.
export const SENTIMENTS = [
  { key: 'POSITIVE', label: 'Positive', filterLabel: 'Positive (incl. both)', variant: 'positive', bar: 'bg-positive', field: 'positive', hint: 'Reviews with any praise (includes both sides)' },
  { key: 'NEGATIVE', label: 'Negative', filterLabel: 'Negative (incl. both)', variant: 'negative', bar: 'bg-negative', field: 'negative', hint: 'Reviews with any complaint (includes both sides)' },
  { key: 'MIXED', label: 'Both sides', filterLabel: 'Both sides', variant: 'mixed', bar: 'bg-mixed', field: 'both', hint: 'Praise and a complaint in the same review' },
  { key: 'NEUTRAL', label: 'Neutral', filterLabel: 'Neutral', variant: 'neutral', bar: 'bg-neutral', field: 'neutral', hint: 'Neither praise nor complaint' },
];
export const sentimentVariant = (s) => SENTIMENTS.find((x) => x.key === s)?.variant ?? 'neutral';
export const sentimentLabel = (s) => (s === 'MIXED' ? 'positive + negative' : (s || '').toLowerCase());
export const TOPICS = [
  ['STAFF', 'Staff'], ['WAIT_TIME', 'Wait time'], ['PRICE', 'Price & value'], ['BILLING', 'Billing'],
  ['CLEANLINESS', 'Cleanliness'], ['QUALITY', 'Service quality'], ['COMMUNICATION', 'Communication'],
  ['FACILITY', 'Facility'],
];
