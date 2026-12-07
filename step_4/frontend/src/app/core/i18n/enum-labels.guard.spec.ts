import { TestBed } from '@angular/core/testing';

import { ENUM_LABELS } from './enum-labels';

// Guard: подписи статусов по-русски и без UPPERCASE (fixes #4, #18).
describe('ENUM_LABELS (guard)', () => {
  it('labels DEFER as "Не требуется" instead of "Отложить"', () => {
    const repairAction: Record<string, string> = ENUM_LABELS['repairAction'];
    expect(repairAction['DEFER']).toBe('Не требуется');
  });

  it('keeps RUSSIAN labels for the repair-related statuses', () => {
    const repairAction: Record<string, string> = ENUM_LABELS['repairAction'];
    const requestStatus: Record<string, string> = ENUM_LABELS['requestStatus'];

    expect(repairAction['REPAIR']).toBe('Ремонт');
    expect(repairAction['WRITE_OFF']).toBe('Списание');
    expect(requestStatus['IN_PROGRESS']).toBe('В работе');
  });

  it('never exposes UPPERCASE API codes as labels (CSV/XLSX allowed)', () => {
    for (const group of Object.keys(ENUM_LABELS) as Array<keyof typeof ENUM_LABELS>) {
      if (group === 'exportFormat') {
        continue;
      }
      for (const label of Object.values(ENUM_LABELS[group])) {
        expect(label).not.toMatch(/^[A-Z_]+$/);
      }
    }
  });
});
