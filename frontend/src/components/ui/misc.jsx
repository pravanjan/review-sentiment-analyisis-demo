import { splitProps } from 'solid-js';
import { cva } from 'class-variance-authority';
import { cn } from '@/lib/utils';

export function Skeleton(props) {
  const [local, rest] = splitProps(props, ['class']);
  return <div class={cn('bg-muted animate-pulse rounded-md', local.class)} {...rest} />;
}

export function Separator(props) {
  const [local, rest] = splitProps(props, ['class', 'orientation']);
  return (
    <div role="separator" class={cn('bg-border shrink-0', local.orientation === 'vertical' ? 'h-full w-px' : 'h-px w-full', local.class)} {...rest} />
  );
}

const alertVariants = cva('relative w-full rounded-lg border px-4 py-3 text-sm grid grid-cols-[0_1fr] has-[>svg]:grid-cols-[calc(var(--spacing)*4)_1fr] has-[>svg]:gap-x-3 gap-y-0.5 items-start [&>svg]:size-4 [&>svg]:translate-y-0.5', {
  variants: {
    variant: {
      default: 'bg-card text-card-foreground',
      destructive: 'text-destructive bg-card [&>svg]:text-current',
    },
  },
  defaultVariants: { variant: 'default' },
});

export function Alert(props) {
  const [local, rest] = splitProps(props, ['class', 'variant']);
  return <div role="alert" class={cn(alertVariants({ variant: local.variant }), local.class)} {...rest} />;
}
export function AlertTitle(props) {
  const [local, rest] = splitProps(props, ['class']);
  return <div class={cn('col-start-2 font-medium tracking-tight', local.class)} {...rest} />;
}
export function AlertDescription(props) {
  const [local, rest] = splitProps(props, ['class']);
  return <div class={cn('col-start-2 text-muted-foreground text-sm', local.class)} {...rest} />;
}

export function Spinner(props) {
  return <span class={cn('inline-block size-3 animate-spin rounded-full border-2 border-muted-foreground/30 border-t-primary', props.class)} />;
}
