import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, provideRouter, convertToParamMap, Router } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { RouterLink } from '@angular/router';
import { RepairDetailPage } from './repair-detail-page';
import {
  AHEAD_API,
  AheadDummyPage,
  createPage,
  findButtonByText,
  bodyRoot,
  rootText,
} from '../../../../testing/ahead-page-harness';
import {
  employeeTokenFixture,
  repairFixture,
} from '../../../../testing/fixtures';

const routes: Array<{ path: string; component: unknown }> = [
  { path: 'app/repairs/:id', component: AheadDummyPage },
  { path: 'app/repairs', component: AheadDummyPage },
  { path: 'app/inventory/:id', component: AheadDummyPage },
  { path: 'forbidden', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

const routeStub = {
  snapshot: { paramMap: convertToParamMap({ id: '61' }) },
  paramMap: of(convertToParamMap({ id: '61' })),
};

// Guard: сохранение решения по заявке — Module M7, fixes #19 (и #1 — цена попадает в PATCH).
describe('RepairDetailPage decision (guard)', () => {
  let fixture: ComponentFixture<RepairDetailPage>;
  let http: HttpTestingController;

  function create(): void {
    fixture = createPage(RepairDetailPage, [
      provideRouter(routes as never),
      { provide: ActivatedRoute, useValue: routeStub },
    ]);
    TestBed.inject(SessionService).applyTokenResponse(employeeTokenFixture());
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
  }

  afterEach(() => {
    http.verify();
    fixture?.destroy();
    document.body.innerHTML = '';
  });

  function loadRepair(): void {
    http
      .expectOne(
        (request) => request.method === 'GET' && request.url === `${AHEAD_API}/repair-requests/61`,
      )
      .flush(repairFixture({ id: 61, status: 'PENDING', price: 0 }));
    http
      .expectOne((request) => request.url === `${AHEAD_API}/repair-centers`)
      .flush([{ id: 1, address: 'Ремонтный двор, 2' }]);
  }

  it('renders the "Сохранить" button in the decision block', async () => {
    create();
    loadRepair();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(findButtonByText(bodyRoot(), 'Сохранить')).not.toBeNull();
  });

  it('PATCHes price and status after Save and refreshes the badge', async () => {
    create();
    loadRepair();
    await fixture.whenStable();
    fixture.detectChanges();

    const price = bodyRoot().querySelector<HTMLInputElement>('#repair-price')!;
    price.value = '1000';
    price.dispatchEvent(new Event('input', { bubbles: true }));
    fixture.detectChanges();

    const select = bodyRoot().querySelector<HTMLSelectElement>('#repair-status')!;
    select.selectedIndex = 1;
    select.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();

    findButtonByText(bodyRoot(), 'Сохранить')?.click();
    fixture.detectChanges();

    const patch = http.expectOne(
      (request) => request.method === 'PATCH' && request.url === `${AHEAD_API}/repair-requests/61`,
    );
    expect(patch.request.body).toMatchObject({ price: 1000 });
    patch.flush(repairFixture({ id: 61, status: 'IN_PROGRESS', price: 1000 }));
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('В работе');
  });
});
