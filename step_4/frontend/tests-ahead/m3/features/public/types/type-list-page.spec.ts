import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';

import { TypeListPage } from './type-list-page';
import {
  AHEAD_API,
  AheadDummyPage,
  createPage,
  findButtonByText,
  findRowByText,
  rootText,
} from '../../../../_shared/ahead-page-harness';
import { inventoryTypeFixture } from '../../../../_shared/ahead-fixtures';

const routes = [
  { path: 'types', component: AheadDummyPage },
  { path: 'search', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

// Covers FR-UI-CAT-04, PLAYBOOK §8 M3, Module M3.
describe('TypeListPage', () => {
  let fixture: ComponentFixture<TypeListPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  function create(): void {
    fixture = createPage(TypeListPage, [provideRouter(routes)]);
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  }

  function load(): Promise<void> {
    http
      .match((req) => req.url === `${AHEAD_API}/inventory-types`)
      .forEach((req) =>
        req.flush([
          inventoryTypeFixture({ id: 1, name: 'ул. Ясные лыжи', durabilityDays: 730 }),
          inventoryTypeFixture({ id: 2, name: 'ул. Альпа сноуборд', durabilityDays: null }),
        ]),
      );
    return fixture.whenStable().then(() => fixture.detectChanges());
  }

  afterEach(() => {
    http.verify();
  });

  it('renders durabilityDays=null as "—", not "0"', async () => {
    create();
    await load();

    const text = rootText(fixture);
    expect(text).toContain('730 дн.');
    expect(text).toContain('—');

    const nullRow = findRowByText(fixture.nativeElement as HTMLElement, 'Альпа сноуборд');
    expect(nullRow?.textContent).not.toContain('0 дн.');
  });

  it('sorts types by name on the client', async () => {
    create();
    await load();

    const root = fixture.nativeElement as HTMLElement;
    const before = rootText(fixture);
    const sortable = Array.from(
      root.querySelectorAll<HTMLElement>('th, [role="columnheader"], button'),
    ).find((element) => (element.textContent ?? '').includes('Название'));

    expect(sortable).toBeDefined();
    sortable?.click();
    fixture.detectChanges();

    const after = rootText(fixture);
    expect(after).toContain('Ясные лыжи');
    expect(after).toContain('Альпа сноуборд');
    expect(after).not.toBe(before);
  });

  it('"Найти" navigates to /search with typeId', async () => {
    create();
    await load();

    const row = findRowByText(fixture.nativeElement as HTMLElement, 'Ясные лыжи');
    const action = row ? findButtonByText(row, 'Найти') : null;
    expect(action).not.toBeNull();
    action?.click();
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('typeId');
  });
});
