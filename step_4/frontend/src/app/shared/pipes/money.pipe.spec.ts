import { TestBed } from '@angular/core/testing';

import { FormatService } from '@core/services/format.service';
import { MoneyPipe } from './money.pipe';

const NBSP = '\u00A0';

// Covers FR-UI-UISYS-04, NFR-UI-18, PLAYBOOK §4.8, Module M1.
describe('MoneyPipe', () => {
  let pipe: MoneyPipe;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [FormatService] });
    pipe = TestBed.runInInjectionContext(() => new MoneyPipe());
  });

  it('formats money in ru-RU', () => {
    expect(pipe.transform(1500)).toBe(`1${NBSP}500,00${NBSP}₽`);
  });

  it('renders null/undefined as an em dash', () => {
    expect(pipe.transform(null)).toBe('—');
    expect(pipe.transform(undefined)).toBe('—');
  });
});
