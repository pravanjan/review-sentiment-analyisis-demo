import { createSignal, Show } from 'solid-js';
import { api } from '@/api';
import { Card, CardAction, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Progress } from '@/components/ui/progress';
import { ConfirmDialog } from '@/components/ui/alert-dialog';
import { cn } from '@/lib/utils';

export default function AnalysisPanel(props) {
  const [busy, setBusy] = createSignal(false);
  const [msg, setMsg] = createSignal('');
  const [confirmOff, setConfirmOff] = createSignal(false);
  const [confirmAll, setConfirmAll] = createSignal(false);
  const p = () => props.progress;
  const pctDone = () => (p().total ? Math.round((p().done / p().total) * 100) : 0);
  const working = () => p().pending > 0;

  const run = async (mode) => {
    setBusy(true);
    setMsg('');
    try {
      const r = await api.runAnalysis(mode);
      setMsg(r.queued ? `Queued ${r.queued} reviews` : 'Everything is already analysed');
      props.onChange?.();
    } catch (e) {
      setMsg(e.message);
    } finally {
      setBusy(false);
    }
  };

  const disable = async () => {
    setBusy(true);
    try {
      await api.disableSentiment();
      props.onDisabled?.();
    } catch (e) {
      setMsg(e.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Card class="analysis-panel">
      <CardHeader>
        <CardTitle class="flex items-center gap-2">Sentiment analysis <Badge variant="ai">{p().model}</Badge></CardTitle>
        <CardDescription class="analysis-status">
          {p().done} analysed · {p().pending} pending · {p().failed} failed
          <Show when={p().notStarted > 0}> · {p().notStarted} not started</Show>
        </CardDescription>
        <CardAction class="col-start-1 row-start-3 flex flex-wrap gap-2 justify-self-start pt-2 sm:col-start-2 sm:row-start-1 sm:justify-self-end sm:pt-0">
          <Button variant="ghost" size="sm" class="text-destructive hover:text-destructive" onClick={() => setConfirmOff(true)} disabled={busy()}>Turn off</Button>
          <Button variant="outline" size="sm" onClick={() => run('MISSING')} disabled={busy() || (p().notStarted === 0 && p().failed === 0)}>Analyse remaining</Button>
          <Button variant="outline" size="sm" onClick={() => setConfirmAll(true)} disabled={busy() || working()}>Re-analyse all</Button>
        </CardAction>
      </CardHeader>
      <CardContent>
        <Progress value={pctDone()} indicatorClass={cn(working() && 'animate-pulse')} />
        <Show when={msg()}><p class="text-muted-foreground mt-2 text-xs">{msg()}</p></Show>
      </CardContent>

      <ConfirmDialog open={confirmOff()} onOpenChange={setConfirmOff} destructive
        title="Turn off sentiment analysis?"
        description="Sentiment will be hidden and new reviews will not be analysed. Existing results are kept if you turn it back on."
        confirmLabel="Turn off" onConfirm={disable} />
      <ConfirmDialog open={confirmAll()} onOpenChange={setConfirmAll}
        title={`Re-analyse all ${p().total} reviews?`}
        description={`Every review is analysed again with ${p().model}. Existing results are replaced as new ones arrive.`}
        confirmLabel="Re-analyse all" onConfirm={() => run('ALL')} />
    </Card>
  );
}
