import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { RepairsListPage } from './repairs-list-page';
import { AHEAD_API, AheadDummyPage, createPage, rootText } from '../../../../_shared6/ahead67-harness';
import {
  employeeTokenFixture,
  managerTokenFixture,
  pageFixture,
  repairFixture,
} from '../../../../_shared6/ahead67-fixtures';

const routes = [
  { path: 'app/repairs', component: AheadDummyPage },
  { path: 'app/repairs/:id', component: AheadDummyPage },
];
const routeStub = {
  snapshot: { queryParamMap: convertToParamMap({}) },
  queryParamMap: of(convertToParamMap({})),
};

describe('RepairsListPage', () => {
  let fixture: ComponentFixture<RepairsListPage>;
  let http: HttpTestingController;

  function create(manager: boolean, query: Record<string, string> = {}): void {
    routeStub.snapshot.queryParamMap = convertToParamMap(query);
    routeStub.queryParamMap = of(convertToParamMap(query));
    fixture = createPage(RepairsListPage, [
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
    return http.expectOne((req) => req.url === `${AHEAD_API}/repair-requests`);
  }

  afterEach(() => http.verify());

  it('employee strips spotId and renders price=0 as "Цена не оценена"', async () => {
    create(false, { spotId: '1', status: 'PENDING' });
    const req = listRequest();
    expect(req.request.params.has('spotId')).toBe(false);
    expect(req.request.params.get('status')).toBe('PENDING');
    req.flush(pageFixture([repairFixture({ price: 0 })], { totalElements: 1 }));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Цена не оценена');
  });

  it('manager sends spotId', () => {
    create(true, { spotId: '1' });
    http.match((req) => req.url === `${AHEAD_API}/spots`).forEach((req) => req.flush([]));
    const req = listRequest();
    expect(req.request.params.get('spotId')).toBe('1');
    req.flush(pageFixture([]));
  });

  it('shows "Заявок нет"', async () => {
    create(false);
    listRequest().flush(pageFixture([], { totalElements: 0 }));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Заявок нет');
  });
});
