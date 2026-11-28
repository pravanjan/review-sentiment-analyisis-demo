import { splitProps } from 'solid-js';
import { cn } from '@/lib/utils';

const field = 'border-input w-full min-w-0 rounded-md border bg-transparent px-3 py-1 text-base shadow-xs transition-[color,box-shadow] outline-none placeholder:text-muted-foreground focus-visible:border-ring focus-visible:ring-[3px] focus-visible:ring-ring/50 disabled:opacity-50 md:text-sm';

export function Input(props) {
  const [local, rest] = splitProps(props, ['class']);
  return <input class={cn(field, 'h-9', local.class)} {...rest} />;
}

export function Textarea(props) {
  const [local, rest] = splitProps(props, ['class']);
  return <textarea class={cn(field, 'min-h-20 py-2', local.class)} {...rest} />;
}

/** shadcn "native-select": a styled <select>, keyboard/a11y handled by the browser. */
export function NativeSelect(props) {
  const [local, rest] = splitProps(props, ['class', 'children']);
  return (
    <div class="relative">
      <select class={cn(field, 'h-9 appearance-none pr-8 cursor-pointer', local.class)} {...rest}>
        {local.children}
      </select>
      <svg class="pointer-events-none absolute right-2.5 top-1/2 size-4 -translate-y-1/2 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m6 9 6 6 6-6" /></svg>
    </div>
  );
}

export function Label(props) {
  const [local, rest] = splitProps(props, ['class']);
  return <label class={cn('flex flex-col gap-2 text-sm leading-none font-medium select-none', local.class)} {...rest} />;
}
