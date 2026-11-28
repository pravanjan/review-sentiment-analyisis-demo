import { For } from 'solid-js';

/** 5 stars; supports fractional values (e.g. 4.3) via a clipped overlay. */
export default function Stars(props) {
  const size = () => props.size || 16;
  return (
    <span class="stars inline-flex leading-none" aria-label={`${props.value} out of 5 stars`} style={{ 'font-size': `${size()}px` }}>
      <For each={[1, 2, 3, 4, 5]}>
        {(i) => {
          const fill = () => Math.max(0, Math.min(1, props.value - (i - 1))) * 100;
          return (
            <span class="relative inline-block">
              <span class="text-border">★</span>
              <span class="text-star absolute inset-0 overflow-hidden whitespace-nowrap" style={{ width: `${fill()}%` }}>★</span>
            </span>
          );
        }}
      </For>
    </span>
  );
}
