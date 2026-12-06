import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { EmployeesPage } from './employees-page';
import { AHEAD_API, AheadDummyPage, createPage, findButtonByText, rootText } from '../../../../_shared10/ahead1011-harness';
import { employeeFixture, managerTokenFixture, pageFixture } from '../../../../_shared10/ahead1011-fixtures';

const routes = [{ path: 'app/admin/employees', component: AheadDummyPage }];
const routeStub = {
  snapshot: { queryParamMap: convertToParamMap({}) },
  queryParamMap: of(convertToParamMap({})),
};

describe('EmployeesPage', () => {
  let fixture: ComponentFixture<EmployeesPage>;
  let http: HttpTestingController;

  function create(): void {
    fixture = createPage(EmployeesPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
    ]);
    TestBed.inject(SessionService).applyTokenResponse(managerTokenFixture());
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
  }

  afterEach(() => http.verify());

  it('renders list and manager create button', async () => {
    create();
    http.match((req) => req.url === `${AHEAD_API}/employees`).forEach((req) =>
      req.flush(pageFixture([employeeFixture()], { totalElements: 1 })),
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Пётр Кассиров');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Добавить сотрудника')).not.toBeNull();
  });

  it('shows empty state', async () => {
    create();
    http.match((req) => req.url === `${AHEAD_API}/employees`).forEach((req) =>
      req.flush(pageFixture([], { totalElements: 0 })),
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Сотрудники не найдены');
  });
});
