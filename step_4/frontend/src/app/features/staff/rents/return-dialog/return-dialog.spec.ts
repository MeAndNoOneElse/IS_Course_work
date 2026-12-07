import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';

import { ReturnRentDialog } from './return-dialog';
import {
  AHEAD_API,
  findButtonByText,
  provideAheadProviders,
} from '../../../../../testing/ahead-page-harness';
import { rentFixture } from '../../../../../testing/fixtures';

/** fixes #16: досрочный возврат — ранний флаг уходит в API, сумма показывается после. */
describe('ReturnRentDialog (fixes #16)', () => {
  let fixture: ComponentFixture<ReturnRentDialog>;
  let http: HttpTestingController;

  function bodyRoot(): HTMLElement {
    return document.body;
  }

  async function create(state: 'ACTIVE' | 'OVERDUE'): Promise<void> {
    TestBed.configureTestingModule({
      imports: [ReturnRentDialog],
      providers: provideAheadProviders([]),
    });
    fixture = TestBed.createComponent(ReturnRentDialog);
    http = TestBed.inject(HttpTestingController);
    fixture.componentRef.setInput('rent', rentFixture({ id: 51, state }));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  afterEach(() => {
    try {
      http?.verify();
    } finally {
      TestBed.resetTestingModule();
    }
    fixture?.destroy();
    document.body.innerHTML = '';
  });

  /** После успешного возврата стор перезагружает список аренд. */
  function flushStoreReload(): void {
    http
      .match((request) => request.method === 'GET' && request.url === `${AHEAD_API}/rents`)
      .forEach((request) => request.flush({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 1 }));
  }

  it('offers early return only for an ACTIVE rent', async () => {
    await create('ACTIVE');

    expect(bodyRoot().querySelector<HTMLInputElement>('#return-early')).not.toBeNull();
  });

  it('hides early return for an OVERDUE rent', async () => {
    await create('OVERDUE');

    expect(bodyRoot().querySelector<HTMLInputElement>('#return-early')).toBeNull();
  });

  it('sends earlyReturn: true when the checkbox is set', async () => {
    await create('ACTIVE');

    const early = bodyRoot().querySelector<HTMLInputElement>('#return-early')!;
    early.checked = true;
    early.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();

    findButtonByText(bodyRoot(), 'Принять возврат')?.click();
    fixture.detectChanges();

    const request = http.expectOne(
      (req) => req.method === 'POST' && req.url === `${AHEAD_API}/rents/51/return`,
    );
    expect(request.request.body).toMatchObject({ damaged: false, earlyReturn: true });
    request.flush({ id: 51, state: 'COMPLETED', inventoryState: 'AVAILABLE', paidPrice: 750.0 });
    flushStoreReload();
    await fixture.whenStable();
    fixture.detectChanges();
  });

  it('sends a normal return without the early flag', async () => {
    await create('ACTIVE');

    findButtonByText(bodyRoot(), 'Принять возврат')?.click();
    fixture.detectChanges();

    const request = http.expectOne(
      (req) => req.method === 'POST' && req.url === `${AHEAD_API}/rents/51/return`,
    );
    expect(request.request.body).toEqual({ damaged: false, description: null, earlyReturn: false });
    request.flush({ id: 51, state: 'COMPLETED', inventoryState: 'AVAILABLE', paidPrice: 3000.0 });
    flushStoreReload();
    await fixture.whenStable();
    fixture.detectChanges();
  });
});
