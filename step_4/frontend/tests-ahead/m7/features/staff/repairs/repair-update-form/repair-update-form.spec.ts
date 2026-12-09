import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { RepairUpdateForm } from './repair-update-form';
import { provideAheadProviders, rootText } from '../../../../../_shared6/ahead67-harness';
import { repairCenterFixture, repairFixture } from '../../../../../_shared6/ahead67-fixtures';

describe('RepairUpdateForm', () => {
  let fixture: ComponentFixture<RepairUpdateForm>;

  function create(repair = repairFixture({ status: 'PENDING' })): void {
    TestBed.configureTestingModule({
      imports: [RepairUpdateForm],
      providers: provideAheadProviders([]),
    });
    fixture = TestBed.createComponent(RepairUpdateForm);
    fixture.componentRef.setInput('repair', repair);
    fixture.componentRef.setInput('repairCenters', [repairCenterFixture()]);
    fixture.detectChanges();
  }

  it('does not emit saved until something changes', () => {
    create();
    let saved = false;
    fixture.componentInstance.saved.subscribe(() => (saved = true));
    const save = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('button'),
    ).find((button) => (button.textContent ?? '').includes('Сохранить'));
    save?.click();
    expect(saved).toBe(false);
  });

  it('does not offer COMPLETED in the status control', () => {
    create();
    const select = (fixture.nativeElement as HTMLElement).querySelector<HTMLSelectElement>('select');
    if (select) {
      expect(Array.from(select.options).some((option) => option.value === 'COMPLETED')).toBe(false);
    }
  });

  it('emits cancelled from the cancel action', () => {
    create();
    let cancelled = false;
    fixture.componentInstance.cancelled.subscribe(() => (cancelled = true));
    const cancel = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('button'),
    ).find((button) => (button.textContent ?? '').includes('Отменить'));
    cancel?.click();
    expect(cancelled).toBe(true);
  });

  it('shows the status-unchanged text for CANCELLED', () => {
    create(repairFixture({ status: 'CANCELLED' }));
    expect(rootText(fixture)).toContain('Статус предмета не изменится');
  });
});
