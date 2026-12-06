import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '@core/config/api-base-url.token';
import { NotificationApi } from './notification.api';

const API = 'http://api.test/api';

// Covers all 5 NotificationApi methods, Module M1.
describe('NotificationApi', () => {
  let api: NotificationApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        NotificationApi,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: API },
      ],
    });
    api = TestBed.inject(NotificationApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('list GETs /notifications with page/size/unreadOnly', () => {
    api.list({ page: 0, size: 20, unreadOnly: true }).subscribe();
    const req = http.expectOne((r) => r.url === `${API}/notifications`);
    expect(req.request.params.get('unreadOnly')).toBe('true');
    req.flush({});
  });

  it('unreadCount GETs /notifications/unread-count', () => {
    api.unreadCount().subscribe();
    http.expectOne(`${API}/notifications/unread-count`).flush({ count: 0 });
  });

  it('markRead POSTs /notifications/{id}/read', () => {
    api.markRead(81).subscribe();
    const req = http.expectOne(`${API}/notifications/81/read`);
    expect(req.request.method).toBe('POST');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('markAllRead POSTs /notifications/read-all', () => {
    api.markAllRead().subscribe();
    const req = http.expectOne(`${API}/notifications/read-all`);
    expect(req.request.method).toBe('POST');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('create POSTs /notifications', () => {
    api.create({ employeeIds: [1, 2], message: 'Hi' }).subscribe();
    const req = http.expectOne(`${API}/notifications`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ employeeIds: [1, 2], message: 'Hi' });
    req.flush({});
  });
});
