import { Component, input } from '@angular/core';

@Component({
  selector: 'app-status-badge',
  template: `<span class="badge {{ status().toLowerCase() }}">{{ status() }}</span>`,
})
export class StatusBadgeComponent {
  readonly status = input.required<string>();
}
