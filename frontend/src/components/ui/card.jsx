import { splitProps } from 'solid-js';
import { cn } from '@/lib/utils';

const div = (base, slot) => (props) => {
  const [local, rest] = splitProps(props, ['class']);
  return <div data-slot={slot} class={cn(base, local.class)} {...rest} />;
};

export const Card = div('bg-card text-card-foreground flex flex-col gap-4 rounded-xl border py-5 shadow-sm', 'card');
export const CardHeader = div('grid auto-rows-min items-start gap-1 px-5 has-[[data-slot=card-action]]:grid-cols-[minmax(0,1fr)_auto]', 'card-header');
export const CardTitle = div('leading-none font-semibold', 'card-title');
export const CardDescription = div('text-muted-foreground text-sm', 'card-description');
export const CardAction = div('col-start-2 row-span-2 row-start-1 self-start justify-self-end', 'card-action');
export const CardContent = div('px-5', 'card-content');
export const CardFooter = div('flex items-center px-5', 'card-footer');
