import { ComponentFixture, TestBed } from '@angular/core/testing';

import { TransferCreateForm } from './transfer-create-form';
import { provideAheadProviders, rootText } from '../../../../_shared8/ahead89-harness';
import { inventoryFixture, spotFixture } from '../../../../_shared8/ahead89-fixtures';

describe('TransferCreateForm', () => {
  let fixture: ComponentFixture<TransferCreateForm>;

  function create(): void {
    TestBed.configureTestingModule({
      imports: [TransferCreateForm],
      providers: provideAheadProviders([]),
    });
    fixture = TestBed.createComponent(TransferCreateForm);
    fixture.componentRef.setInput('spots', [spotFixture({ id: 1 }), spotFixture({ id: 2 })]);
    fixture.componentRef.setInput('inventoryItems', [inventoryFixture({ id: 10, spotId: 1 })]);
    fixture.componentRef.setInput('query', { senderSpotId: 1, recipientSpotId: 2, inventoryIds: [10] });
    fixture.detectChanges();
  }

  it('renders with analytics prefill', () => {
    create();
    expect(rootText(fixture)).toContain('Создать');
  });

  it('blocks identical sender and recipient', () => {
    create();
    fixture.componentRef.setInput('query', { senderSpotId: 1, recipientSpotId: 1, inventoryIds: [] });
    fixture.detectChanges();
    let emitted = false;
    fixture.componentInstance.create.subscribe(() => (emitted = true));
    const button = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('button'),
    ).find((item) => (item.textContent ?? '').includes('Создать'));
    button?.click();
    expect(emitted).toBe(false);
  });

  it('emits cancel', () => {
    create();
    let cancelled = false;
    fixture.componentInstance.cancel.subscribe(() => (cancelled = true));
    const button = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('button'),
    ).find((item) => (item.textContent ?? '').includes('Не создавать'));
    button?.click();
    expect(cancelled).toBe(true);
  });
});
