import { createSignal, For } from 'solid-js';
import { cn } from '@/lib/utils';

/** Minimal sonner-style toaster (shadcn uses sonner on React). */
const [toasts, setToasts] = createSignal([]);

export function toast({ text, tone = 'default' }) {
  const id = Math.random();
  setToasts((xs) => [...xs, { id, text, tone }].slice(-4));
  setTimeout(() => setToasts((xs) => xs.filter((x) => x.id !== id)), 6000);
}

const toneBar = { default: 'bg-primary', positive: 'bg-positive', negative: 'bg-negative', mixed: 'bg-mixed', neutral: 'bg-neutral' };

export function Toaster() {
  return (
    <ol class="fixed right-4 bottom-4 z-50 flex w-[min(380px,calc(100vw-2rem))] flex-col gap-2">
      <For each={toasts()}>
        {(t) => (
          <li class="toast bg-popover text-popover-foreground relative overflow-hidden rounded-lg border py-3 pr-4 pl-5 text-sm shadow-lg animate-in slide-in-from-bottom-2 fade-in-0">
            <span class={cn('absolute inset-y-0 left-0 w-1', toneBar[t.tone] ?? toneBar.default)} />
            {t.text}
          </li>
        )}
      </For>
    </ol>
  );
}
