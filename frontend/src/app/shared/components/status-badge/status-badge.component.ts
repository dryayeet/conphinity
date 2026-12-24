import { Component, input } from '@angular/core';
import { LabelPipe } from '../../format';

@Component({
  selector: 'app-status-badge',
  imports: [LabelPipe],
  template: `<span class="badge {{ status().toLowerCase() }}">{{ status() | label }}</span>`,
})
export class StatusBadgeComponent {
  readonly status = input.required<string>();
}
