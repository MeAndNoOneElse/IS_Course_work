import { TestBed } from '@angular/core/testing';

import { FormatService } from './format.service';

const NBSP = '\u00A0';

// Covers FR-UI-UISYS-04, NFR-UI-18, PLAYBOOK §4.8, Module M1.
describe('FormatService', () => {
  let format: FormatService;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [FormatService] });
    format = TestBed.inject(FormatService);
  });

  it('formats money as ru-RU, whole rubles per fixes #3', () => {
    expect(format.money(1500)).toBe(`1${NBSP}500${NBSP}₽`);
    expect(format.money(1234567.89)).toBe(`1${NBSP}234${NBSP}568${NBSP}₽`);
    expect(format.money(0)).toBe(`0${NBSP}₽`);
  });

  it('rounds money to whole rubles, sign preserved', () => {
    expect(format.money(1499.6)).toBe(`1${NBSP}500${NBSP}₽`);
    expect(format.money(1499.4)).toBe(`1${NBSP}499${NBSP}₽`);
    expect(format.money(-12.4)).toBe(`−12${NBSP}₽`);
    expect(format.money(-12.6)).toBe(`−13${NBSP}₽`);
  });

  it('renders null/undefined money as an em dash', () => {
    expect(format.money(null)).toBe('—');
    expect(format.money(undefined)).toBe('—');
  });

  it('formats dates without timezone conversion', () => {
    expect(format.date('2026-12-10T10:00:00')).toBe('10.12.2026');
    expect(format.date('2026-12-10')).toBe('10.12.2026');
    expect(format.date('2026-12-10T23:30:00')).toBe('10.12.2026');
    expect(format.dateTime('2026-12-10T10:00:00')).toBe('10.12.2026, 10:00');
    expect(format.dateTime('2026-12-10T23:30:00')).toBe('10.12.2026, 23:30');
  });

  it('renders null/undefined dates as an em dash', () => {
    expect(format.date(null)).toBe('—');
    expect(format.date(undefined)).toBe('—');
    expect(format.dateTime(null)).toBe('—');
  });

  it('formats durations in hours and days', () => {
    expect(format.duration(4)).toBe('4 ч');
    expect(format.duration(1)).toBe('1 ч');
    expect(format.duration(28)).toBe('1 д 4 ч');
    expect(format.duration(24)).toBe('1 д');
    expect(format.duration(null)).toBe('—');
  });

  it('formats days as "N дн."', () => {
    expect(format.days(730)).toBe('730 дн.');
    expect(format.days(null)).toBe('—');
  });

  it('formats percentages with a comma and %', () => {
    expect(format.percent(12.5)).toBe('12,5 %');
    expect(format.percent(12.34, 1)).toBe('12,3 %');
    expect(format.percent(null)).toBe('—');
  });

  it('formats sizes as integers or one decimal', () => {
    expect(format.size(160)).toBe('160');
    expect(format.size(160.5)).toBe('160,5');
    expect(format.size(null)).toBe('—');
  });

  it('maps enum labels and falls back safely', () => {
    expect(format.enumLabel('inventoryState', 'AVAILABLE')).toBe('В наличии');
    expect(format.enumLabel('bookingStatus', 'UPCOMING')).toBe('Предстоит');
    expect(format.enumLabel('rentState', null)).toBe('—');
    expect(format.enumLabel('inventoryState', 'UNKNOWN_VALUE')).toBe('Неизвестно');
  });
});
