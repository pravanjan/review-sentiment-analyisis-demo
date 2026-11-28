import { createSignal, Show } from 'solid-js';
import { Sparkles } from 'lucide-solid';
import { api } from '@/api';
import { Card, CardContent } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Alert, AlertDescription } from '@/components/ui/misc';

/** Shown when the customer has not opted in. One click analyses every review, then realtime takes over. */
export default function SentimentOptIn(props) {
  const [busy, setBusy] = createSignal(false);
  const [error, setError] = createSignal('');
  const minutes = () => Math.max(1, Math.round((props.totalReviews * 6) / 60));

  const enable = async () => {
    setBusy(true);
    setError('');
    try {
      props.onEnabled?.(await api.enableSentiment());
    } catch (e) {
      setError(e.message);
      setBusy(false);
    }
  };

  return (
    <Card class="optin border-primary/30 bg-accent/40 border-dashed">
      <CardContent class="flex flex-col gap-4 md:flex-row md:items-center md:justify-between">
        <div class="max-w-2xl space-y-2">
          <h3 class="flex items-center gap-2 font-semibold">Sentiment analysis is off <Badge variant="ai">AI</Badge></h3>
          <p class="text-muted-foreground text-sm leading-relaxed">
            Turn it on to analyse all {props.totalReviews} reviews with the local model (about {minutes()} min).
            After that, every new review is analysed automatically within seconds. You'll see positive / negative
            breakdowns, the topics customers talk about, a weekly trend and an AI review summary.
          </p>
          <p class="text-muted-foreground text-xs">Runs on a local model — review text never leaves your server. You can turn it off any time.</p>
          <Show when={error()}><Alert variant="destructive"><AlertDescription class="text-destructive">{error()}</AlertDescription></Alert></Show>
        </div>
        <Button size="lg" onClick={enable} disabled={busy()}>
          <Sparkles /> {busy() ? 'Starting…' : 'Analyse sentiment for all reviews'}
        </Button>
      </CardContent>
    </Card>
  );
}
