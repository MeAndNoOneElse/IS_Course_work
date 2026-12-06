import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '@core/config/api-base-url.token';
import { EmployeeApi } from './employee.api';

const API = 'http://api.test/api';

// Covers all 6 EmployeeApi methods, Module M1.
describe('EmployeeApi', () => {
  let api: EmployeeApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        EmployeeApi,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: API },
      ],
    });
    api = TestBed.inject(EmployeeApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('list GETs /employees with filters', () => {
    api.list({ page: 0, size: 20, position: 'CASHIER', spotId: 1, search: 'Пётр' }).subscribe();
    const req = http.expectOne((r) => r.url === `${API}/employees`);
    expect(req.request.params.get('position')).toBe('CASHIER');
    expect(req.request.params.get('spotId')).toBe('1');
    expect(req.request.params.get('search')).toBe('Пётр');
    req.flush({});
  });

  it('get GETs /employees/{id}', () => {
    api.get(2).subscribe();
    http.expectOne(`${API}/employees/2`).flush({});
  });

  it('create POSTs /employees', () => {
    api
      .create({ name: 'A', email: 'a@b.ru', password: 'Password1!', position: 'CASHIER', spotId: 1 })
      .subscribe();
    const req = http.expectOne(`${API}/employees`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      name: 'A',
      email: 'a@b.ru',
      password: 'Password1!',
      position: 'CASHIER',
      spotId: 1,
    });
    req.flush({});
  });

  it('update PATCHes /employees/{id}', () => {
    api.update(2, { position: 'TECHNICIAN' }).subscribe();
    const req = http.expectOne(`${API}/employees/2`);
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ position: 'TECHNICIAN' });
    req.flush({});
  });

  it('delete DELETEs /employees/{id}', () => {
    api.delete(2).subscribe();
    const req = http.expectOne(`${API}/employees/2`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('resetPassword POSTs /employees/{id}/reset-password', () => {
    api.resetPassword(2, { newPassword: 'NewPassword1!' }).subscribe();
    const req = http.expectOne(`${API}/employees/2/reset-password`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ newPassword: 'NewPassword1!' });
    req.flush(null, { status: 204, statusText: 'No Content' });
  });
});
