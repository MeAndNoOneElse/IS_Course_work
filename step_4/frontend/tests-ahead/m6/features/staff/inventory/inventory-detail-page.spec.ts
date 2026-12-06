import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { InventoryDetailPage } from './inventory-detail-page';
import {
  AHEAD_API,
  AheadDummyPage,
  createPage,
  rootText,
} from '../../../../_shared6/ahead67-harness';
import {
  employeeTokenFixture,
  historyFixture,
  inventoryFixture,
  managerTokenFixture,
  problem403Fixture,
  problem404Fixture,
} from '../../../../_shared6/ahead67-fixtures';

const routes = [
  { path: 'app/inventory/:id', component: AheadDummyPage },
  { path: 'forbidden', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];
const routeStub = {
  snapshot: { paramMap: convertToParamMap({ id: '10' }) },
  paramMap: of(convertToParamMap({ id: '10' })),
};

describe('InventoryDetailPage', () => {
  let fixture: ComponentFixture<InventoryDetailPage>;
  let http: HttpTestingController;

  function create(manager = false): void {
    fixture = createPage(InventoryDetailPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
    ]);
    TestBed.inject(SessionService).applyTokenResponse(
      manager ? managerTokenFixture() : employeeTokenFixture(),
    );
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
  }

  function flushDetail(price = 1500): void {
    http
      .match((req) => req.url === `${AHEAD_API}/inventory/10`)
      .forEach((req) => req.flush(inventoryFixture({ id: 10, price })));
    http
      .match((req) => req.url === `${AHEAD_API}/inventory/10/history`)
      .forEach((req) => req.flush([historyFixture({ amount: null })]));
  }

  afterEach(() => http.verify());

  it('renders history and "—" for a null amount', async () => {
    create(false);
    flushDetail();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('История');
    expect(rootText(fixture)).toContain('—');
  });

  it('renders price=0 as "Цена не оценена"', async () => {
    create(false);
    flushDetail(0);
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Цена не оценена');
  });

  it('hides manager-only sections for EMPLOYEE', async () => {
    create(false);
    flushDetail();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).not.toContain('Рекомендация');
    expect(rootText(fixture)).not.toContain('Тариф');
    expect(rootText(fixture)).not.toContain('Списание');
  });

  it('shows recommendation section for MANAGER', async () => {
    create(true);
    flushDetail();
    http
      .match((req) => req.url === `${AHEAD_API}/inventory/10/repair-recommendation`)
      .forEach((req) => req.flush({}));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Рекомендация');
  });

  it('shows "Инвентарь не найден" on 404', async () => {
    create(false);
    http
      .match((req) => req.url === `${AHEAD_API}/inventory/10`)
      .forEach((req) =>
        req.flush(problem404Fixture(), {
          status: 404,
          statusText: 'Not Found',
          headers: { 'Content-Type': 'application/problem+json' },
        }),
      );
    http.match((req) => req.url.includes('/history')).forEach((req) => req.flush([]));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Инвентарь не найден');
  });

  it('redirects to /forbidden on 403', async () => {
    create(false);
    http
      .match((req) => req.url === `${AHEAD_API}/inventory/10`)
      .forEach((req) =>
        req.flush(problem403Fixture(), {
          status: 403,
          statusText: 'Forbidden',
          headers: { 'Content-Type': 'application/problem+json' },
        }),
      );
    http.match((req) => req.url.includes('/history')).forEach((req) => req.flush([]));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(TestBed.inject(Router).url).toContain('/forbidden');
  });
});
