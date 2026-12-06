import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';

import { SessionService } from '@core/auth/session.service';
import { LandingPage } from './landing-page';
import {
  AHEAD_API,
  AheadDummyPage,
  createPage,
  findButtonByText,
  flushDictionaries,
  rootText,
} from '../../../../_shared/ahead-page-harness';
import {
  employeeTokenFixture,
  inventoryTypeFixture,
  problemFixture,
  spotFixture,
  stockSummaryFixture,
} from '../../../../_shared/ahead-fixtures';

const routes = [
  { path: '', component: AheadDummyPage, pathMatch: 'full' as const },
  { path: 'search', component: AheadDummyPage },
  { path: 'app', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

// Covers FR-UI-CAT-01/05, PLAYBOOK §8 M3, Module M3.
describe('LandingPage', () => {
  let fixture: ComponentFixture<LandingPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  function create(): void {
    fixture = createPage(LandingPage, [provideRouter(routes)]);
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  }

  function flushStockError(): void {
    http.match((req) => req.url === `${AHEAD_API}/stock-summary`).forEach((req) =>
      req.flush(problemFixture({ status: 500, code: 'INTERNAL_ERROR' }), {
        status: 500,
        statusText: 'Server Error',
        headers: { 'Content-Type': 'application/problem+json' },
      }),
    );
    http.match((req) => req.url === `${AHEAD_API}/spots`).forEach((req) => req.flush([spotFixture()]));
    http
      .match((req) => req.url === `${AHEAD_API}/inventory-types`)
      .forEach((req) => req.flush([inventoryTypeFixture()]));
  }

  afterEach(() => {
    http.verify();
  });

  it('renders stock summary, spots, and inventory types as three independent blocks', async () => {
    create();
    flushDictionaries(http, {
      stock: [
        stockSummaryFixture({
          spotAddress: 'ул. Горная, 1',
          typeName: 'Горные лыжи',
          size: 160,
          availableCount: 3,
        }),
      ],
      spots: [spotFixture({ id: 1, address: 'ул. Горная, 1' })],
      types: [inventoryTypeFixture({ id: 1, name: 'Горные лыжи' })],
    });
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('ул. Горная, 1');
    expect(text).toContain('Горные лыжи');
    expect(text).toContain('160');
    expect(text).toContain('Доступно сейчас, без учёта броней на будущие даты');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Найти инвентарь')).not.toBeNull();
  });

  it('does not let a stock-summary error break the spots/types blocks', async () => {
    create();
    flushStockError();
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('Не удалось выполнить операцию');
    expect(text).toContain('ул. Горная, 1');
    expect(text).toContain('Горные лыжи');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Повторить')).not.toBeNull();
  });

  it('renders the empty state when all three blocks are empty', async () => {
    create();
    flushDictionaries(http, { stock: [], spots: [], types: [] });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('Пока нет данных');
  });

  it('CTA "Найти инвентарь" navigates to /search', async () => {
    create();
    flushDictionaries(http);
    await fixture.whenStable();
    fixture.detectChanges();

    findButtonByText(fixture.nativeElement as HTMLElement, 'Найти инвентарь')?.click();
    fixture.detectChanges();

    expect(JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls])).toContain('/search');
  });

  it('shows the staff shortcut for staff and navigates to /app', async () => {
    create();
    const session = TestBed.inject(SessionService);
    session.applyTokenResponse(employeeTokenFixture());
    fixture.detectChanges();
    flushDictionaries(http);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('В служебную часть');
    findButtonByText(fixture.nativeElement as HTMLElement, 'В служебную часть')?.click();
    fixture.detectChanges();

    expect(JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls])).toContain('/app');
  });
});
