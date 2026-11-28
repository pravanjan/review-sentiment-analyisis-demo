import { createEffect, createResource, createSignal, on, Show } from 'solid-js';
import { ListFilter } from 'lucide-solid';
import { api } from '@/api';
import ReviewList from './ReviewList';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/misc';

/**
 * Popup listing the reviews in one analysed category.
 * category: { title, description, sentiment?, topic? } — same filters as GET /api/reviews.
 * version: bump to refetch (live updates while open).
 */
export default function CategoryReviewsDialog(props) {
  const [page, setPage] = createSignal(0);
  createEffect(on(() => props.category, () => setPage(0)));

  const keyOf = (c) => c && `${c.sentiment ?? ''}|${c.topic ?? ''}`;
  const [res] = createResource(
    () => props.category && { key: keyOf(props.category), sentiment: props.category.sentiment, topic: props.category.topic, page: page(), size: 5, v: props.version },
    async (q) => ({ key: q.key, page: q.page, result: await (props.fetcher ?? api.reviews)(q) })
  );
  // Never show the previous category's reviews while a new category loads. Paging and live refreshes
  // within the same category keep the current list (and keyboard focus) until the new data arrives.
  const data = () => {
    const r = res.latest;
    return r && r.key === keyOf(props.category) ? r.result : null;
  };

  return (
    <Dialog open={!!props.category} onOpenChange={(o) => !o && props.onClose()}>
      <DialogContent class="category-dialog flex max-h-[88vh] max-w-3xl flex-col">
        <DialogHeader>
          <DialogTitle>{props.category?.title}</DialogTitle>
          <DialogDescription>
            {props.category?.description}
            <Show when={data()}> · {data().totalElements} review{data().totalElements === 1 ? '' : 's'}</Show>
          </DialogDescription>
        </DialogHeader>
        <div class="-mx-6 min-h-0 flex-1 overflow-y-auto px-6">
          <Show when={data()} fallback={<div class="grid gap-3"><Skeleton class="h-28" /><Skeleton class="h-28" /></div>}>
            <ReviewList data={data()} onPage={setPage} showSentiment highlightTopic={props.category?.topic} compact />
          </Show>
        </div>
        <DialogFooter>
          <Show when={props.onShowInList}>
            <Button variant="outline" onClick={() => props.onShowInList(props.category)}><ListFilter /> Show in review list</Button>
          </Show>
          <Button onClick={props.onClose}>Close</Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
