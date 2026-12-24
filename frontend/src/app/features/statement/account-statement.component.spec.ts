import { TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AccountService } from '../../core/services/account.service';
import { AccountStatementComponent } from './account-statement.component';

describe('AccountStatementComponent', () => {
  it('shows an error with the filters still usable, and recovers on retry', () => {
    const statement = {
      accountId: 1, accountNumber: '900000000001', currentBalance: '1.0000', page: 0, size: 20,
      totalElements: 0, timezone: 'Asia/Kolkata', entries: [],
    };
    const getStatement = jasmine.createSpy().and.returnValues(throwError(() => new Error('500')), of(statement));
    TestBed.configureTestingModule({
      providers: [
        { provide: AccountService, useValue: { getStatement } },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: { get: () => '1' } } } },
      ],
    });
    const fixture = TestBed.createComponent(AccountStatementComponent);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).toContain('could not be loaded');
    expect(el.querySelector('form')).not.toBeNull();

    el.querySelector<HTMLButtonElement>('[role=alert] button')!.click();
    fixture.detectChanges();
    expect(el.textContent).toContain('900000000001');
  });
});
