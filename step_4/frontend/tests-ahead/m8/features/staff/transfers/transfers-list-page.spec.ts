import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { TransfersListPage } from './transfers-list-page';
import { AHEAD_API, AheadDummyPage, createPage, rootText } from '../../../../_shared8/ahead89-harness';
import {
  employeeTokenFixture,
  managerTokenFixture,
  pageFixture,
  transferFixture,
} from '../../../../_shared8/ahead89-fixtures';

const routes = [
  { path: 'app/transfers', component: AheadDummyPage },
  { path: 'app/transfers/:id', component: AheadDummyPage },
];
const routeStub = {
  snapshot: { queryParamMap: convertToParamMap({}) },
  queryParamMap: of(convertToParamMap({})),
};

describe('TransfersListPage', () => {
  let fixture: ComponentFixture<TransfersListPage>;
  let http: HttpTestingController;

  function create(manager: boolean, query: Record<string, string> = {}): void {
    routeStub.snapshot.queryParamMap = convertToParamMap(query);
    routeStub.queryParamMap = of(convertToParamMap(query));
    fixture = createPage(TransfersListPage, [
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
    return http.expectOne((req) => req.url === `${AHEAD_API}/transfers`);
  }

  afterEach(() => http.verify());

  it('employee strips spot filters and shows rows', async () => {
    create(false, { senderSpotId: '1', recipientSpotId: '2', status: 'CREATED' });
    const req = listRequest();
    expect(req.request.params.has('senderSpotId')).toBe(false);
    expect(req.request.params.has('recipientSpotId')).toBe(false);
    expect(req.request.params.get('status')).toBe('CREATED');
    req.flush(pageFixture([transferFixture()], { totalElements: 1 }));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Создана');
  });

  it('manager sends spot filters', () => {
    create(true, { senderSpotId: '1' });
    http.match((req) => req.url === `${AHEAD_API}/spots`).forEach((req) => req.flush([]));
    const req = listRequest();
    expect(req.request.params.get('senderSpotId')).toBe('1');
    req.flush(pageFixture([]));
  });

  it('shows empty state and manager create button', async () => {
    create(true);
    http.match((req) => req.url === `${AHEAD_API}/spots`).forEach((req) => req.flush([]));
    listRequest().flush(pageFixture([], { totalElements: 0 }));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Перевозок нет');
    expect(rootText(fixture)).toContain('Создать перевозку');
  });
});
