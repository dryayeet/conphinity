import { TokenStore } from './token-store.service';

describe('TokenStore', () => {
  it('holds the token only while it is unexpired', () => {
    const store = new TokenStore();
    store.set({ accessToken: 't-1', tokenType: 'Bearer', expiresIn: 60, role: 'ADMIN', customerId: null });
    expect(store.token()).toBe('t-1');
    expect(store.role()).toBe('ADMIN');
    expect(store.isAuthenticated()).toBeTrue();
  });

  it('returns no token once it has expired', () => {
    const store = new TokenStore();
    store.set({ accessToken: 't-2', tokenType: 'Bearer', expiresIn: -1, role: 'CUSTOMER', customerId: 3 });
    expect(store.token()).toBeNull();
    expect(store.isAuthenticated()).toBeFalse();
  });

  it('clear() removes the session', () => {
    const store = new TokenStore();
    store.set({ accessToken: 't-3', tokenType: 'Bearer', expiresIn: 60, role: 'CUSTOMER', customerId: 3 });
    store.clear();
    expect(store.token()).toBeNull();
    expect(store.role()).toBeNull();
  });
});
