import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { NotificationsPage } from './notifications-page';
import { AHEAD_API, AheadDummyPage, createPage, findButtonByText, rootText } from '../../../../_shared8/ahead89-harness';
import {
  employeeTokenFixture,
  managerTokenFixture,
  notificationFixture,
  pageFixture,
} from '../../../../_shared8/ahead89-fixtures';

const routes = [
  { path: 'app/notifications', component: AheadDummyPage },
];
const routeStub = {
  snapshot: { queryParamMap: convertToParamMap({}) },
  queryParamMap: of(convertToParamMap({})),
};

describe('NotificationsPage', () => {
  let fixture: ComponentFixture<NotificationsPage>;
  let http: HttpTestingController;

  function create(manager: boolean, unreadOnly = false): void {
    const query = unreadOnly ? { unreadOnly: 'true' } : {};
    routeStub.snapshot.queryParamMap = convertToParamMap(query);
    routeStub.queryParamMap = of(convertToParamMap(query));
    fixture = createPage(NotificationsPage, [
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
    return http.expectOne((req) => req.url === `${AHEAD_API}/notifications`);
  }

  afterEach(() => http.verify());

  it('renders notifications and unreadOnly query', async () => {
    create(false, true);
    const req = listRequest();
    expect(req.request.params.get('unreadOnly')).toBe('true');
    req.flush(pageFixture([notificationFixture()], { totalElements: 1 }));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Появилась новая бронь');
  });

  it('marks one notification read', async () => {
    create(false);
    listRequest().flush(pageFixture([notificationFixture({ id: 81, isRead: false })]));
    await fixture.whenStable();
    fixture.detectChanges();
    findButtonByText(fixture.nativeElement as HTMLElement, 'Прочитать')?.click();
    fixture.detectChanges();
    const req = http.expectOne(`${AHEAD_API}/notifications/81/read`);
    expect(req.request.method).toBe('POST');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('marks all notifications read', async () => {
    create(false);
    listRequest().flush(pageFixture([notificationFixture()]));
    await fixture.whenStable();
    fixture.detectChanges();
    findButtonByText(fixture.nativeElement as HTMLElement, 'Прочитать все')?.click();
    fixture.detectChanges();
    const req = http.expectOne(`${AHEAD_API}/notifications/read-all`);
    expect(req.request.method).toBe('POST');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('shows manager-only create button', async () => {
    create(true);
    listRequest().flush(pageFixture([]));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Создать уведомление')).not.toBeNull();
  });

  it('shows empty state', async () => {
    create(false);
    listRequest().flush(pageFixture([], { totalElements: 0 }));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Уведомлений нет');
  });
});
