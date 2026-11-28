import { splitProps } from 'solid-js';
import { Dialog as K } from '@kobalte/core/dialog';
import { X } from 'lucide-solid';
import { cn } from '@/lib/utils';

/** shadcn Dialog on Kobalte. Controlled via open / onOpenChange. */
export function Dialog(props) {
  return <K open={props.open} onOpenChange={props.onOpenChange}>{props.children}</K>;
}

export function DialogContent(props) {
  const [local, rest] = splitProps(props, ['class', 'children']);
  return (
    <K.Portal>
      <K.Overlay class="fixed inset-0 z-50 bg-black/50 data-[expanded]:animate-in data-[expanded]:fade-in-0 data-[closed]:animate-out data-[closed]:fade-out-0" />
      <div class="fixed inset-0 z-50 flex items-center justify-center p-4">
        <K.Content
          role="dialog"
          class={cn('bg-background relative grid w-full max-w-lg gap-4 rounded-lg border p-6 shadow-lg data-[expanded]:animate-in data-[expanded]:zoom-in-95 data-[closed]:animate-out data-[closed]:zoom-out-95', local.class)}
          {...rest}
        >
          {local.children}
          <K.CloseButton class="ring-offset-background focus-visible:ring-ring absolute top-4 right-4 cursor-pointer rounded-sm opacity-70 transition-opacity hover:opacity-100 focus-visible:ring-2 [&_svg]:size-4" aria-label="Close">
            <X />
          </K.CloseButton>
        </K.Content>
      </div>
    </K.Portal>
  );
}

export const DialogHeader = (props) => <div class={cn('flex flex-col gap-1.5 pr-8', props.class)}>{props.children}</div>;
export const DialogFooter = (props) => <div class={cn('flex flex-col-reverse gap-2 sm:flex-row sm:justify-end', props.class)}>{props.children}</div>;
export const DialogTitle = (props) => <K.Title class={cn('text-lg leading-none font-semibold', props.class)}>{props.children}</K.Title>;
export const DialogDescription = (props) => <K.Description class={cn('text-muted-foreground text-sm', props.class)}>{props.children}</K.Description>;
