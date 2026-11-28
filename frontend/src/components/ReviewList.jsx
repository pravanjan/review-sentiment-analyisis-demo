import { For, Match, Show, Switch } from 'solid-js';
import { ChevronLeft, ChevronRight, TriangleAlert } from 'lucide-solid';
import Stars from './Stars';
import { sentimentLabel, sentimentVariant } from './sentiment';
import { Card } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Spinner } from '@/components/ui/misc';
import { cn } from '@/lib/utils';

const fmtDate = (iso) =>
  new Date(iso + 'T00:00:00').toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' });

export default function ReviewList(props) {
  const data = () => props.data;
  return (
    <div>
      <Show when={data()?.content.length} fallback={<p class="text-muted-foreground py-6">No reviews in this category.</p>}>
        <ul class="grid gap-3">
          <For each={data().content}>
            {(r) => (
              <li><Card class={cn('review gap-3 px-5', props.compact && 'shadow-none', props.freshIds?.has(r.id) && 'fresh border-primary ring-primary/15 ring-4')}>
                <div class="flex items-center gap-3">
                  <div class="bg-accent text-accent-foreground grid size-9 place-items-center rounded-full font-semibold">{r.authorName[0]}</div>
                  <div class="flex flex-1 flex-col">
                    <strong class="text-sm">{r.authorName}</strong>
                    <span class="text-muted-foreground text-xs">{fmtDate(r.reviewDate)} · via {r.source}</span>
                  </div>
                  <Switch>
                    <Match when={!props.showSentiment}>{null}</Match>
                    <Match when={!r.analysis || r.analysis.status === 'PENDING'}>
                      <Badge variant="neutral" class="chip pending"><Spinner /> Analysing…</Badge>
                    </Match>
                    <Match when={r.analysis.status === 'FAILED'}>
                      <Badge variant="negative" class="chip">Analysis failed</Badge>
                    </Match>
                    <Match when={r.analysis.status === 'DONE'}>
                      <Badge variant={sentimentVariant(r.analysis.sentiment)} class="chip"
                        title={`Model label: ${r.analysis.modelSentiment} · score ${r.analysis.score} · confidence ${r.analysis.confidence}`}>
                        {sentimentLabel(r.analysis.sentiment)}
                      </Badge>
                    </Match>
                  </Switch>
                </div>
                <div class="flex flex-wrap items-center gap-2.5">
                  <Stars value={r.rating} size={15} />
                  <strong class="text-sm">{r.title}</strong>
                  <Show when={props.showSentiment && r.mismatch}>
                    <Badge variant="mixed" class="mismatch" title="Star rating and review text disagree"><TriangleAlert /> stars vs text</Badge>
                  </Show>
                </div>
                <p class="review-body text-sm leading-relaxed">{r.content}</p>
                <Show when={props.showSentiment && r.analysis?.status === 'DONE'}>
                  <div class="ai-row flex flex-wrap items-center gap-1.5 border-t border-dashed pt-3">
                    <Badge variant="ai">AI</Badge>
                    <span class="text-muted-foreground mr-1 text-xs italic">{r.analysis.summary}</span>
                    <For each={r.analysis.aspects}>
                      {(a) => (
                        <Badge variant={sentimentVariant(a.sentiment)}
                          class={cn('aspect rounded-full', props.highlightTopic === a.topic && 'matched ring-2 ring-current/40 font-semibold')}>
                          {a.label}
                        </Badge>
                      )}
                    </For>
                  </div>
                </Show>
              </Card></li>
            )}
          </For>
        </ul>
        <div class="mt-4 flex items-center justify-between gap-2">
          <Button variant="outline" size="sm" disabled={data().page === 0} onClick={() => props.onPage(data().page - 1)}><ChevronLeft /> Prev</Button>
          <span class="pager-info text-muted-foreground text-sm">Page {data().page + 1} of {Math.max(1, data().totalPages)} · {data().totalElements} reviews</span>
          <Button variant="outline" size="sm" disabled={data().page + 1 >= data().totalPages} onClick={() => props.onPage(data().page + 1)}>Next <ChevronRight /></Button>
        </div>
      </Show>
    </div>
  );
}
