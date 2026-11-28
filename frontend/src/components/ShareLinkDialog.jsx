import { createSignal, Show } from 'solid-js';
import { Check, Copy, ExternalLink } from 'lucide-solid';
import { publicReviewUrl } from '@/api';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';

/** Owner shares the public review page link (anyone with it can read and write reviews). */
export default function ShareLinkDialog(props) {
  const [copied, setCopied] = createSignal(false);
  const url = () => publicReviewUrl(props.slug);

  const copy = async () => {
    try {
      await navigator.clipboard.writeText(url());
    } catch {
      document.querySelector('.share-url')?.select(); // fallback: select so the user can copy
    }
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  return (
    <Dialog open={props.open} onOpenChange={props.onOpenChange}>
      <DialogContent class="share-dialog">
        <DialogHeader>
          <DialogTitle>Share your review link</DialogTitle>
          <DialogDescription>
            Send this link to customers. Anyone with it can read your reviews and write a new one — no login needed.
          </DialogDescription>
        </DialogHeader>
        <div class="flex gap-2">
          <Input class="share-url font-mono text-xs" readOnly value={url()} onFocus={(e) => e.currentTarget.select()} />
          <Button variant="outline" onClick={copy} aria-label="Copy link">
            <Show when={copied()} fallback={<><Copy /> Copy</>}><Check /> Copied</Show>
          </Button>
        </div>
        <p class="text-muted-foreground text-xs">
          {props.sentimentEnabled
            ? 'Sentiment analysis is on, so the public page also shows the AI review summary and the sentiment of each review. New reviews are analysed within seconds.'
            : 'Sentiment analysis is off, so the public page shows reviews only. Turn it on to show the AI summary and sentiment there too.'}
        </p>
        <DialogFooter>
          <Button variant="outline" onClick={() => window.open(url(), '_blank', 'noopener')}><ExternalLink /> Open page</Button>
          <Button onClick={() => props.onOpenChange(false)}>Done</Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
