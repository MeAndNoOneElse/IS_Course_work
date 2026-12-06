import { provideZonelessChangeDetection } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { InventoryApi } from '@api/inventory.api';
import { ErrorMapper } from '@core/errors/error-mapper';
import { ToastService } from '@core/services/toast.service';
import { DamageDialog } from './damage-dialog';
import {
  byControl,
  findButtonByText,
  rootText,
  setField,
} from '../../../../../_shared6/ahead67-harness';
import {
  inventoryFixture,
  problem403Fixture,
  problem404Fixture,
  problem409Fixture,
  repairCenterFixture,
  repairFixture,
} from '../../../../../_shared6/ahead67-fixtures';

describe('DamageDialog', () => {
  let fixture: ComponentFixture<DamageDialog>;
  let api: { reportDamage: ReturnType<typeof vi.fn> };
  let created: ReturnType<typeof vi.fn>;
  let closed: ReturnType<typeof vi.fn>;

  function create(): void {
    api = { reportDamage: vi.fn() };
    TestBed.configureTestingModule({
      imports: [DamageDialog],
      providers: [
        provideZonelessChangeDetection(),
        { provide: InventoryApi, useValue: api },
        ErrorMapper,
        { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn(), warn: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(DamageDialog);
    fixture.componentRef.setInput('inventory', inventoryFixture({ id: 10 }));
    fixture.componentRef.setInput('repairCenters', [repairCenterFixture()]);
    fixture.detectChanges();
    created = vi.fn();
    closed = vi.fn();
    fixture.componentInstance.created.subscribe(created);
    fixture.componentInstance.closed.subscribe(closed);
  }

  function root(): HTMLElement {
    return (document.body.querySelector<HTMLElement>('.p-dialog') ?? fixture.nativeElement) as HTMLElement;
  }

  function submit(): void {
    (findButtonByText(root(), 'Зафиксировать') ?? findButtonByText(root(), 'Сохранить'))?.click();
    fixture.detectChanges();
  }

  it('requires a description and does not call the API', () => {
    create();
    submit();
    expect(api.reportDamage).not.toHaveBeenCalled();
  });

  it('creates a repair request and emits created then closed', () => {
    create();
    const repair = repairFixture({ inventoryId: 10 });
    api.reportDamage.mockReturnValue(of(repair));
    setField(root(), 'description', 'Скол на канте');
    submit();

    expect(api.reportDamage).toHaveBeenCalledWith(
      10,
      expect.objectContaining({ description: 'Скол на канте' }),
    );
    expect(created).toHaveBeenCalledWith(repair);
    expect(closed).toHaveBeenCalled();
  });

  it.each([
    ['409', problem409Fixture('REPAIR_INVALID_STATE')],
    ['404', problem404Fixture()],
    ['403', problem403Fixture()],
  ])('keeps the dialog open on %s', (_label, problem) => {
    create();
    api.reportDamage.mockReturnValue(throwError(() => problem));
    setField(root(), 'description', 'Скол');
    submit();

    expect((root().textContent ?? '')).toContain(problem.detail);
    expect(closed).not.toHaveBeenCalled();
    expect(created).not.toHaveBeenCalled();
  });
});
