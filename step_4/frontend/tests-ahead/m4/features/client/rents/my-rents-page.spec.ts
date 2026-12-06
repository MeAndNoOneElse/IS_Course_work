import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';

import { SessionService } from '@core/auth/session.service';
import { MyRentsPage } from './my-rents-page';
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
  clientUserFixture,
  pageFixture,
  problem403Fixture,
  problem404Fixture,
  rentFixture,
  tokenResponseFixture,
} from '../../../../_shared4/ahead45-fixtures';

const routes = [
  { path: 'my/rents', component: AheadDummyPage },
  { path: 'my/rents/:id', component: AheadDummyPage },
  { path: 'search', component: AheadDummyPage },
  { path: 'forbidden', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

// Covers FR-UI-CRNT-01, PLAYBOOK §8 M4, Module M4.
describe('MyRentsPage', () => {
  let fixture: ComponentFixture<MyRentsPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  function create(): void {
    TestBed.configureTestingModule({
      imports: [MyRentsPage],
      providers: provideAheadProviders([provideRouter(routes)]),
    });
    TestBed.inject(SessionService).applyTokenResponse(
      tokenResponseFixture({ user: clientUserFixture() }),
    );
    fixture = TestBed.createComponent(MyRentsPage);
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  }

  function listRequest() {
    return http.expectOne((req) => req.url === `${AHEAD_API}/rents/my`);
  }

  function flushPage(): void {
    listRequest().flush(
      pageFixture(
        [
          rentFixture({
            id: 51,
            typeName: 'Горные лыжи',
            spotAddress: 'ул. Горная, 1',
            state: 'OVERDUE',
            durationHours: 4,
            startAt: '2026-12-10T10:00:00',
            dueAt: '2026-12-10T14:00:00',
          }),
        ],
        { totalElements: 57, totalPages: 3 },
      ),
    );
  }

  afterEach(() => {
    http.verify();
  });

  it('loads the client rents with duration/dates and the OVERDUE badge', async () => {
    create();
    flushPage();
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('Горные лыжи');
    expect(text).toContain('ул. Горная, 1');
    expect(text).toContain('4 ч');
    expect(text).toContain('10.12.2026');
    expect(text).toContain('Просрочена');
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

    const req = listRequest();
    expect(req.request.params.get('page')).toBe('1');
    req.flush(pageFixture([rentFixture({ id: 52 })], { page: 1, totalElements: 57 }));
  });

  it('filters by state through the API', async () => {
    create();
    flushPage();
    await fixture.whenStable();
    fixture.detectChanges();

    choosePrimeOption(fixture, 'state', 'Просрочена');

    const req = listRequest();
    expect(req.request.params.get('state')).toBe('OVERDUE');
    req.flush(pageFixture([], { totalElements: 0 }));
  });

  it('shows the empty CTA when there are no rents', async () => {
    create();
    listRequest().flush(pageFixture([], { totalElements: 0, totalPages: 0 }));
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('Пока нет аренд');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Найти инвентарь')).not.toBeNull();
  });

  it('opens /my/rents/:id from a row', async () => {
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
    ).toContain('/my/rents/51');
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

  it('renders a not-found state on 404', async () => {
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
