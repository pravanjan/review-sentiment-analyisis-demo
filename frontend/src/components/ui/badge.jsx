import { splitProps } from 'solid-js';
import { cva } from 'class-variance-authority';
import { cn } from '@/lib/utils';

export const badgeVariants = cva(
  'inline-flex items-center justify-center gap-1 rounded-md border px-2 py-0.5 text-xs font-medium whitespace-nowrap shrink-0 [&>svg]:size-3',
  {
    variants: {
      variant: {
        default: 'border-transparent bg-primary text-primary-foreground',
        secondary: 'border-transparent bg-secondary text-secondary-foreground',
        outline: 'text-foreground',
        destructive: 'border-transparent bg-destructive text-white',
        // sentiment variants (project-specific)
        positive: 'border-positive/25 bg-positive/10 text-positive',
        negative: 'border-negative/25 bg-negative/10 text-negative',
        mixed: 'border-mixed/30 bg-mixed/10 text-mixed',
        neutral: 'border-border bg-muted text-muted-foreground',
        ai: 'border-transparent bg-accent text-accent-foreground font-semibold tracking-wide',
      },
    },
    defaultVariants: { variant: 'default' },
  }
);

export function Badge(props) {
  const [local, rest] = splitProps(props, ['class', 'variant']);
  return <span class={cn(badgeVariants({ variant: local.variant }), local.class)} {...rest} />;
}
