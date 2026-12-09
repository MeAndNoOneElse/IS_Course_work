import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { RepairDetailPage } from './repair-detail-page';
import { AHEAD_API, AheadDummyPage, createPage, findButtonByText, rootText } from '../../../../_shared6/ahead67-harness';
import {
  employeeTokenFixture,
  managerTokenFixture,
  problem403Fixture,
  problem404Fixture,
  repairFixture,
} from '../../../../_shared6/ahead67-fixtures';

const routes = [
  { path: 'app/repairs/:id', component: AheadDummyPage },
  { path: 'app/inventory/:id', component: AheadDummyPage },
  { path: 'forbidden', component: AheadDummyPage },
];
const routeStub = {
  snapshot: { paramMap: convertToParamMap({ id: '61' }) },
  paramMap: of(convertToParamMap({ id: '61' })),
};

describe('RepairDetailPage', () => {
  let fixture: ComponentFixture<RepairDetailPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;

  function create(manager = false): void {
    fixture = createPage(RepairDetailPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
    ]);
    TestBed.inject(SessionService).applyTokenResponse(
      manager ? managerTokenFixture() : employeeTokenFixture(),
    );
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
  }

  afterEach(() => http.verify());

  it('renders fields and the complete button for PENDING', async () => {
    create(false);
    http
      .expectOne(`${AHEAD_API}/repair-requests/61`)
      .flush(repairFixture({ id: 61, status: 'PENDING', description: 'Скол' }));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Скол');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Завершить ремонт')).not.toBeNull();
  });

  it('shows manager write-off/purchase links', async () => {
    create(true);
    http.expectOne(`${AHEAD_API}/repair-requests/61`).flush(repairFixture({ id: 61 }));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Списать предмет');
    expect(rootText(fixture)).toContain('Закупить');
  });

  it('shows not found on 404', async () => {
    create(false);
    http.expectOne(`${AHEAD_API}/repair-requests/61`).flush(problem404Fixture(), {
      status: 404,
      statusText: 'Not Found',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toMatch(/не найдена/i);
  });

  it('redirects on 403', async () => {
    create(false);
    http.expectOne(`${AHEAD_API}/repair-requests/61`).flush(problem403Fixture(), {
      status: 403,
      statusText: 'Forbidden',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(JSON.stringify(navigate.mock.calls)).toContain('/forbidden');
  });
});
