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
  provideAheadProviders,
  rootText,
} from '../../../../testing/ahead-page-harness';
import {
  employeeTokenFixture,
  inventoryTypeFixture,
  spotFixture,
} from '../../../../testing/fixtures';

const routes = [
  { path: '', component: AheadDummyPage, pathMatch: 'full' as const },
  { path: 'search', component: AheadDummyPage },
  { path: 'spots', component: AheadDummyPage },
  { path: 'app', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

// Covers fixes #10: лендинг без «Остатков по сети», крупные карточки точек.
describe('LandingPage', () => {
  let fixture: ComponentFixture<LandingPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  function create(manager = false): void {
    fixture = createPage(LandingPage, [provideRouter(routes)]);
    http = TestBed.inject(HttpTestingController);
    if (manager) {
      TestBed.inject(SessionService).applyTokenResponse(employeeTokenFixture());
    }
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  }

  function flushDictionaries(): void {
    http
      .match((request) => request.url === `${AHEAD_API}/spots`)
      .forEach((request) =>
        request.flush([
          spotFixture({ id: 1, address: 'ул. Горная, 1' }),
          spotFixture({ id: 2, address: 'ул. Снежная, 2' }),
        ]),
      );
    http
      .match((request) => request.url === `${AHEAD_API}/inventory-types`)
      .forEach((request) => request.flush([inventoryTypeFixture({ id: 1, name: 'Горные лыжи' })]));
  }

  afterEach(() => {
    http = undefined as unknown as HttpTestingController;
    fixture?.destroy();
    document.body.innerHTML = '';
  });

  it('shows spot cards and inventory types WITHOUT a stock-summary block (fixes #10)', async () => {
    create();
    flushDictionaries();
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('ул. Горная, 1');
    expect(text).toContain('Горные лыжи');
    expect(text).not.toContain('Остатки по сети');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Найти инвентарь')).not.toBeNull();
  });

  it('spot cards offer a direct search CTA with the spot preselected (fixes #10)', async () => {
    create();
    flushDictionaries();
    await fixture.whenStable();
    fixture.detectChanges();

    const card = (fixture.nativeElement as HTMLElement).querySelector('.gp-landing__spot-card');
    expect(card).not.toBeNull();

    const cta = findButtonByText(card as HTMLElement, 'Найти инвентарь');
    expect(cta).not.toBeNull();
    cta?.click();
    fixture.detectChanges();

    expect(JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls])).toContain('spotId');
    expect(JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls])).toContain('1');
  });

  it('staff shortcut navigation to /app', async () => {
    create(true);
    flushDictionaries();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('В служебную часть');
    findButtonByText(fixture.nativeElement as HTMLElement, 'В служебную часть')?.click();
    fixture.detectChanges();

    expect(JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls])).toContain('/app');
  });

  it('does not request /stock-summary on the landing page (fixes #10)', async () => {
    create();
    flushDictionaries();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(
      http.match((request) => request.url === `${AHEAD_API}/stock-summary`),
    ).toHaveLength(0);
  });
});
