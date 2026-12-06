import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { Router } from '@angular/router';

import { SearchForm } from './search-form';
import type { SearchQuery } from '../search.store';
import { EMPTY_SEARCH_QUERY } from '../search.store';
import {
  choosePrimeOption,
  clickButtonByText,
  findButtonByText,
  provideAheadProviders,
  rootText,
} from '../../../../../_shared/ahead-page-harness';
import {
  inventoryTypeFixture,
  spotFixture,
} from '../../../../../_shared/ahead-fixtures';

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

// Covers PLAYBOOK §8 M3 SearchForm contract, Module M3.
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

  it('renders search/reset actions', () => {
    const fixture = render();
    expect(rootText(fixture)).toContain('Найти');
    expect(rootText(fixture)).toContain('Сбросить');
  });

  it('blocks an empty required form and emits no search', () => {
    const fixture = render(EMPTY_SEARCH_QUERY, [160, 170]);
    let emitted = false;
    fixture.componentInstance.search.subscribe(() => (emitted = true));

    clickButtonByText(fixture.nativeElement as HTMLElement, 'Найти');
    fixture.detectChanges();

    expect(emitted).toBe(false);
    expect(
      (fixture.nativeElement as HTMLElement).querySelectorAll('[aria-invalid="true"]').length,
    ).toBeGreaterThan(0);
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

  it('blocks a start time in the past', () => {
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

  it('emits spotChange and typeChange on selection', () => {
    const fixture = render();
    const spotChanges: number[] = [];
    const typeChanges: number[] = [];
    fixture.componentInstance.spotChange.subscribe((value: number) => spotChanges.push(value));
    fixture.componentInstance.typeChange.subscribe((value: number) => typeChanges.push(value));

    choosePrimeOption(fixture, 'spotId', 'ул. Горная, 1');
    choosePrimeOption(fixture, 'typeId', 'Сноуборд');

    expect(spotChanges).toContain(1);
    expect(typeChanges).toContain(2);
  });

  it('emits reset from the reset action', () => {
    const fixture = render();
    let reset = false;
    fixture.componentInstance.reset.subscribe(() => (reset = true));

    clickButtonByText(fixture.nativeElement as HTMLElement, 'Сбросить');

    expect(reset).toBe(true);
  });

  it('shows the empty-sizes text and disables search', () => {
    const fixture = render(validQuery, []);

    expect(rootText(fixture)).toContain('На точке нет размеров для этого типа');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Найти')?.disabled).toBe(true);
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
