import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { AdminService } from '../../core/services/admin.service';
import { AdminReportsComponent, lastMonthIst } from './admin-reports.component';

describe('lastMonthIst', () => {
  it('uses the IST date and crosses the year boundary', () => {
    expect(lastMonthIst(new Date('2025-12-31T19:00:00Z'))).toBe('2025-12'); // already 1 Jan in IST
    expect(lastMonthIst(new Date('2025-12-31T18:00:00Z'))).toBe('2025-11');
  });
});

describe('AdminReportsComponent', () => {
  it('runs the interest job only after confirmation', () => {
    const runInterestJob = jasmine.createSpy().and.returnValue(of());
    TestBed.configureTestingModule({
      providers: [
        { provide: AdminService, useValue: { runInterestJob, monthlyInterest: () => of([]), topAccounts: () => of([]) } },
      ],
    });
    const fixture = TestBed.createComponent(AdminReportsComponent);
    fixture.detectChanges();
    const button = (text: string) =>
      Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button')).find((b) => b.textContent!.includes(text))!;

    button('Run interest job').click();
    fixture.detectChanges();
    expect(runInterestJob).not.toHaveBeenCalled();

    button('Run and credit accounts').click();
    expect(runInterestJob).toHaveBeenCalledTimes(1);
  });
});
