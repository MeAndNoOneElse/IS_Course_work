import { TestBed } from '@angular/core/testing';

import { FormatService } from '@core/services/format.service';
import { RuDatePipe } from './ru-date.pipe';

// Covers FR-UI-UISYS-04, NFR-UI-18, PLAYBOOK §4.8, Module M1.
describe('RuDatePipe', () => {
  let pipe: RuDatePipe;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [FormatService] });
    pipe = TestBed.runInInjectionContext(() => new RuDatePipe());
  });

  it('formats a date as dd.MM.yyyy', () => {
    expect(pipe.transform('2026-12-10T10:00:00')).toBe('10.12.2026');
  });

  it('formats a datetime when requested', () => {
    expect(pipe.transform('2026-12-10T10:00:00', 'datetime')).toBe('10.12.2026, 10:00');
  });

  it('does not convert timezones', () => {
    expect(pipe.transform('2026-12-10T23:30:00', 'datetime')).toBe('10.12.2026, 23:30');
  });

  it('renders null/undefined as an em dash', () => {
    expect(pipe.transform(null)).toBe('—');
    expect(pipe.transform(undefined, 'datetime')).toBe('—');
  });
});
