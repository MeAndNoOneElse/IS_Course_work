import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '@core/config/api-base-url.token';
import { AuthApi } from './auth.api';

const API = 'http://api.test/api';

// Covers all 5 AuthApi methods, Module M1.
describe('AuthApi', () => {
  let api: AuthApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        AuthApi,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: API },
      ],
    });
    api = TestBed.inject(AuthApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('login POSTs /auth/login', () => {
    api.login({ email: 'a@b.ru', password: 'Password1!' }).subscribe();
    const req = http.expectOne(`${API}/auth/login`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ email: 'a@b.ru', password: 'Password1!' });
    req.flush({});
  });

  it('registerClient POSTs /auth/client/register', () => {
    api.registerClient({ name: 'A', email: 'a@b.ru', password: 'Password1!' }).subscribe();
    const req = http.expectOne(`${API}/auth/client/register`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ name: 'A', email: 'a@b.ru', password: 'Password1!' });
    req.flush({});
  });

  it('refresh POSTs /auth/refresh', () => {
    api.refresh({ refreshToken: 'r1' }).subscribe();
    const req = http.expectOne(`${API}/auth/refresh`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ refreshToken: 'r1' });
    req.flush({});
  });

  it('logout POSTs /auth/logout', () => {
    api.logout({ refreshToken: 'r1' }).subscribe();
    const req = http.expectOne(`${API}/auth/logout`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ refreshToken: 'r1' });
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('me GETs /auth/me', () => {
    api.me().subscribe();
    const req = http.expectOne(`${API}/auth/me`);
    expect(req.request.method).toBe('GET');
    req.flush({});
  });
});
