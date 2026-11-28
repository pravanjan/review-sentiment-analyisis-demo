import { createSignal, For } from 'solid-js';
import { cn } from '@/lib/utils';

const LABELS = ['', 'Terrible', 'Poor', 'Okay', 'Good', 'Excellent'];

/** Accessible 1–5 star input (radio group). */
export default function StarPicker(props) {
  const [hover, setHover] = createSignal(0);
  const shown = () => hover() || props.value || 0;
  return (
    <div class="flex items-center gap-3">
      <div role="radiogroup" aria-label="Rating" class="star-picker flex" onMouseLeave={() => setHover(0)}>
        <For each={[1, 2, 3, 4, 5]}>
          {(n) => (
            <button type="button" role="radio" aria-checked={props.value === n} aria-label={`${n} star${n > 1 ? 's' : ''}`}
              class={cn('cursor-pointer px-0.5 text-3xl leading-none transition-colors', n <= shown() ? 'text-star' : 'text-border hover:text-star/60')}
              onMouseEnter={() => setHover(n)} onClick={() => props.onChange(n)}>
              ★
            </button>
          )}
        </For>
      </div>
      <span class="text-muted-foreground text-sm">{LABELS[shown()]}</span>
    </div>
  );
}
