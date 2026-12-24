import { AfterViewInit, Component, ElementRef, input, output, viewChild } from '@angular/core';

/** Centred confirmation dialog. Focus starts on Cancel, and Escape cancels. */
@Component({
  selector: 'app-confirm-modal',
  host: { '(document:keydown.escape)': 'cancelled.emit()' },
  template: `
    <div class="overlay">
      <section class="card modal" role="alertdialog" aria-modal="true" [attr.aria-label]="heading()">
        <h2>{{ heading() }}</h2>
        <ng-content />
        <div class="actions">
          <button #cancel type="button" class="secondary" (click)="cancelled.emit()">Cancel</button>
          <button type="button" [class.danger]="danger()" [disabled]="busy()" (click)="confirmed.emit()">{{ confirmLabel() }}</button>
        </div>
      </section>
    </div>
  `,
})
export class ConfirmModalComponent implements AfterViewInit {
  readonly heading = input.required<string>();
  readonly confirmLabel = input.required<string>();
  readonly danger = input(false);
  readonly busy = input(false);
  readonly confirmed = output<void>();
  readonly cancelled = output<void>();

  private readonly cancel = viewChild.required<ElementRef<HTMLButtonElement>>('cancel');

  ngAfterViewInit(): void {
    this.cancel().nativeElement.focus();
  }
}
