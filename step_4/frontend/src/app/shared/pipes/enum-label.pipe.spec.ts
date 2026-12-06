import { TestBed } from '@angular/core/testing';

import { FormatService } from '@core/services/format.service';
import { EnumLabelPipe } from './enum-label.pipe';

// Covers FR-UI-UISYS-04/09, PLAYBOOK §4.8.1, Module M1.
describe('EnumLabelPipe', () => {
  let pipe: EnumLabelPipe;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [FormatService] });
    pipe = TestBed.runInInjectionContext(() => new EnumLabelPipe());
  });

  it('maps enum values to Russian labels', () => {
    expect(pipe.transform('AVAILABLE', 'inventoryState')).toBe('В наличии');
    expect(pipe.transform('UPCOMING', 'bookingStatus')).toBe('Предстоит');
    expect(pipe.transform('CASHIER', 'employeePosition')).toBe('Кассир');
  });

  it('renders null/undefined as an em dash', () => {
    expect(pipe.transform(null, 'inventoryState')).toBe('—');
    expect(pipe.transform(undefined, 'rentState')).toBe('—');
  });

  it('renders unknown values as "Неизвестно" without throwing', () => {
    expect(pipe.transform('NOT_IN_ENUM', 'inventoryState')).toBe('Неизвестно');
  });
});
