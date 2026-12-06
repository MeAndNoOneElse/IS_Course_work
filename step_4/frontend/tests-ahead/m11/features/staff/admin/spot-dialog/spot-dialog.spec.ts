import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { ErrorMapper } from '@core/errors/error-mapper';
import { ToastService } from '@core/services/toast.service';
import { SpotsStore } from '../spots.store';
import { SpotDialog } from './spot-dialog';
import { findButtonByText, setField } from '../../../../../_shared10/ahead1011-harness';
import { spotFixture } from '../../../../../_shared10/ahead1011-fixtures';

describe('SpotDialog', () => {
  let fixture: ComponentFixture<SpotDialog>;
  let store: { create: ReturnType<typeof vi.fn>; update: ReturnType<typeof vi.fn> };
  let saved: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    store = { create: vi.fn(), update: vi.fn() };
    TestBed.configureTestingModule({
      imports: [SpotDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: SpotsStore, useValue: store },
        ErrorMapper,
        { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn(), warn: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(SpotDialog);
    fixture.componentRef.setInput('spot', null);
    fixture.detectChanges();
    saved = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.saved.subscribe(saved);
    fixture.componentInstance.closed.subscribe(closed);
  });

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ?? fixture.nativeElement) as HTMLElement;
  }

  it('requires address and saves a spot', () => {
    store.create.mockReturnValue(of(spotFixture()));
    (findButtonByText(root(), 'Создать') ?? findButtonByText(root(), 'Сохранить'))?.click();
    fixture.detectChanges();
    expect(store.create).not.toHaveBeenCalled();

    setField(root(), 'address', 'ул. Горная, 1');
    (findButtonByText(root(), 'Создать') ?? findButtonByText(root(), 'Сохранить'))?.click();
    expect(store.create).toHaveBeenCalled();
    expect(saved).toHaveBeenCalled();
    expect(closed).toHaveBeenCalled();
  });
});
