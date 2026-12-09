import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';

import { SessionService } from '@core/auth/session.service';
import { OverviewPage } from './overview-page';
import {
  AHEAD_API,
  AheadDummyPage,
  createPage,
  provideAheadProviders,
  rootText,
} from '../../../../testing/ahead-page-harness';
import {
  employeeTokenFixture,
  forecastItemFixture,
  dashboardFixture,
  managerTokenFixture,
  notificationFixture,
  pageFixture,
  rentFixture,
  repairFixture,
  spotFixture,
  stockSummaryFixture,
} from '../../../../testing/fixtures';

const routes = [
  { path: '**', component: AheadDummyPage },
];

/**
 * fixes #5/#6/#7/#20: у менеджера — статистика точки (загруженность, доходы,
 * расходы, сдано), прогноз перегруза и карточки-ссылки; у сотрудника оставлены
 * только его рабочие панели.
 */
describe('OverviewPage (fixes #5, #6/#7)', () => {
  let fixture: ComponentFixture<OverviewPage>;
  let http: HttpTestingController;

  function createAs(token: ReturnType<typeof managerTokenFixture>): void {
    TestBed.configureTestingModule({
      imports: [OverviewPage],
      providers: [provideRouter(routes), ...provideAheadProviders([])],
    });
    TestBed.inject(SessionService).applyTokenResponse(token);
    fixture = TestBed.createComponent(OverviewPage);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  }

  function flushCommon(): void {
    http
      .match((request) => request.url === `${AHEAD_API}/spots`)
      .forEach((request) => request.flush([spotFixture({ id: 1 })]));
    http
      .match((request) => request.url.includes('/analytics/dashboard'))
      .forEach((request) => request.flush(dashboardFixture()));
    http
      .match((request) => request.url.includes('/analytics/forecast'))
      .forEach((request) => request.flush([forecastItemFixture({ amount: 30 })]));
    http
      .match((request) => request.url.includes('/stock-summary'))
      .forEach((request) => request.flush([stockSummaryFixture({ availableCount: 5 })]));
    http
      .match((request) => request.url === `${AHEAD_API}/notifications/unread-count`)
      .forEach((request) => request.flush({ count: 3 }));
    http
      .match(
        (request) =>
          request.url === `${AHEAD_API}/notifications` &&
          request.params.get('unreadOnly') === 'true',
      )
      .forEach((request) =>
        request.flush(
          pageFixture([
            notificationFixture({ id: 81, message: 'Проверьте заявку на ремонт' }),
          ]),
        ),
      );
  }

  function flushLatestUnread(): void {
    http
      .match(
        (request) =>
          request.url === `${AHEAD_API}/notifications` &&
          request.params.get('unreadOnly') === 'true',
      )
      .forEach((request) => request.flush(pageFixture([
        notificationFixture({ id: 81, message: 'Проверьте заявку на ремонт' }),
      ])));
    http
      .match((request) => request.url === `${AHEAD_API}/notifications/unread-count`)
      .forEach((request) => request.flush({ count: 2 }));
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

  it('manager sees spot statistics instead of bookings/rents mini lists (fixes #5)', async () => {
    createAs(managerTokenFixture());
    flushCommon();
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('Загруженность инвентаря');
    expect(text).toContain('Доходы за месяц');
    expect(text).toContain('Расходы за месяц');
    expect(text).toContain('Сдано инвентаря');
    expect(text).not.toContain('Брони на 7 дней');
    expect(text).not.toContain('Активные аренды');
    expect(text).not.toContain('Просроченные аренды');
  });

  it('manager sees transfer/forecast cards on the overview (fixes #6/#7)', async () => {
    createAs(managerTokenFixture());
    flushCommon();
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('Прогноз загрузки');
    expect(text).toContain('Потребность в перевозке');
    expect(text).toContain('Ожидаемый перегруз');
  });

  it('overload verdict compares peak forecast demand to stock (fixes #5)', async () => {
    createAs(managerTokenFixture());
    flushCommon();
    await fixture.whenStable();
    fixture.detectChanges();

    // Прогноз на пик 30/день против 5 свободных предметов.
    expect(rootText(fixture)).toContain('Возможен перегруз в пиковые дни');
  });

  it('employee keeps the overdue rents panel and gets no analytics cards', async () => {
    createAs(employeeTokenFixture());
    http
      .match(
        (request) =>
          request.method === 'GET' && request.params.get('state') === 'OVERDUE',
      )
      .forEach((request) => request.flush(pageFixture([rentFixture({ state: 'OVERDUE' })])));
    http
      .match((request) => request.url.includes('/repair-requests'))
      .forEach((request) => request.flush(pageFixture([repairFixture()])));
    http
      .match((request) => request.url === `${AHEAD_API}/notifications/unread-count`)
      .forEach((request) => request.flush({ count: 1 }));
    http
      .match(
        (request) =>
          request.url === `${AHEAD_API}/notifications` &&
          request.params.get('unreadOnly') === 'true',
      )
      .forEach((request) =>
        request.flush(
          pageFixture([notificationFixture({ id: 82, message: 'Закройте аренду' })]),
        ),
      );
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('Просроченные аренды');
    expect(text).not.toContain('Прогноз загрузки');
    expect(text).not.toContain('Загруженность инвентаря');
    expect(text).toContain('Закройте аренду');
  });

  it('marks a latest notification read right from the overview (fixes #6)', async () => {
    createAs(managerTokenFixture());
    flushCommon();
    await fixture.whenStable();
    fixture.detectChanges();

    const readButton = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('button'),
    ).find((button) => (button.textContent ?? '').includes('Прочитать'));
    expect(readButton).toBeDefined();
    readButton?.click();
    fixture.detectChanges();

    const read = http.expectOne(
      (request) =>
        request.method === 'POST' && request.url === `${AHEAD_API}/notifications/81/read`,
    );
    read.flush(null);
    flushLatestUnread();
    await fixture.whenStable();
    fixture.detectChanges();
  });
});
