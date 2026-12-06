import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';

import { SpotListPage } from './spot-list-page';
import {
  AHEAD_API,
  AheadDummyPage,
  createPage,
  findRowByText,
  flushDictionaries,
  rootText,
  setInput,
} from '../../../../_shared/ahead-page-harness';
import {
  spotFixture,
  stockSummaryFixture,
} from '../../../../_shared/ahead-fixtures';

const routes = [
  { path: 'spots', component: AheadDummyPage },
  { path: 'spots/:id', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

// Covers FR-UI-CAT-02, PLAYBOOK §8 M3, Module M3.
describe('SpotListPage', () => {
  let fixture: ComponentFixture<SpotListPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  function create(): void {
    fixture = createPage(SpotListPage, [provideRouter(routes)]);
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  }

  function load(): Promise<void> {
    flushDictionaries(http, {
      spots: [
        spotFixture({ id: 1, address: 'ул. Ясная, 1' }),
        spotFixture({ id: 2, address: 'ул. Альпа, 2' }),
      ],
      stock: [
        stockSummaryFixture({ spotId: 1, availableCount: 3 }),
        stockSummaryFixture({ spotId: 2, availableCount: 5 }),
      ],
      types: [],
    });
    return fixture.whenStable().then(() => fixture.detectChanges());
  }

  afterEach(() => {
    http.verify();
  });

  it('aggregates availableCount per spot', async () => {
    create();
    await load();

    const first = findRowByText(fixture.nativeElement as HTMLElement, 'ул. Ясная, 1');
    const second = findRowByText(fixture.nativeElement as HTMLElement, 'ул. Альпа, 2');

    expect(first?.textContent).toContain('3');
    expect(second?.textContent).toContain('5');
  });

  it('filters by address on the client without new requests', async () => {
    create();
    await load();
    vi.useFakeTimers();

    const input = (fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>(
      'input[type="search"], input[placeholder*="Поиск"], input[placeholder*="поиск"]',
    );
    expect(input).not.toBeNull();
    setInput(input, 'Альпа');
    vi.advanceTimersByTime(300);
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('ул. Альпа, 2');
    expect(text).not.toContain('ул. Ясная, 1');
    expect(http.match(() => true)).toHaveLength(0);
  });

  it('sorts addresses on the client', async () => {
    create();
    await load();

    const root = fixture.nativeElement as HTMLElement;
    const before = rootText(fixture);
    const sortable = Array.from(
      root.querySelectorAll<HTMLElement>('th, [role="columnheader"], button'),
    ).find((element) => (element.textContent ?? '').includes('Адрес'));

    expect(sortable).toBeDefined();
    sortable?.click();
    fixture.detectChanges();

    const after = rootText(fixture);
    expect(after).toContain('ул. Ясная, 1');
    expect(after).toContain('ул. Альпа, 2');
    expect(after).not.toBe(before);
  });

  it('opens the spot detail page from a row', async () => {
    create();
    await load();

    const row = findRowByText(fixture.nativeElement as HTMLElement, 'ул. Альпа, 2');
    expect(row).not.toBeNull();
    row?.click();
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('/spots/2');
  });
});
