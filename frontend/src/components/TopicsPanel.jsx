import { For, Show } from 'solid-js';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';

export default function TopicsPanel(props) {
  const max = () => Math.max(1, ...props.topics.map((t) => t.total));
  const w = (n) => `${(n / max()) * 100}%`;
  return (
    <Card>
      <CardHeader>
        <CardTitle class="flex items-center gap-2">What customers talk about <Badge variant="ai">AI</Badge></CardTitle>
        <CardDescription>Topics mentioned in reviews, by sentiment. Click a topic to see its reviews.</CardDescription>
      </CardHeader>
      <CardContent class="grid gap-0.5">
        <Show when={props.topics.length} fallback={<p class="text-muted-foreground text-sm">No topics yet.</p>}>
          <For each={props.topics}>
            {(t) => (
              <button
                class="topic-row grid w-full cursor-pointer grid-cols-[120px_1fr_32px_72px] items-center gap-2.5 rounded-md px-2 py-1.5 text-left text-sm hover:bg-accent"
                title={`See the ${t.total} reviews that mention ${t.label.toLowerCase()}`}
                onClick={() => props.onOpen(t)}
              >
                <span>{t.label}</span>
                <span class="bg-muted flex h-2 overflow-hidden rounded-full">
                  <span class="bg-positive" style={{ width: w(t.positive) }} title={`${t.positive} positive`} />
                  <span class="bg-mixed" style={{ width: w(t.mixed) }} title={`${t.mixed} mixed`} />
                  <span class="bg-neutral" style={{ width: w(t.neutral) }} title={`${t.neutral} neutral`} />
                  <span class="bg-negative" style={{ width: w(t.negative) }} title={`${t.negative} negative`} />
                </span>
                <span class="text-right font-semibold">{t.total}</span>
                <span class="text-muted-foreground text-xs whitespace-nowrap">{Math.round((t.negative / t.total) * 100)}% neg</span>
              </button>
            )}
          </For>
        </Show>
      </CardContent>
    </Card>
  );
}
