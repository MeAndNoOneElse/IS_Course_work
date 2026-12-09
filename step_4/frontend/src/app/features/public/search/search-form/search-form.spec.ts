import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { Router } from '@angular/router';

import { SearchForm } from './search-form';
import type { SearchQuery } from '../search.store';
import { EMPTY_SEARCH_QUERY } from '../search.store';
import {
  clickButtonByText,
  findButtonByText,
  provideAheadProviders,
  rootText,
} from '../../../../../testing/ahead-page-harness';
import {
  inventoryTypeFixture,
  spotFixture,
} from '../../../../../testing/fixtures';

const spots = [spotFixture({ id: 1, address: 'ул. Горная, 1' })];
const types = [
  inventoryTypeFixture({ id: 1, name: 'Горные лыжи' }),
  inventoryTypeFixture({ id: 2, name: 'Сноуборд' }),
];

const validQuery: SearchQuery = {
  spotId: 1,
  typeId: 1,
  size: 160,
  start: '2026-12-12T10:00:00',
  end: '2026-12-12T14:00:00',
};

// Covers fixes #11/#12: поля поиска необязательны, размер — числовой input.
describe('SearchForm', () => {
  function render(
    query: SearchQuery = validQuery,
    sizes: number[] = [160, 170],
    loadingDictionaries = false,
  ): ComponentFixture<SearchForm> {
    TestBed.configureTestingModule({
      imports: [SearchForm],
      providers: provideAheadProviders([]),
    });
    const fixture = TestBed.createComponent(SearchForm);
    fixture.componentRef.setInput('spots', spots);
    fixture.componentRef.setInput('types', types);
    fixture.componentRef.setInput('sizes', sizes);
    fixture.componentRef.setInput('loadingDictionaries', loadingDictionaries);
    fixture.componentRef.setInput('query', query);
    fixture.detectChanges();
    return fixture;
  }

  afterEach(() => {
    document.body.innerHTML = '';
  });

  function emitInput(
    fixture: ComponentFixture<SearchForm>,
    controlId: string,
    value: string,
  ): void {
    const control = (fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>(
      `#${controlId}`,
    )!;
    control.value = value;
    control.dispatchEvent(new Event('input', { bubbles: true }));
    control.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();
  }

  it('renders search/reset actions', () => {
    const fixture = render();
    expect(rootText(fixture)).toContain('Найти');
    expect(rootText(fixture)).toContain('Сбросить');
  });

  it('renders size as a numeric input with datalist hints (fixes #12)', () => {
    const fixture = render();

    const size = (fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>(
      '#search-size',
    )!;
    expect(size).not.toBeNull();
    expect(size.getAttribute('type')).toBe('number');
    expect(size.getAttribute('list')).toBe('search-size-hints');
    expect(
      (fixture.nativeElement as HTMLElement).querySelector('#search-size-hints option[value="160"]'),
    ).not.toBeNull();
  });

  it('treats an EMPTY form as a valid query (all options, fixes #11)', () => {
    const fixture = render(EMPTY_SEARCH_QUERY, [160, 170]);
    const emitted: SearchQuery[] = [];
    fixture.componentInstance.search.subscribe((value: SearchQuery) => emitted.push(value));

    clickButtonByText(fixture.nativeElement as HTMLElement, 'Найти');
    fixture.detectChanges();

    expect(emitted).toHaveLength(1);
    expect(emitted[0]).toEqual({
      spotId: null,
      typeId: null,
      size: null,
      start: null,
      end: null,
    });
    expect(
      (fixture.nativeElement as HTMLElement).querySelectorAll('[aria-invalid="true"]').length,
    ).toBe(0);
  });

  it('blocks end <= start', () => {
    const fixture = render({
      ...validQuery,
      start: '2026-12-12T14:00:00',
      end: '2026-12-12T10:00:00',
    });
    let emitted = false;
    fixture.componentInstance.search.subscribe(() => (emitted = true));

    clickButtonByText(fixture.nativeElement as HTMLElement, 'Найти');
    fixture.detectChanges();

    expect(emitted).toBe(false);
    expect(rootText(fixture)).toContain('Время окончания должно быть позже начала');
  });

  it('blocks a past filled start but allows a future one', () => {
    const fixture = render({
      ...validQuery,
      start: '2020-01-01T10:00:00',
      end: '2020-01-01T14:00:00',
    });
    let emitted = false;
    fixture.componentInstance.search.subscribe(() => (emitted = true));

    clickButtonByText(fixture.nativeElement as HTMLElement, 'Найти');
    fixture.detectChanges();

    expect(emitted).toBe(false);
    expect(
      (fixture.nativeElement as HTMLElement).querySelectorAll('[aria-invalid="true"]').length,
    ).toBeGreaterThan(0);
  });

  it('emits search with the SearchQuery on a valid submit', () => {
    const fixture = render();
    const emitted: SearchQuery[] = [];
    fixture.componentInstance.search.subscribe((value: SearchQuery) => emitted.push(value));

    clickButtonByText(fixture.nativeElement as HTMLElement, 'Найти');
    fixture.detectChanges();

    expect(emitted).toHaveLength(1);
    expect(emitted[0]).toEqual(validQuery);
  });

  it('emits search with sizes empty when the size input is cleared', () => {
    const fixture = render();
    const emitted: SearchQuery[] = [];
    fixture.componentInstance.search.subscribe((value: SearchQuery) => emitted.push(value));

    emitInput(fixture, 'search-size', '');

    clickButtonByText(fixture.nativeElement as HTMLElement, 'Найти');
    fixture.detectChanges();

    expect(emitted).toHaveLength(1);
    expect(emitted[0].size).toBeNull();
    expect(emitted[0].spotId).toBe(1);
  });

  it('emits spotChange and typeChange on selection', () => {
    const fixture = render();
    const spotChanges: Array<number | null> = [];
    const typeChanges: Array<number | null> = [];
    fixture.componentInstance.spotChange.subscribe((value: number | null) => spotChanges.push(value));
    fixture.componentInstance.typeChange.subscribe((value: number | null) => typeChanges.push(value));

    const spotControl = (fixture.nativeElement as HTMLElement).querySelector<HTMLSelectElement>(
      '#search-spot',
    )!;
    spotControl.selectedIndex = 1;
    spotControl.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();

    const typeControl = (fixture.nativeElement as HTMLElement).querySelector<HTMLSelectElement>(
      '#search-type',
    )!;
    typeControl.selectedIndex = 2;
    typeControl.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();

    expect(spotChanges).toContain(1);
    expect(typeChanges).toContain(2);
  });

  it('emits null spotChange when "Все точки" is selected (fixes #11)', () => {
    const fixture = render();
    const spotChanges: Array<number | null> = [];
    fixture.componentInstance.spotChange.subscribe((value: number | null) => spotChanges.push(value));

    const spotControl = (fixture.nativeElement as HTMLElement).querySelector<HTMLSelectElement>(
      '#search-spot',
    )!;
    spotControl.selectedIndex = 0;
    spotControl.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();

    expect(spotChanges).toContain(null);
  });

  it('emits reset from the reset action', () => {
    const fixture = render();
    let reset = false;
    fixture.componentInstance.reset.subscribe(() => {
      reset = true;
    });

    clickButtonByText(fixture.nativeElement as HTMLElement, 'Сбросить');

    expect(reset).toBe(true);
  });

  it('shows a size hint when sizes are unknown but keeps search available', () => {
    const fixture = render(validQuery, []);

    expect(rootText(fixture)).toContain('Оставьте пустым, чтобы показать все доступные размеры');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Найти')?.disabled).toBe(false);
  });

  it('disables search while dictionaries are loading', () => {
    const fixture = render(validQuery, [160], true);

    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Найти')?.disabled).toBe(true);
  });

  it('does not inject Router', () => {
    TestBed.configureTestingModule({
      imports: [SearchForm],
      providers: [
        provideZonelessChangeDetection(),
        { provide: Router, useFactory: () => { throw new Error('Router must not be injected'); } },
      ],
    });
    const fixture = TestBed.createComponent(SearchForm);
    fixture.componentRef.setInput('spots', spots);
    fixture.componentRef.setInput('types', types);
    fixture.componentRef.setInput('sizes', [160]);
    fixture.componentRef.setInput('query', validQuery);
    fixture.detectChanges();
    expect(fixture.componentInstance).toBeTruthy();
  });
});
