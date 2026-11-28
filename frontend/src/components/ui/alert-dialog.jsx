import { AlertDialog as K } from '@kobalte/core/alert-dialog';
import { Button } from './button';

/**
 * shadcn AlertDialog on Kobalte. Controlled: pass open / onOpenChange.
 * Usage: <ConfirmDialog open={o()} onOpenChange={setO} title=... description=... confirmLabel=... onConfirm=... />
 */
export function ConfirmDialog(props) {
  return (
    <K open={props.open} onOpenChange={props.onOpenChange}>
      <K.Portal>
        <K.Overlay class="fixed inset-0 z-50 bg-black/50 data-[expanded]:animate-in data-[expanded]:fade-in-0 data-[closed]:animate-out data-[closed]:fade-out-0" />
        <div class="fixed inset-0 z-50 flex items-center justify-center p-4">
          <K.Content class="bg-background grid w-full max-w-lg gap-4 rounded-lg border p-6 shadow-lg data-[expanded]:animate-in data-[expanded]:zoom-in-95 data-[closed]:animate-out data-[closed]:zoom-out-95">
            <div class="flex flex-col gap-2">
              <K.Title class="text-lg font-semibold">{props.title}</K.Title>
              <K.Description class="text-muted-foreground text-sm">{props.description}</K.Description>
            </div>
            <div class="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
              <K.CloseButton as={Button} variant="outline">Cancel</K.CloseButton>
              <Button variant={props.destructive ? 'destructive' : 'default'} onClick={() => { props.onOpenChange(false); props.onConfirm(); }}>
                {props.confirmLabel ?? 'Continue'}
              </Button>
            </div>
          </K.Content>
        </div>
      </K.Portal>
    </K>
  );
}
