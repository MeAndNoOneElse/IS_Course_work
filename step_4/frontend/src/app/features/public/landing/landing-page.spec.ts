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
  rootText,
} from '../../../../testing/ahead-page-harness';
import {
  availabilityFixture,
  employeeTokenFixture,
  inventoryTypeFixture,
  spotFixture,
} from '../../../../testing/fixtures';

const routes = [
  { path: '', component: AheadDummyPage, pathMatch: 'full' as const },
  { path: 'search', component: AheadDummyPage },
  { path: 'spots', component: AheadDummyPage },
  { path: 'spots/:id', component: AheadDummyPage },
  { path: 'types', component: AheadDummyPage },
  { path: 'app', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

const NBSP = '\u00A0';

// Covers fixes #1/#2/#10: лендинг — кликабельные точки, цены вместо срока эксплуатации.
describe('LandingPage', () => {
  let fixture: ComponentFixture<LandingPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  function create(manager = false): void {
    fixture = createPage(LandingPage, [provideRouter(routes)]);
    http = TestBed.inject(HttpTestingController);
    if (manager) {
      TestBed.inject(SessionService).applyTokenResponse(employeeTokenFixture());
    }
    router = TestBed.inject(Router);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  }

  function flushDictionaries(): void {
    http
      .match((request) => request.url === `${AHEAD_API}/spots`)
      .forEach((request) => request.flush([spotFixture({ id: 1, address: 'ул. Горная, 1' })]));
    http
      .match((request) => request.url === `${AHEAD_API}/inventory-types`)
      .forEach((request) =>
        request.flush([inventoryTypeFixture({ id: 1, name: 'Горные лыжи' })]),
      );
  }

  async function flushPriceCascade(): Promise<void> {
    // Каскад асинхронный: sizes → availability → …; несколько раундов с ожиданием.
    for (let round = 0; round < 3; round += 1) {
      await fixture.whenStable().catch(() => undefined);
      await Promise.resolve();
      http
        .match((request) => request.url.endsWith('/sizes'))
        .forEach((request) => request.flush([160]));
      http
        .match((request) => request.url.includes('/availability'))
        .forEach((request) => request.flush([availabilityFixture({ price: 1500 })]));
    }
    await fixture.whenStable().catch(() => undefined);
    fixture.detectChanges();
  }

  afterEach(() => {
    try {
      http.verify();
    } finally {
      TestBed.resetTestingModule();
    }
    fixture?.destroy();
    document.body.innerHTML = '';
  });

  it('makes the spot name a link to the stock page without CTA buttons (fixes #2)', async () => {
    create();
    flushDictionaries();
    fixture.detectChanges();
    await flushPriceCascade();

    const root = fixture.nativeElement as HTMLElement;
    const link = root.querySelector<HTMLAnchorElement>('a.gp-landing__spot-link');
    expect(link).not.toBeNull();
    expect(link?.getAttribute('href')).toContain('/spots/1');

    // В карточках точек кнопок нет; единственная «Найти инвентарь» — hero-CTA.
    expect(root.querySelectorAll('.gp-landing__spot-card button').length).toBe(0);
    expect(
      Array.from(root.querySelectorAll('button')).filter((button) =>
        (button.textContent ?? '').includes('Найти инвентарь'),
      ).length,
    ).toBe(1);
    expect(rootText(fixture)).toContain('ул. Горная, 1');
  });

  it('clicking the spot name navigates to the stock page (fixes #2)', async () => {
    create();
    flushDictionaries();
    fixture.detectChanges();
    await flushPriceCascade();

    const link = (fixture.nativeElement as HTMLElement).querySelector<HTMLAnchorElement>(
      'a.gp-landing__spot-link',
    )!;
    link.click();
    fixture.detectChanges();
    await fixture.whenStable();

    const calledUrl = String(navigateByUrl.mock.calls[0]?.[0] ?? '');
    expect(calledUrl).toContain('/spots/1');
  });

  it('shows the minimum price instead of durability on type cards (fixes #1)', async () => {
    create();
    flushDictionaries();
    fixture.detectChanges();
    await flushPriceCascade();
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain(`от 1${NBSP}500${NBSP}₽ в час`);
    expect(text).not.toContain('Срок эксплуатации');
  });

  it('still offers the staff shortcut and hero search CTA (fixes #10)', async () => {
    create(true);
    flushDictionaries();
    fixture.detectChanges();
    await flushPriceCascade();

    const text = rootText(fixture);
    expect(text).toContain('В служебную часть');
    expect(text).toContain('Найти инвентарь');
    // В hero ровно одна кнопка «Найти инвентарь» (CTA), в карточках точек кнопок нет.
    const root = fixture.nativeElement as HTMLElement;
    expect(
      Array.from(root.querySelectorAll('button')).filter((button) =>
        (button.textContent ?? '').includes('Найти инвентарь'),
      ).length,
    ).toBe(1);
  });

  it('does not request /stock-summary on the landing page', async () => {
    create();
    flushDictionaries();
    fixture.detectChanges();
    await flushPriceCascade();

    expect(
      http.match((request) => request.url === `${AHEAD_API}/stock-summary`),
    ).toHaveLength(0);
  });
});
