import { createSignal, For, Show } from 'solid-js';
import { Star } from 'lucide-solid';
import { api } from '@/api';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input, Label } from '@/components/ui/input';
import { Alert, AlertDescription } from '@/components/ui/misc';

// Demo accounts seeded by the backend (fictional businesses).
const DEMO_ACCOUNTS = [
  ["Bob's Dental House", 'bob@bobsdental.demo'],
  ['Bright Smile Orthodontics', 'admin@brightsmile.demo'],
  ['Sunrise Family Clinic', 'office@sunriseclinic.demo'],
  ['Green Leaf Bistro', 'hello@greenleafbistro.demo'],
  ['Cozy Corner Bakery', 'orders@cozycorner.demo'],
  ['Pawsome Pet Care', 'care@pawsomepets.demo'],
  ['Urban Fit Gym', 'team@urbanfit.demo'],
  ['Sparkle Auto Spa', 'service@sparkleauto.demo'],
  ['Summit Law Partners', 'contact@summitlaw.demo'],
  ['Harbor View Hotel', 'frontdesk@harborview.demo'],
];

export default function Login(props) {
  const [email, setEmail] = createSignal('');
  const [password, setPassword] = createSignal('');
  const [error, setError] = createSignal('');
  const [busy, setBusy] = createSignal(false);

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      props.onLogin(await api.login(email(), password()));
    } catch (err) {
      setError(err.message || 'Login failed');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div class="grid min-h-screen place-items-center p-4">
      <Card class="w-full max-w-md">
        <CardHeader>
          <CardTitle class="text-primary flex items-center gap-2 text-xl"><Star class="size-5 fill-current" /> ReviewPulse</CardTitle>
          <CardDescription>Sign in to see what customers say about your business.</CardDescription>
        </CardHeader>
        <CardContent>
          <form class="flex flex-col gap-4" onSubmit={submit}>
            <Label>Email<Input type="email" value={email()} onInput={(e) => setEmail(e.currentTarget.value)} required /></Label>
            <Label>Password<Input type="password" value={password()} onInput={(e) => setPassword(e.currentTarget.value)} required /></Label>
            <Show when={error()}>
              <Alert variant="destructive" class="login-error"><AlertDescription class="text-destructive">{error()}</AlertDescription></Alert>
            </Show>
            <Button type="submit" class="w-full" disabled={busy()}>{busy() ? 'Signing in…' : 'Sign in'}</Button>

            <details class="demo text-sm">
              <summary class="text-muted-foreground cursor-pointer">Demo accounts (password: demo123)</summary>
              <ul class="mt-3 grid gap-1">
                <For each={DEMO_ACCOUNTS}>
                  {([name, mail]) => (
                    <li class="flex flex-wrap items-center justify-between gap-2">
                      <Button variant="link" size="sm" class="h-auto px-0" onClick={() => { setEmail(mail); setPassword('demo123'); }}>{name}</Button>
                      <span class="text-muted-foreground text-xs">{mail}</span>
                    </li>
                  )}
                </For>
              </ul>
            </details>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}
