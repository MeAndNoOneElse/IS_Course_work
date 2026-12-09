import { TestBed } from '@angular/core/testing';

import { FormatService } from '@core/services/format.service';
import { DurationPipe } from './duration.pipe';

// Covers FR-UI-UISYS-04, NFR-UI-18, PLAYBOOK §4.8, Module M1.
describe('DurationPipe', () => {
  let pipe: DurationPipe;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [FormatService] });
    pipe = TestBed.runInInjectionContext(() => new DurationPipe());
  });

  it('formats hours', () => {
    expect(pipe.transform(4)).toBe('4 ч');
    expect(pipe.transform(28)).toBe('1 д 4 ч');
  });

  it('formats days when requested', () => {
    expect(pipe.transform(730, 'days')).toBe('730 дн.');
  });

  it('renders null/undefined as an em dash', () => {
    expect(pipe.transform(null)).toBe('—');
    expect(pipe.transform(undefined, 'days')).toBe('—');
  });
});
