import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { idempotencyInterceptor } from '../../core/interceptors/idempotency.interceptor';
import { TokenStore } from '../../core/services/token-store.service';
import { TransactionsComponent } from './transactions.component';

describe('TransactionsComponent with an unconfirmed payment', () => {
  let http: HttpTestingController;
  let page: ComponentFixture<TransactionsComponent>;

  beforeEach(() => {
    sessionStorage.clear();
    loadApp(7);
  });
  afterEach(() => sessionStorage.clear());

  /** A fresh injector, as after a page reload, with the given customer signed in. */
  function loadApp(customerId: number): void {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([idempotencyInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    TestBed.inject(TokenStore).set({
      accessToken: 't', tokenType: 'Bearer', expiresIn: 900, role: 'CUSTOMER', customerId,
    });
    http = TestBed.inject(HttpTestingController);
    openPage(customerId);
  }

  function openPage(customerId = 7): void {
    page?.destroy();
    page = TestBed.createComponent(TransactionsComponent);
    page.detectChanges();
    http.expectOne(`/api/v1/customers/${customerId}`).flush({
      customerId,
      accounts: [{ accountId: 1, accountNumber: '111111111111', accountType: 'SAVINGS', status: 'ACTIVE', balance: '900.0000' }],
    });
    page.detectChanges();
  }

  function pay(amount = '50.00'): TestRequest {
    page.componentInstance.setMode('transfer');
    page.componentInstance.form.setValue({
      accountId: '1', destinationAccountNumber: '222222222222', amount, narration: 'Rent',
    });
    page.componentInstance.submit();
    return http.expectOne('/api/v1/transfers');
  }

  function click(label: string): void {
    const button = [...page.nativeElement.querySelectorAll('button')].find((b) => b.textContent.trim() === label);
    expect(button).withContext(`button "${label}"`).toBeDefined();
    button?.click();
    page.detectChanges();
  }

  const keyOf = (r: TestRequest) => r.request.headers.get('Idempotency-Key');
  const drop = (r: TestRequest) => {
    r.error(new ProgressEvent('error'));
    page.detectChanges();
  };
  const reject = (r: TestRequest, status: number) => {
    r.flush({ message: 'no' }, { status, statusText: 'x' });
    page.detectChanges();
  };
  const hasForm = () => page.nativeElement.querySelector('form') !== null;

  it('retries with the same key and body after leaving the page', () => {
    const first = pay();
    drop(first);
    openPage();
    click('Try again');

    const retry = http.expectOne('/api/v1/transfers');
    expect(keyOf(retry)).toBe(keyOf(first));
    expect(retry.request.body).toEqual(first.request.body);
  });

  it('retries with the same key after a reload, even when the reload came before the reply', () => {
    const first = pay();
    loadApp(7);
    click('Try again');

    expect(keyOf(http.expectOne('/api/v1/transfers'))).toBe(keyOf(first));
  });

  it('keeps the payment when the retry is refused for a reason unrelated to it', () => {
    drop(pay());
    for (const status of [401, 429, 503]) {
      click('Try again');
      reject(http.expectOne('/api/v1/transfers'), status);
      expect(hasForm()).withContext(`after ${status}`).toBeFalse();
    }
  });

  it('returns to the form with a new key once the server rejects the payment', () => {
    const first = pay();
    reject(first, 422);

    expect(hasForm()).toBeTrue();
    expect(keyOf(pay())).not.toBe(keyOf(first));
  });

  it('uses a new key after a confirmed payment or a discard', () => {
    const first = pay();
    drop(first);
    click('Try again');
    http.expectOne('/api/v1/transfers').flush({ sourceBalance: '850.0000' });
    http.expectOne('/api/v1/customers/7').flush({ customerId: 7, accounts: [] });
    openPage();
    const second = pay();
    expect(keyOf(second)).not.toBe(keyOf(first));

    drop(second);
    click('Discard');
    http.expectOne('/api/v1/customers/7').flush({ customerId: 7, accounts: [] });
    openPage();
    expect(hasForm()).toBeTrue();
    expect(keyOf(pay())).not.toBe(keyOf(second));
  });

  it('does not show one customer the payment of another', () => {
    drop(pay());
    loadApp(8);
    expect(hasForm()).toBeTrue();
    loadApp(7);
    expect(hasForm()).toBeFalse();
  });
});
