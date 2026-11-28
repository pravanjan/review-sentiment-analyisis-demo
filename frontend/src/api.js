const TOKEN_KEY = 'rp_token';
const ACCOUNT_KEY = 'rp_account';

export const session = {
  get token() { return localStorage.getItem(TOKEN_KEY); },
  get account() {
    try { return JSON.parse(localStorage.getItem(ACCOUNT_KEY)); } catch { return null; }
  },
  save(token, account) {
    localStorage.setItem(TOKEN_KEY, token);
    localStorage.setItem(ACCOUNT_KEY, JSON.stringify(account));
  },
  clear() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(ACCOUNT_KEY);
  },
};

export class UnauthorizedError extends Error {}

async function request(path, options = {}) {
  const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
  if (session.token) headers.Authorization = `Bearer ${session.token}`;
  const res = await fetch(path, { ...options, headers });
  if (res.status === 401) {
    throw new UnauthorizedError(path === '/api/auth/login' ? 'Invalid email or password' : 'Session expired');
  }
  if (!res.ok) {
    const body = await res.json().catch(() => ({}));
    throw new Error(body.message || body.error || `Request failed (${res.status})`);
  }
  const text = await res.text();
  return text ? JSON.parse(text) : null;
}

/** Public review page API: no login, never sends the owner's token. */
async function publicRequest(path, options = {}) {
  const res = await fetch(path, { ...options, headers: { 'Content-Type': 'application/json' } });
  if (!res.ok) {
    const body = await res.json().catch(() => ({}));
    const err = new Error(body.message || body.error || `Request failed (${res.status})`);
    err.status = res.status;
    throw err;
  }
  return res.json();
}

export const publicApi = (slug) => {
  const base = `/api/public/${encodeURIComponent(slug)}`;
  return {
    business: () => publicRequest(base),
    reviews: ({ sentiment, topic, rating, page = 0, size = 10 } = {}) => {
      const q = new URLSearchParams({ page, size });
      if (sentiment) q.set('sentiment', sentiment);
      if (topic) q.set('topic', topic);
      if (rating) q.set('rating', rating);
      return publicRequest(`${base}/reviews?${q}`);
    },
    review: (id) => publicRequest(`${base}/reviews/${id}`),
    submit: (review) => publicRequest(`${base}/reviews`, { method: 'POST', body: JSON.stringify(review) }),
  };
};

export const publicReviewUrl = (slug) => `${window.location.origin}/r/${slug}`;

export const api = {
  login: (email, password) =>
    request('/api/auth/login', { method: 'POST', body: JSON.stringify({ email, password }) }),
  logout: () => request('/api/auth/logout', { method: 'POST' }).catch(() => {}),
  summary: () => request('/api/reviews/summary'),
  topics: () => request('/api/reviews/topics'),
  trend: (weeks = 12) => request(`/api/reviews/trend?weeks=${weeks}`),
  reviews: ({ rating, sentiment, topic, page = 0, size = 10, sort = 'newest' }) => {
    const q = new URLSearchParams({ page, size, sort });
    if (rating) q.set('rating', rating);
    if (sentiment) q.set('sentiment', sentiment);
    if (topic) q.set('topic', topic);
    return request(`/api/reviews?${q}`);
  },
  createReview: (review) => request('/api/reviews', { method: 'POST', body: JSON.stringify(review) }),
  me: () => request('/api/me'),
  insights: () => request('/api/reviews/insights'),
  refreshInsights: () => request('/api/reviews/insights/refresh', { method: 'POST' }),
  enableSentiment: () => request('/api/analysis/enable', { method: 'POST' }),
  disableSentiment: () => request('/api/analysis/disable', { method: 'POST' }),
  analysisStatus: () => request('/api/analysis/status'),
  runAnalysis: (mode = 'MISSING') => request(`/api/analysis/run?mode=${mode}`, { method: 'POST' }),
  /** Server-Sent Events stream for the logged-in account. EventSource auto-reconnects. */
  events: () => new EventSource(`/api/events?token=${encodeURIComponent(session.token)}`),
};
