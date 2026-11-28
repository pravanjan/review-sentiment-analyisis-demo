import { createResource, createSignal, For, Match, onCleanup, onMount, Show, Switch } from 'solid-js';
import { CircleCheck, MessageSquarePlus, Star } from 'lucide-solid';
import { publicApi } from '@/api';
import RatingSummary from '@/components/RatingSummary';
import ReviewSummaryCard from '@/components/ReviewSummaryCard';
import ReviewList from '@/components/ReviewList';
import CategoryReviewsDialog from '@/components/CategoryReviewsDialog';
import StarPicker from '@/components/StarPicker';
import { sentimentLabel, sentimentVariant } from '@/components/sentiment';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Input, Label, Textarea } from '@/components/ui/input';
import { Alert, AlertDescription, Skeleton, Spinner } from '@/components/ui/misc';

/** Public page behind the shared link: read reviews, write one, and (if the business opted in) see sentiment. */
export default function PublicReviewPage(props) {
  const api = publicApi(props.slug);
  const [page, setPage] = createSignal(0);
  const [category, setCategory] = createSignal(null);
  const [business, { refetch: refetchBusiness }] = createResource(() => api.business());
  const [reviews, { refetch: refetchReviews }] = createResource(page, (p) => api.reviews({ page: p }));
  // Reading a failed resource re-throws its error in Solid, so check .error first.
  const biz = () => (business.error ? null : business.latest);
  const on = () => biz()?.sentimentEnabled === true;

  // Form
  const empty = { authorName: '', rating: 0, title: '', content: '', website: '' };
  const [form, setForm] = createSignal({ ...empty });
  const [busy, setBusy] = createSignal(false);
  const [error, setError] = createSignal('');
  const [mine, setMine] = createSignal(null); // the reviewer's submitted review (polled until analysed)
  const set = (k) => (e) => setForm({ ...form(), [k]: e.currentTarget.value });

  let pollTimer;
  const pollMine = (id, tries = 0) => {
    clearTimeout(pollTimer);
    pollTimer = setTimeout(async () => {
      try {
        const r = await api.review(id);
        setMine(r);
        if (r.analysis && r.analysis.status === 'PENDING' && tries < 60) pollMine(id, tries + 1);
        else { refetchBusiness(); refetchReviews(); }
      } catch { /* keep last state */ }
    }, 2000);
  };

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    if (!form().rating) return setError('Please choose a star rating.');
    setBusy(true);
    try {
      const r = await api.submit(form());
      setMine(r);
      setForm({ ...empty });
      refetchBusiness(); refetchReviews();
      if (r.analysis?.status === 'PENDING') pollMine(r.id);
    } catch (err) {
      setError(err.status === 429 ? 'You have sent several reviews just now. Please try again later.' : err.message);
    } finally {
      setBusy(false);
    }
  };

  // Keep the page fresh (summary regenerates in the background after new reviews).
  onMount(() => {
    const t = setInterval(() => { if (!document.hidden) { refetchBusiness(); refetchReviews(); } }, 15000);
    onCleanup(() => { clearInterval(t); clearTimeout(pollTimer); });
  });

  const summaryForCard = () => biz() && { ...biz().summary, sentimentEnabled: on() };

  return (
    <div class="min-h-screen">
      <header class="bg-card/80 sticky top-0 z-40 border-b backdrop-blur">
        <div class="mx-auto flex max-w-5xl items-center justify-between px-4 py-3">
          <div class="flex items-center gap-2">
            <Star class="text-primary size-5 fill-current" />
            <span class="public-business text-lg font-bold">{biz()?.businessName ?? 'Reviews'}</span>
          </div>
          <span class="text-muted-foreground text-xs">Reviews powered by ReviewPulse</span>
        </div>
      </header>

      <Switch>
        <Match when={business.error}>
          <main class="mx-auto max-w-xl px-4 py-16 text-center">
            <h1 class="text-2xl font-bold">Review page not found</h1>
            <p class="text-muted-foreground mt-2">This link is invalid or no longer active.</p>
          </main>
        </Match>
        <Match when={!biz()}>
          <main class="mx-auto grid max-w-5xl gap-4 px-4 py-6"><Skeleton class="h-40" /><Skeleton class="h-64" /></main>
        </Match>
        <Match when={biz()}>
          <main class="mx-auto grid max-w-5xl grid-cols-[minmax(0,1fr)] gap-5 px-4 pt-6 pb-12">
            <div>
              <h1 class="text-2xl font-bold tracking-tight">What customers say about {biz().businessName}</h1>
              <p class="text-muted-foreground">Read reviews from real customers, or share your own experience.</p>
            </div>

            <Show when={on() && biz().insight && biz().insight.status !== 'NONE'}>
              <ReviewSummaryCard insight={biz().insight} readOnly
                onSelect={(item, side) => setCategory({
                  title: `${side === 'POSITIVE' ? 'What people like' : 'What people dislike'}: ${item.text}`,
                  description: `Reviews that ${side === 'POSITIVE' ? 'praise' : 'criticise'} ${item.label.toLowerCase()}`,
                  topic: item.topic, sentiment: side,
                })} />
            </Show>

            <RatingSummary summary={summaryForCard()}
              onOpenSentiment={(m) => setCategory({ title: `${m.label} reviews`, description: m.hint, sentiment: m.key })} />

            <Card class="write-review border-primary/25">
              <CardHeader>
                <CardTitle class="flex items-center gap-2"><MessageSquarePlus class="size-4" /> Write a review</CardTitle>
                <CardDescription>Your name and review will be shown publicly on this page.</CardDescription>
              </CardHeader>
              <CardContent>
                <Show when={mine()}>
                  <Alert class="submitted mb-4">
                    <CircleCheck class="text-positive" />
                    <AlertDescription class="text-foreground grid gap-1.5">
                      <span class="font-medium">Thanks, {mine().authorName}! Your review has been posted.</span>
                      <Switch>
                        <Match when={!mine().analysis}>{null}</Match>
                        <Match when={mine().analysis.status === 'PENDING'}>
                          <span class="text-muted-foreground inline-flex items-center gap-2 text-xs"><Spinner /> Our AI is reading your review…</span>
                        </Match>
                        <Match when={mine().analysis.status === 'DONE'}>
                          <span class="my-sentiment flex flex-wrap items-center gap-1.5 text-xs">
                            Our AI read it as <Badge variant={sentimentVariant(mine().analysis.sentiment)}>{sentimentLabel(mine().analysis.sentiment)}</Badge>
                            <For each={mine().analysis.aspects}>{(a) => <Badge variant={sentimentVariant(a.sentiment)} class="rounded-full">{a.label}</Badge>}</For>
                          </span>
                        </Match>
                      </Switch>
                    </AlertDescription>
                  </Alert>
                </Show>
                <form class="grid gap-3" onSubmit={submit}>
                  <StarPicker value={form().rating} onChange={(n) => setForm({ ...form(), rating: n })} />
                  <div class="grid gap-3 sm:grid-cols-2">
                    <Label>Your name<Input name="authorName" value={form().authorName} onInput={set('authorName')} required maxLength={100} autocomplete="name" /></Label>
                    <Label>Title<Input name="title" value={form().title} onInput={set('title')} required maxLength={200} placeholder="Sum it up in a few words" /></Label>
                  </div>
                  <Label>Your review
                    <Textarea name="content" rows={4} value={form().content} onInput={set('content')} required minLength={10} maxLength={2000}
                      placeholder="What did you like or dislike?" />
                  </Label>
                  {/* Honeypot: hidden from people, bots fill it. */}
                  <input type="text" name="website" tabindex="-1" autocomplete="off" aria-hidden="true"
                    class="absolute left-[-9999px] h-0 w-0 opacity-0" value={form().website} onInput={set('website')} />
                  <Show when={error()}><Alert variant="destructive"><AlertDescription class="text-destructive">{error()}</AlertDescription></Alert></Show>
                  <Button type="submit" class="sm:w-fit" disabled={busy()}>{busy() ? 'Posting…' : 'Post review'}</Button>
                </form>
              </CardContent>
            </Card>

            <section>
              <h2 class="mb-3 text-xl font-semibold">All reviews</h2>
              <Show when={reviews.latest} fallback={<Skeleton class="h-40" />}>
                <ReviewList data={reviews.latest} onPage={setPage} showSentiment={on()} />
              </Show>
            </section>
          </main>
        </Match>
      </Switch>

      <CategoryReviewsDialog category={category()} fetcher={(q) => api.reviews(q)} onClose={() => setCategory(null)} />
    </div>
  );
}
