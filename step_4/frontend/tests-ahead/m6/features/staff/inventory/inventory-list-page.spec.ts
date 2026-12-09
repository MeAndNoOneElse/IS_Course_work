import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { InventoryListPage } from './inventory-list-page';
import {
  AHEAD_API,
  AheadDummyPage,
  createPage,
  provideAheadProviders,
  rootText,
} from '../../../../_shared6/ahead67-harness';
import {
  employeeTokenFixture,
  inventoryFixture,
  managerTokenFixture,
  pageFixture,
  problem400Fixture,
} from '../../../../_shared6/ahead67-fixtures';

const routes = [
  { path: 'app/inventory', component: AheadDummyPage },
  { path: 'app/inventory/:id', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];
const routeStub = {
  snapshot: { queryParamMap: convertToParamMap({}) },
  queryParamMap: of(convertToParamMap({})),
};

describe('InventoryListPage', () => {
  let fixture: ComponentFixture<InventoryListPage>;
  let http: HttpTestingController;

  function create(manager: boolean, query: Record<string, string> = {}): void {
    routeStub.snapshot.queryParamMap = convertToParamMap(query);
    routeStub.queryParamMap = of(convertToParamMap(query));
    fixture = createPage(InventoryListPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
    ]);
    TestBed.inject(SessionService).applyTokenResponse(
      manager ? managerTokenFixture() : employeeTokenFixture(),
    );
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
  }

  function listRequest() {
    return http.expectOne((req) => req.url === `${AHEAD_API}/inventory`);
  }

  afterEach(() => http.verify());

  it('does not send spotId for EMPLOYEE and renders inventory', async () => {
    create(false, { spotId: '1', state: 'NEEDS_REPAIR', typeId: '1', itemSize: '160', search: 'лыжи' });
    const req = listRequest();
    expect(req.request.params.has('spotId')).toBe(false);
    expect(req.request.params.get('state')).toBe('NEEDS_REPAIR');
    expect(req.request.params.get('typeId')).toBe('1');
    expect(req.request.params.get('itemSize')).toBe('160');
    expect(req.request.params.get('search')).toBe('лыжи');
    req.flush(pageFixture([inventoryFixture({ state: 'NEEDS_REPAIR' })], { totalElements: 1 }));

    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Требует ремонта');
  });

  it('sends spotId for MANAGER', () => {
    create(true, { spotId: '1' });
    http.match((req) => req.url === `${AHEAD_API}/spots`).forEach((req) => req.flush([]));
    const req = listRequest();
    expect(req.request.params.get('spotId')).toBe('1');
    req.flush(pageFixture([]));
  });

  it('shows empty state with reset CTA', async () => {
    create(false);
    listRequest().flush(pageFixture([], { totalElements: 0 }));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Инвентарь не найден');
    expect(rootText(fixture)).toContain('Сбросить фильтры');
  });

  it('shows 400 detail', async () => {
    create(false);
    listRequest().flush(problem400Fixture([{ field: 'sort', message: 'Некорректная сортировка' }]), {
      status: 400,
      statusText: 'Bad Request',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Некорректная сортировка');
  });

  it('requests the next page', async () => {
    create(false);
    listRequest().flush(pageFixture([inventoryFixture()], { totalElements: 57, totalPages: 3 }));
    await fixture.whenStable();
    fixture.detectChanges();
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.p-paginator-next')
      ?.click();
    fixture.detectChanges();
    const req = listRequest();
    expect(req.request.params.get('page')).toBe('1');
    req.flush(pageFixture([], { page: 1 }));
  });
});
