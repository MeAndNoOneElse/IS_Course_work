import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { ErrorMapper } from '@core/errors/error-mapper';
import { ToastService } from '@core/services/toast.service';
import { RepairCentersStore } from '../repair-centers.store';
import { RepairCenterDialog } from './repair-center-dialog';
import { findButtonByText, setField } from '../../../../../_shared10/ahead1011-harness';
import { repairCenterFixture } from '../../../../../_shared10/ahead1011-fixtures';

describe('RepairCenterDialog', () => {
  let fixture: ComponentFixture<RepairCenterDialog>;
  let store: { create: ReturnType<typeof vi.fn>; update: ReturnType<typeof vi.fn> };
  let saved: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    store = { create: vi.fn(), update: vi.fn() };
    TestBed.configureTestingModule({
      imports: [RepairCenterDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: RepairCentersStore, useValue: store },
        ErrorMapper,
        { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn(), warn: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(RepairCenterDialog);
    fixture.componentRef.setInput('repairCenter', null);
    fixture.detectChanges();
    saved = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.saved.subscribe(saved);
    fixture.componentInstance.closed.subscribe(closed);
  });

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ?? fixture.nativeElement) as HTMLElement;
  }

  it('saves address', () => {
    store.create.mockReturnValue(of(repairCenterFixture()));
    setField(root(), 'address', 'Ремонтный двор, 2');
    (findButtonByText(root(), 'Создать') ?? findButtonByText(root(), 'Сохранить'))?.click();
    expect(store.create).toHaveBeenCalledWith(expect.objectContaining({ address: 'Ремонтный двор, 2' }));
    expect(saved).toHaveBeenCalled();
    expect(closed).toHaveBeenCalled();
  });
});
