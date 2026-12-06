import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { Router } from '@angular/router';

import type { AvailabilityItem } from '@models/catalog.model';
import { SearchResults } from './search-results';
import {
  findButtonByText,
  provideAheadProviders,
  rootText,
} from '../../../../../_shared/ahead-page-harness';
import {
  availabilityFixture,
  problem400Fixture,
} from '../../../../../_shared/ahead-fixtures';

// Covers PLAYBOOK §8 M3 SearchResults contract, Module M3.
describe('SearchResults', () => {
  function render(
    items: ReturnType<typeof availabilityFixture>[],
    canBook = true,
    loading = false,
    error: ReturnType<typeof problem400Fixture> | null = null,
  ): ComponentFixture<SearchResults> {
    TestBed.configureTestingModule({
      imports: [SearchResults],
      providers: provideAheadProviders([]),
    });
    const fixture = TestBed.createComponent(SearchResults);
    fixture.componentRef.setInput('items', items);
    fixture.componentRef.setInput('canBook', canBook);
    fixture.componentRef.setInput('loading', loading);
    fixture.componentRef.setInput('error', error);
    fixture.detectChanges();
    return fixture;
  }

  it('renders condition, wearPercent, price, and "—" for null price', () => {
    const fixture = render([
      availabilityFixture({ inventoryId: 10, price: null, condition: 'GOOD', wearPercent: 15 }),
      availabilityFixture({ inventoryId: 11, price: 1500, condition: 'WORN', wearPercent: 40 }),
    ]);
    const text = rootText(fixture);
    expect(text).toContain('Хорошее');
    expect(text).toContain('Изношено');
    expect(text).toContain('Износ 15 %');
    expect(text).toContain('—');
  });

  it('disables booking for a null price and emits book for a valid item', () => {
    const nullPrice = availabilityFixture({ inventoryId: 10, price: null });
    const priced = availabilityFixture({ inventoryId: 11, price: 1500 });
    const fixture = render([nullPrice, priced]);
    const emitted: ReturnType<typeof availabilityFixture>[] = [];
    fixture.componentInstance.book.subscribe((item: AvailabilityItem) => emitted.push(item));

    const buttons = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('button'),
    ).filter((button) => (button.textContent ?? '').includes('Забронировать'));

    expect(buttons).toHaveLength(2);
    expect(buttons[0].disabled).toBe(true);
    buttons[0].dispatchEvent(new MouseEvent('mouseenter', { bubbles: true }));
    fixture.detectChanges();
    expect(document.body.textContent).toContain('Тариф не задан');

    expect(buttons[1].disabled).toBe(false);
    buttons[1].click();
    expect(emitted).toHaveLength(1);
    expect(emitted[0].inventoryId).toBe(11);
  });

  it('uses the guest label but still emits book when canBook=false', () => {
    const item = availabilityFixture({ inventoryId: 11, price: 1500 });
    const fixture = render([item], false);
    const emitted: ReturnType<typeof availabilityFixture>[] = [];
    fixture.componentInstance.book.subscribe((value: AvailabilityItem) => emitted.push(value));

    const button = findButtonByText(fixture.nativeElement as HTMLElement, 'Войти и забронировать');
    expect(button).not.toBeNull();
    button?.click();

    expect(emitted).toHaveLength(1);
    expect(emitted[0].inventoryId).toBe(11);
  });

  it('renders loading state', () => {
    const fixture = render([], true);
    expect(
      (fixture.nativeElement as HTMLElement).querySelector(
        '.p-skeleton, .pi-spinner, [role="progressbar"], [aria-busy="true"]',
      ),
    ).not.toBeNull();
  });

  it('renders an error with retry output', () => {
    const error = problem400Fixture([{ field: 'end', message: 'Интервал некорректен' }]);
    const fixture = render([], true, false, error);
    let retried = false;
    fixture.componentInstance.retry.subscribe(() => (retried = true));

    expect(rootText(fixture)).toContain('Интервал некорректен');
    findButtonByText(fixture.nativeElement as HTMLElement, 'Повторить')?.click();

    expect(retried).toBe(true);
  });

  it('renders the exact empty state', () => {
    const fixture = render([], true, false, null);
    expect(rootText(fixture)).toContain(
      'На выбранной точке нет подходящего инвентаря на эти даты',
    );
  });
  it('does not inject Router', () => {
    TestBed.configureTestingModule({
      imports: [SearchResults],
      providers: [
        provideZonelessChangeDetection(),
        { provide: Router, useFactory: () => { throw new Error('Router must not be injected'); } },
      ],
    });
    const fixture = TestBed.createComponent(SearchResults);
    fixture.componentRef.setInput('items', []);
    fixture.componentRef.setInput('canBook', false);
    fixture.detectChanges();
    expect(fixture.componentInstance).toBeTruthy();
  });
});
