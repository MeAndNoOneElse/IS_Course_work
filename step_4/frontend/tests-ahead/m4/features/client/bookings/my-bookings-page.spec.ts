import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';

import { SessionService } from '@core/auth/session.service';
import { MyBookingsPage } from './my-bookings-page';
import {
  AHEAD_API,
  AheadDummyPage,
  choosePrimeOption,
  createPage,
  findButtonByText,
  findRowByText,
  provideAheadProviders,
  rootText,
} from '../../../../_shared4/ahead45-harness';
import {
  bookingFixture,
  clientUserFixture,
  pageFixture,
  problem403Fixture,
  problem404Fixture,
  tokenResponseFixture,
} from '../../../../_shared4/ahead45-fixtures';

const routes = [
  { path: 'my/bookings', component: AheadDummyPage },
  { path: 'my/bookings/:id', component: AheadDummyPage },
  { path: 'search', component: AheadDummyPage },
  { path: 'forbidden', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

// Covers FR-UI-BKG-02, PLAYBOOK §8 M4, Module M4.
describe('MyBookingsPage', () => {
  let fixture: ComponentFixture<MyBookingsPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  function create(): void {
    TestBed.configureTestingModule({
      imports: [MyBookingsPage],
      providers: provideAheadProviders([provideRouter(routes)]),
    });
    TestBed.inject(SessionService).applyTokenResponse(
      tokenResponseFixture({ user: clientUserFixture() }),
    );
    fixture = TestBed.createComponent(MyBookingsPage);
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  }

  function listRequest() {
    return http.expectOne((req) => req.url === `${AHEAD_API}/bookings/my`);
  }

  function flushPage(total = 57): ReturnType<typeof listRequest> {
    const req = listRequest();
    req.flush(
      pageFixture(
        [
          bookingFixture({
            id: 42,
            typeName: 'Горные лыжи',
            spotAddress: 'ул. Горная, 1',
            status: 'UPCOMING',
          }),
        ],
        { page: 0, size: 20, totalElements: total, totalPages: Math.ceil(total / 20) },
      ),
    );
    return req;
  }

  afterEach(() => {
    http.verify();
  });

  it('loads the client list with documented columns and no sort param', async () => {
    create();
    const req = listRequest();
    expect(req.request.params.get('page')).toBe('0');
    expect(['10', '20', '50']).toContain(req.request.params.get('size'));
    expect(req.request.params.has('sort')).toBe(false);

    req.flush(
      pageFixture(
        [
          bookingFixture({
            id: 42,
            typeName: 'Горные лыжи',
            spotAddress: 'ул. Горная, 1',
            status: 'UPCOMING',
          }),
        ],
        { totalElements: 57, totalPages: 3 },
      ),
    );
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('Горные лыжи');
    expect(text).toContain('ул. Горная, 1');
    expect(text).toContain('Предстоит');
  });

  it('shows the page range and requests the next page', async () => {
    create();
    flushPage();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toMatch(/Показано\s+1\s*[–-]\s*(10|20)\s+из\s+57/);

    const next = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      '.p-paginator-next',
    );
    expect(next).not.toBeNull();
    next?.click();
    fixture.detectChanges();

    const nextReq = listRequest();
    expect(nextReq.request.params.get('page')).toBe('1');
    nextReq.flush(pageFixture([bookingFixture({ id: 43 })], { page: 1, totalElements: 57 }));
  });

  it('filters by status through the API', async () => {
    create();
    flushPage();
    await fixture.whenStable();
    fixture.detectChanges();

    choosePrimeOption(fixture, 'status', 'Завершена');

    const req = listRequest();
    expect(req.request.params.get('status')).toBe('FINISHED');
    req.flush(pageFixture([], { totalElements: 0 }));
  });

  it('shows the empty CTA when the client has no bookings', async () => {
    create();
    listRequest().flush(pageFixture([], { totalElements: 0, totalPages: 0 }));
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('Пока нет броней');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Найти инвентарь')).not.toBeNull();
  });

  it('opens /my/bookings/:id from a row', async () => {
    create();
    flushPage();
    await fixture.whenStable();
    fixture.detectChanges();

    const row = findRowByText(fixture.nativeElement as HTMLElement, 'Горные лыжи');
    expect(row).not.toBeNull();
    row?.click();
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('/my/bookings/42');
  });

  it('redirects to /forbidden on 403', async () => {
    create();
    listRequest().flush(problem403Fixture(), {
      status: 403,
      statusText: 'Forbidden',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('/forbidden');
  });

  it('renders a not-found state on 404 without clearing the page shell', async () => {
    create();
    listRequest().flush(problem404Fixture(), {
      status: 404,
      statusText: 'Not Found',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toMatch(/не найден/i);
  });
});
