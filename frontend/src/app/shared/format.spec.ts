import { LabelPipe, formatInZone, formatMoney } from './format';

describe('format', () => {
  it('formats money exactly, with Indian grouping', () => {
    expect(formatMoney('0.0000')).toBe('₹0.00');
    expect(formatMoney('1250.5000')).toBe('₹1,250.50');
    expect(formatMoney('3.3333')).toBe('₹3.3333');
    expect(formatMoney('999999999999999.9999')).toBe('₹99,99,99,99,99,99,999.9999');
  });

  it('shows times in the named zone', () => {
    expect(formatInZone('2026-01-01T00:00:00Z', 'Asia/Kolkata')).toContain('5:30:00');
  });

  it('makes enum values readable', () => {
    expect(new LabelPipe().transform('TRANSFER_OUT')).toBe('Transfer out');
  });
});
