import { Pipe, PipeTransform } from '@angular/core';

/** Date and time in the zone the server names. Angular's DatePipe ignores IANA names like Asia/Kolkata. */
export function formatInZone(iso: string, timeZone: string): string {
  return new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium', timeStyle: 'medium', timeZone }).format(new Date(iso));
}

/**
 * "100000.0000" becomes "₹1,00,000.00". Works on the string, so no precision is lost, and
 * fractions of a paisa stay visible ("3.3333" becomes "₹3.3333").
 */
export function formatMoney(value: string): string {
  const match = /^(\d+)(?:\.(\d+))?$/.exec(value);
  if (!match) {
    return value;
  }
  const fraction = (match[2] ?? '').replace(/0+$/, '').padEnd(2, '0');
  return `₹${BigInt(match[1]).toLocaleString('en-IN')}.${fraction}`;
}

@Pipe({ name: 'money' })
export class MoneyPipe implements PipeTransform {
  readonly transform = formatMoney;
}

/** "TRANSFER_OUT" becomes "Transfer out". */
@Pipe({ name: 'label' })
export class LabelPipe implements PipeTransform {
  transform(value: string): string {
    const text = value.toLowerCase().replaceAll('_', ' ');
    return text.charAt(0).toUpperCase() + text.slice(1);
  }
}
