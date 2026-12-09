import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '@core/config/api-base-url.token';
import { TransferApi } from './transfer.api';

const API = 'http://api.test/api';

// Covers all 8 TransferApi methods, Module M1.
describe('TransferApi', () => {
  let api: TransferApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        TransferApi,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: API },
      ],
    });
    api = TestBed.inject(TransferApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('list GETs /transfers with filters', () => {
    api
      .list({
        page: 0,
        size: 20,
        status: 'IN_TRANSIT',
        senderSpotId: 1,
        recipientSpotId: 2,
      })
      .subscribe();
    const req = http.expectOne((r) => r.url === `${API}/transfers`);
    expect(req.request.params.get('status')).toBe('IN_TRANSIT');
    expect(req.request.params.get('senderSpotId')).toBe('1');
    expect(req.request.params.get('recipientSpotId')).toBe('2');
    req.flush({});
  });

  it('create POSTs /transfers', () => {
    api.create({ senderSpotId: 1, recipientSpotId: 2, price: 100 }).subscribe();
    const req = http.expectOne(`${API}/transfers`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ senderSpotId: 1, recipientSpotId: 2, price: 100 });
    req.flush({});
  });

  it('get GETs /transfers/{id}', () => {
    api.get(71).subscribe();
    http.expectOne(`${API}/transfers/71`).flush({});
  });

  it('addItems POSTs /transfers/{id}/inventory', () => {
    api.addItems(71, { inventoryIds: [1, 2] }).subscribe();
    const req = http.expectOne(`${API}/transfers/71/inventory`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ inventoryIds: [1, 2] });
    req.flush({});
  });

  it('removeItem DELETEs /transfers/{id}/inventory/{inventoryId}', () => {
    api.removeItem(71, 10).subscribe();
    const req = http.expectOne(`${API}/transfers/71/inventory/10`);
    expect(req.request.method).toBe('DELETE');
    req.flush({});
  });

  it('ship POSTs /transfers/{id}/ship', () => {
    api.ship(71).subscribe();
    const req = http.expectOne(`${API}/transfers/71/ship`);
    expect(req.request.method).toBe('POST');
    req.flush({});
  });

  it('deliver POSTs /transfers/{id}/deliver', () => {
    api.deliver(71).subscribe();
    const req = http.expectOne(`${API}/transfers/71/deliver`);
    expect(req.request.method).toBe('POST');
    req.flush({});
  });

  it('cancel POSTs /transfers/{id}/cancel', () => {
    api.cancel(71).subscribe();
    const req = http.expectOne(`${API}/transfers/71/cancel`);
    expect(req.request.method).toBe('POST');
    req.flush({});
  });
});
