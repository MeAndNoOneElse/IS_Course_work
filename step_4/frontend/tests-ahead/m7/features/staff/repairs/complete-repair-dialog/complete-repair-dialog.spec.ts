import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { of } from 'rxjs';

import { RepairDetailStore } from '../repair-detail.store';
import { CompleteRepairDialog } from './complete-repair-dialog';
import { findButtonByText, rootText } from '../../../../../_shared6/ahead67-harness';
import { repairFixture } from '../../../../../_shared6/ahead67-fixtures';

describe('CompleteRepairDialog', () => {
  let fixture: ComponentFixture<CompleteRepairDialog>;
  let store: { complete: ReturnType<typeof vi.fn> };
  let completed: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  function create(): void {
    store = { complete: vi.fn() };
    TestBed.configureTestingModule({
      imports: [CompleteRepairDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: RepairDetailStore, useValue: store },
      ],
    });
    fixture = TestBed.createComponent(CompleteRepairDialog);
    fixture.componentRef.setInput('repair', repairFixture({ id: 61 }));
    fixture.detectChanges();
    completed = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.completed.subscribe(completed);
    fixture.componentInstance.closed.subscribe(closed);
  }

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ?? fixture.nativeElement) as HTMLElement;
  }

  it('confirms, calls store.complete, and emits completed then closed', () => {
    create();
    const repair = repairFixture({ id: 61, status: 'COMPLETED' });
    store.complete.mockReturnValue(of(repair));
    (findButtonByText(root(), 'Завершить ремонт') ?? findButtonByText(root(), 'Подтвердить'))?.click();
    fixture.detectChanges();

    expect(store.complete).toHaveBeenCalledWith(61);
    expect(completed).toHaveBeenCalledWith(repair);
    expect(closed).toHaveBeenCalled();
    expect(rootText(fixture)).toContain('Завершить ремонт');
  });
});
