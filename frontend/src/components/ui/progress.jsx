import { splitProps } from 'solid-js';
import { Progress as KProgress } from '@kobalte/core/progress';
import { cn } from '@/lib/utils';

export function Progress(props) {
  const [local, rest] = splitProps(props, ['class', 'value', 'indicatorClass']);
  return (
    <KProgress value={local.value ?? 0} class={cn('relative h-2 w-full overflow-hidden rounded-full bg-primary/15', local.class)} {...rest}>
      <KProgress.Track class="h-full w-full">
        <KProgress.Fill class={cn('h-full bg-primary transition-[width] duration-500', local.indicatorClass)} style={{ width: 'var(--kb-progress-fill-width)' }} />
      </KProgress.Track>
    </KProgress>
  );
}
