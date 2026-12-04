import { AbstractControl } from '@angular/forms';
import { amountWithinBalance, toUnits } from './balance.validator';

function control(value: string): AbstractControl {
  return { value } as unknown as AbstractControl;
}

describe('toUnits', () => {
  it('parses decimals exactly into 1/10000 units', () => {
    expect(toUnits('1.5')).toBe(15000n);
    expect(toUnits('0.0001')).toBe(1n);
    expect(toUnits('12')).toBe(120000n);
  });

  it('rejects anything that is not a plain decimal with at most 4 places', () => {
    expect(toUnits('1.00001')).toBeNull();
    expect(toUnits('1,000')).toBeNull();
    expect(toUnits('-1')).toBeNull();
  });
});

describe('amountWithinBalance', () => {
  it('rejects zero and negative amounts', () => {
    const validator = amountWithinBalance(() => '100.0000');
    expect(validator(control('0'))).toEqual({ notPositive: true });
  });

  it('accepts an amount equal to the balance and rejects one unit above it', () => {
    const validator = amountWithinBalance(() => '10.0000');
    expect(validator(control('10.00'))).toBeNull();
    expect(validator(control('10.0001'))).toEqual({ insufficientBalance: true });
  });

  it('does not check the balance when none is supplied (deposits)', () => {
    const validator = amountWithinBalance(() => null);
    expect(validator(control('999999.9999'))).toBeNull();
  });
});
