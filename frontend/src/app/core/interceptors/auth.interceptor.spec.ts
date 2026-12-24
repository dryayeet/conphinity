import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { TokenStore } from '../services/token-store.service';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  let navigate: jasmine.Spy;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(withInterceptors([authInterceptor])), provideHttpClientTesting()],
    });
    navigate = spyOn(TestBed.inject(Router), 'navigateByUrl');
  });

  function get401(): void {
    TestBed.inject(HttpClient).get('/api/v1/accounts/1').subscribe({ error: () => undefined });
    TestBed.inject(HttpTestingController)
      .expectOne('/api/v1/accounts/1')
      .flush(null, { status: 401, statusText: 'Unauthorized' });
  }

  it('sends an expired session to /login', () => {
    const tokens = TestBed.inject(TokenStore);
    tokens.set({ accessToken: 't', tokenType: 'Bearer', expiresIn: -1, role: 'CUSTOMER', customerId: 1 });
    get401();
    expect(navigate).toHaveBeenCalledWith('/login');
    expect(tokens.role()).toBeNull();
  });

  it('does not navigate when there was no session', () => {
    get401();
    expect(navigate).not.toHaveBeenCalled();
  });
});
