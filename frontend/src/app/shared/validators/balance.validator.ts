import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/**
 * Parses a decimal string into integer units of 1/10000, so comparisons are exact.
 * Returns null for anything that is not a plain decimal with at most 4 places.
 */
export function toUnits(value: string): bigint | null {
  const match = /^(\d+)(?:\.(\d{1,4}))?$/.exec(value.trim());
  if (!match) {
    return null;
  }
  const fraction = (match[2] ?? '').padEnd(4, '0');
  return BigInt(match[1]) * 10000n + BigInt(fraction);
}

/**
 * UX guard only: rejects non-positive amounts and amounts above the available balance.
 * The server validates again and is authoritative.
 */
export function amountWithinBalance(getBalance: () => string | null): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    const raw = control.value;
    if (raw === null || raw === '') {
      return null;
    }
    const amount = toUnits(String(raw));
    if (amount === null) {
      return null; // The pattern validator reports bad formatting.
    }
    if (amount <= 0n) {
      return { notPositive: true };
    }
    const balance = getBalance();
    const available = balance === null ? null : toUnits(balance);
    if (available !== null && amount > available) {
      return { insufficientBalance: true };
    }
    return null;
  };
}
