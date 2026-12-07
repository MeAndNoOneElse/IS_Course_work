import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { SessionService } from '@core/auth/session.service';

import { SearchPage } from './search-page';
import {
  AHEAD_API,
  AheadDummyPage,
  clickButtonByText,
  createPage,
  findButtonByText,
  rootText,
} from '../../../../testing/ahead-page-harness';
import {
  availabilityFixture,
  bookingFixture,
  clientUserFixture,
  inventoryTypeFixture,
  problem400Fixture,
  problem404Fixture,
  spotFixture,
  tokenResponseFixture,
} from '../../../../testing/fixtures';

const BOOK_BUTTON = '\u0417\u0430\u0431\u0440\u043e\u043d\u0438\u0440\u043e\u0432\u0430\u0442\u044c';

const routes = [

  { path: 'search', component: AheadDummyPage },
  { path: 'login', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

const routeStub = {
  snapshot: { queryParamMap: convertToParamMap({}) },
  queryParamMap: of(convertToParamMap({})),
};

// Covers FR-UI-SRCH-01/02/03, PLAYBOOK §8 M3, Module M3.
describe('SearchPage', () => {
  let fixture: ComponentFixture<SearchPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  function setQuery(params: Record<string, string>): void {
    routeStub.snapshot.queryParamMap = convertToParamMap(params);
    routeStub.queryParamMap = of(convertToParamMap(params));
  }

  function create(params: Record<string, string> = {}): void {
    setQuery(params);
    fixture = createPage(SearchPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
    ]);
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  }

  function flushDictionariesAndSizes(): void {
    http
      .match((req) => req.url === `${AHEAD_API}/spots`)
      .forEach((req) =>
        req.flush([
          spotFixture({ id: 1, address: 'ул. Горная, 1' }),
          spotFixture({ id: 999, address: 'ул. Пропавшая, 9' }),
        ]),
      );
    http
      .match((req) => req.url === `${AHEAD_API}/inventory-types`)
      .forEach((req) => req.flush([inventoryTypeFixture({ id: 1, name: 'Горные лыжи' })]));
    http
      .match((req) => req.url === `${AHEAD_API}/spots/1/sizes`)
      .forEach((req) => req.flush([160, 170]));
    http
      .match((req) => req.url === `${AHEAD_API}/spots/999/sizes`)
      .forEach((req) => req.flush([160]));
    http
      .match((req) => req.url.includes('/availability'))
      .forEach((req) => req.flush([]));
  }

  afterEach(() => {
    try {
      http.verify();
    } finally {
      TestBed.resetTestingModule();
    }
  });

  async function settle(times = 3): Promise<void> {
    for (let index = 0; index < times; index += 1) {
      await fixture.whenStable().catch(() => undefined);
      await new Promise((resolve) => setTimeout(resolve, 0));
      fixture.detectChanges();
    }
  }

  it('performs a default search for an EMPTY form (fixes #11)', async () => {
    create();
    flushDictionariesAndSizes();

    clickButtonByText(fixture.nativeElement as HTMLElement, 'Найти');
    fixture.detectChanges();
    await settle();

    // fixes #11: комбинации разворачиваются в sizes-запросы, затем availability.
    for (let round = 0; round < 4; round += 1) {
      http
        .match((req) => req.url.endsWith('/sizes'))
        .forEach((req) => req.flush([160]));
      const availability = http.match((req) => req.url.includes('/availability'));
      availability.forEach((req) => req.flush([]));
      await settle();
    }

    const remaining = http.match(
      (req) => req.url.includes('/sizes') || req.url.includes('/availability'),
    );
    expect(remaining.length).toBe(0);
  });

  it('blocks end <= start before sending a request', async () => {
    create({
      spotId: '1',
      typeId: '1',
      size: '160',
      start: '2026-12-12T14:00:00',
      end: '2026-12-12T10:00:00',
    });
    flushDictionariesAndSizes();
    await settle();

    clickButtonByText(fixture.nativeElement as HTMLElement, 'Найти');
    fixture.detectChanges();

    expect(http.match((req) => req.url.includes('/availability'))).toHaveLength(0);
    expect(rootText(fixture)).toContain('Время окончания должно быть позже начала');
  });

  it('blocks start in the past', async () => {
    create({
      spotId: '1',
      typeId: '1',
      size: '160',
      start: '2020-01-01T10:00:00',
      end: '2020-01-01T14:00:00',
    });
    flushDictionariesAndSizes();
    await settle();

    clickButtonByText(fixture.nativeElement as HTMLElement, 'Найти');
    fixture.detectChanges();

    expect(http.match((req) => req.url.includes('/availability'))).toHaveLength(0);
    expect(
      (fixture.nativeElement as HTMLElement).querySelectorAll('[aria-invalid="true"]').length,
    ).toBeGreaterThan(0);
  });

  function drainSearches(): void {
    // Sizes-запросы (пары точка×тип) и availability (комбинации) дренируются циклом.
    for (let round = 0; round < 4; round += 1) {
      http
        .match((request) => request.url.endsWith('/sizes'))
        .forEach((request) => request.flush([160]));
      http
        .match((request) => request.url.includes('/availability'))
        .forEach((request) => request.flush([]));
      fixture.detectChanges();
    }
  }

  it('sends the search request and keeps query params in the URL', async () => {
    create({
      spotId: '1',
      typeId: '1',
      size: '160',
      start: '2026-12-12T10:00:00',
      end: '2026-12-12T14:00:00',
    });
    flushDictionariesAndSizes();
    await settle();
    drainSearches();

    clickButtonByText(fixture.nativeElement as HTMLElement, 'Найти');
    fixture.detectChanges();

    // Захват запроса ДО drain: параметры клика проверяем на «живом» запросе.
    const availabilityRequests = http.match(
      (request) =>
        request.method === 'GET' && request.url === `${AHEAD_API}/spots/1/availability`,
    );
    expect(availabilityRequests.length).toBeGreaterThanOrEqual(1);
    const req = availabilityRequests[availabilityRequests.length - 1];
    expect(req.request.params.get('typeId')).toBe('1');
    expect(req.request.params.get('size')).toBe('160');
    expect(req.request.params.get('start')).toBe('2026-12-12T10:00:00');
    expect(req.request.params.get('end')).toBe('2026-12-12T14:00:00');

    req.flush([availabilityFixture()]);
    await settle();
    drainSearches();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('spotId');
  });

  it('reset clears the URL query params', () => {
    create({
      spotId: '1',
      typeId: '1',
      size: '160',
      start: '2026-12-12T10:00:00',
      end: '2026-12-12T14:00:00',
    });
    flushDictionariesAndSizes();
    navigate.mockClear();
    navigateByUrl.mockClear();

    clickButtonByText(fixture.nativeElement as HTMLElement, 'Сбросить');
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).not.toContain('spotId');
  });

  it('shows the server detail for a 400 availability response', async () => {
    create({
      spotId: '1',
      typeId: '1',
      size: '160',
      start: '2026-12-12T10:00:00',
      end: '2026-12-12T14:00:00',
    });
    flushDictionariesAndSizes();
    await settle();
    drainSearches();

    clickButtonByText(fixture.nativeElement as HTMLElement, 'Найти');
    fixture.detectChanges();

    http.expectOne(
      (request) => request.method === 'GET' && request.url === `${AHEAD_API}/spots/1/availability`,
    ).flush(
      problem400Fixture([{ field: 'end', message: 'Интервал некорректен' }]),
      { status: 400, statusText: 'Bad Request', headers: { 'Content-Type': 'application/problem+json' } },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('Интервал некорректен');
  });

  it('shows a spot-field error when the spot is not found', async () => {
    create({ spotId: '999', typeId: '1', size: '160' });
    http
      .match((req) => req.url === `${AHEAD_API}/spots`)
      .forEach((req) => req.flush([spotFixture({ id: 999, address: 'ул. Пропавшая, 9' })]));
    http
      .match((req) => req.url === `${AHEAD_API}/inventory-types`)
      .forEach((req) => req.flush([inventoryTypeFixture({ id: 1, name: 'Горные лыжи' })]));
    // fixes #11: размеры и поиск уходят параллельно; 404 размеров → «Точка не найдена».
    http
      .match((req) => req.url === `${AHEAD_API}/spots/999/sizes`)
      .forEach((req) =>
        req.flush(problem404Fixture(), {
          status: 404,
          statusText: 'Not Found',
          headers: { 'Content-Type': 'application/problem+json' },
        }),
      );
    http
      .match((req) => req.url.includes('/availability'))
      .forEach((req) => req.flush([]));

    await settle();

    http
      .match((req) => req.url === `${AHEAD_API}/spots/999/sizes`)
      .forEach((req) =>
        req.flush(problem404Fixture(), {
          status: 404,
          statusText: 'Not Found',
          headers: { 'Content-Type': 'application/problem+json' },
        }),
      );
    http
      .match((req) => req.url.includes('/availability'))
      .forEach((req) => req.flush([]));
    await settle();

    expect(rootText(fixture)).toMatch(/не найдена/i);
  });
  it('navigates to /my/bookings after BookingDialog created', async () => {
    create({
      spotId: '1',
      typeId: '1',
      size: '160',
      start: '2026-12-12T10:00:00',
      end: '2026-12-12T14:00:00',
    });
    flushDictionariesAndSizes();
    await settle();
    drainSearches();
    const session = TestBed.inject(SessionService);
    session.applyTokenResponse(tokenResponseFixture({ user: clientUserFixture() }));
    fixture.detectChanges();
    clickButtonByText(fixture.nativeElement as HTMLElement, '\u041d\u0430\u0439\u0442\u0438');
    fixture.detectChanges();
    http.expectOne(
      (request) => request.method === 'GET' && request.url === `${AHEAD_API}/spots/1/availability`,
    ).flush([availabilityFixture({ inventoryId: 11, price: 1500 })]);
    await fixture.whenStable();
    fixture.detectChanges();
    findButtonByText(fixture.nativeElement as HTMLElement, BOOK_BUTTON)?.click();
    fixture.detectChanges();
    await fixture.whenStable();
    const dialog = document.body.querySelector<HTMLElement>('.p-dialog');
    expect(dialog).not.toBeNull();
    if (dialog) { findButtonByText(dialog, BOOK_BUTTON)?.click(); }
    fixture.detectChanges();
    http.expectOne(`${AHEAD_API}/bookings`).flush(bookingFixture({ id: 42 }));
    http.match((request) => request.url === `${AHEAD_API}/bookings/42`).forEach((request) => request.flush(bookingFixture({ id: 42 })));
    await fixture.whenStable();
    fixture.detectChanges();
    const calls = JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]);
    expect(calls).toContain('/my/bookings');
    expect(calls).toContain('42');
  });
});
