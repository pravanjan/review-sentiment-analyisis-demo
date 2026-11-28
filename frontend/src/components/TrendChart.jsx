import { For, Show } from 'solid-js';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { cn } from '@/lib/utils';

const fmt = (iso) => new Date(iso + 'T00:00:00').toLocaleDateString(undefined, { month: 'short', day: 'numeric' });

/** Diverging weekly chart: praise above the line, complaints below; both-sides reviews in both bars. */
export default function TrendChart(props) {
  const max = () => Math.max(1, ...props.points.flatMap((p) => [p.positive, p.negative]));
  const h = (n) => `${(n / max()) * 100}%`;
  const last = () => props.points.at(-1);
  return (
    <Card>
      <CardHeader>
        <CardTitle class="flex items-center gap-2">Sentiment trend <Badge variant="ai">AI</Badge></CardTitle>
        <CardDescription>Per week: praise above the line, complaints below. Mixed reviews count on both sides.</CardDescription>
      </CardHeader>
      <CardContent>
        <div class="trend flex h-48 items-stretch gap-1.5">
          <For each={props.points}>
            {(p) => (
              <div class="flex min-w-0 flex-1 flex-col items-center"
                title={`Week of ${fmt(p.weekStart)}: ${p.analysed} analysed · ${p.positive} with praise · ${p.negative} with complaints · ${p.both} both · ${p.neutral} neutral${p.averageScore != null ? ` · score ${p.averageScore}` : ''}`}>
                <div class="flex w-full flex-1 items-end justify-center">
                  <span class="bg-positive relative block w-full max-w-6 rounded-t transition-[height] duration-500" style={{ height: h(p.positive) }}>
                    <span class="bg-mixed absolute inset-x-0 bottom-0" style={{ height: p.positive ? `${(p.both / p.positive) * 100}%` : '0' }} />
                  </span>
                </div>
                <div class="bg-border h-px w-full" />
                <div class="flex w-full flex-1 items-start justify-center">
                  <span class="bg-negative relative block w-full max-w-6 rounded-b transition-[height] duration-500" style={{ height: h(p.negative) }}>
                    <span class="bg-mixed absolute inset-x-0 top-0" style={{ height: p.negative ? `${(p.both / p.negative) * 100}%` : '0' }} />
                  </span>
                </div>
                <span class={cn('mt-1 text-[11px] font-semibold', p.averageScore < 0 ? 'text-negative' : 'text-positive')}>
                  {p.averageScore == null ? '–' : p.averageScore.toFixed(1)}
                </span>
                <span class="text-muted-foreground w-full overflow-hidden text-center text-[10px] whitespace-nowrap">{fmt(p.weekStart)}</span>
              </div>
            )}
          </For>
        </div>
        <div class="text-muted-foreground mt-2 flex gap-4 text-xs">
          <span class="flex items-center gap-1.5"><span class="bg-positive size-2.5 rounded-full" /> praise</span>
          <span class="flex items-center gap-1.5"><span class="bg-negative size-2.5 rounded-full" /> complaint</span>
          <span class="flex items-center gap-1.5"><span class="bg-mixed size-2.5 rounded-full" /> both sides</span>
        </div>
        <Show when={last()}>
          <p class="text-muted-foreground mt-1 text-xs">
            This week: {last().analysed} analysed · {last().positive} praise · {last().negative} complaints · {last().both} both
          </p>
        </Show>
      </CardContent>
    </Card>
  );
}
