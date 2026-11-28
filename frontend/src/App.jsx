import { createSignal, Show } from 'solid-js';
import { api, session } from './api';
import Login from './pages/Login';
import Dashboard from './pages/Dashboard';
import PublicReviewPage from './pages/PublicReviewPage';

export default function App() {
  const [account, setAccount] = createSignal(session.token ? session.account : null);

  const onLogin = ({ token, account }) => {
    session.save(token, account);
    setAccount(account);
  };

  const onLogout = async () => {
    await api.logout();
    session.clear();
    setAccount(null);
  };

  // Public review page: /r/{slug} — no login.
  const publicSlug = window.location.pathname.match(/^\/r\/([a-z0-9-]+)\/?$/)?.[1];
  if (publicSlug) return <PublicReviewPage slug={publicSlug} />;

  return (
    <Show when={account()} fallback={<Login onLogin={onLogin} />}>
      <Dashboard account={account()} onLogout={onLogout} />
    </Show>
  );
}
