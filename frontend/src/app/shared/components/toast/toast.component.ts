import { Component, inject } from '@angular/core';
import { ToastService } from '../../../core/services/toast.service';

@Component({
  selector: 'app-toast',
  template: `
    <div class="toasts" aria-live="polite">
      @for (m of toast.messages(); track m.id) {
        <button type="button" class="toast {{ m.kind }}" (click)="toast.dismiss(m.id)">
          {{ m.text }}
        </button>
      }
    </div>
  `,
})
export class ToastComponent {
  readonly toast = inject(ToastService);
}
