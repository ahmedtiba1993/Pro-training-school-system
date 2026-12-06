import {
  Component,
  computed,
  effect,
  ElementRef,
  input,
  output,
  viewChild
} from '@angular/core';

const SUPPORTS_CLOSED_BY =
  typeof HTMLDialogElement !== 'undefined' && 'closedBy' in HTMLDialogElement.prototype;

@Component({
  selector: 'app-modal-dialog',
  standalone: true,
  template: `
    <dialog
      #dialogEl
      [class]="dialogClasses()"
      [attr.aria-labelledby]="labelledBy() ?? null"
      [attr.aria-label]="!labelledBy() ? (ariaLabel() ?? null) : null"
      [attr.closedby]="dismissible() ? 'any' : 'none'"
      (cancel)="onCancel($event)"
      (close)="onNativeClose()"
      (pointerdown)="onPointerDown($event)"
      (pointerup)="onPointerUp($event)"
    >
      @if (open()) {
        <ng-content />
      }
    </dialog>
  `
})
export class ModalDialogComponent {
  open = input.required<boolean>();
  labelledBy = input<string>();
  ariaLabel = input<string>();
  maxWidthClass = input<string>('max-w-lg');
  dismissible = input<boolean>(true);
  closed = output<void>();

  private dialogEl = viewChild.required<ElementRef<HTMLDialogElement>>('dialogEl');
  private pressedOutside = false;

  protected dialogClasses = computed(
    () =>
      `m-auto p-0 border-0 bg-white rounded-2xl shadow-xl w-[calc(100%-2rem)] max-h-[90vh] overflow-hidden open:flex flex-col backdrop:bg-slate-900/50 backdrop:backdrop-blur-sm ${this.maxWidthClass()}`
  );

  constructor() {
    effect(() => {
      const dialog = this.dialogEl().nativeElement;
      const shouldBeOpen = this.open();

      if (shouldBeOpen && !dialog.open) {
        dialog.showModal();
      } else if (!shouldBeOpen && dialog.open) {
        dialog.close();
      }
    });
  }

  protected onCancel(event: Event): void {
    if (!this.dismissible()) {
      event.preventDefault();
    }
  }

  protected onNativeClose(): void {
    const dialog = this.dialogEl().nativeElement;
    dialog.returnValue = '';
    if (this.open()) {
      this.closed.emit();
    }
  }

  protected onPointerDown(event: PointerEvent): void {
    if (SUPPORTS_CLOSED_BY || !this.dismissible()) {
      this.pressedOutside = false;
      return;
    }
    this.pressedOutside = this.isOutsideDialog(event, this.dialogEl().nativeElement);
  }

  protected onPointerUp(event: PointerEvent): void {
    if (SUPPORTS_CLOSED_BY || !this.dismissible()) {
      this.pressedOutside = false;
      return;
    }
    const dialog = this.dialogEl().nativeElement;
    if (this.pressedOutside && this.isOutsideDialog(event, dialog)) {
      this.pressedOutside = false;
      dialog.close();
    } else {
      this.pressedOutside = false;
    }
  }

  private isOutsideDialog(event: PointerEvent, dialog: HTMLDialogElement): boolean {
    const rect = dialog.getBoundingClientRect();
    return (
      event.clientX < rect.left ||
      event.clientX > rect.right ||
      event.clientY < rect.top ||
      event.clientY > rect.bottom
    );
  }
}
