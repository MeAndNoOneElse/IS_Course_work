import { TestBed } from '@angular/core/testing';
import { MessageService } from 'primeng/api';

import { ToastService } from './toast.service';

// Covers FR-UI-UISYS-08, PLAYBOOK §4.8 (ToastService), Module M1.
describe('ToastService', () => {
  let service: ToastService;
  let messages: { add: ReturnType<typeof vi.fn>; clear: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    messages = { add: vi.fn(), clear: vi.fn() };
    TestBed.configureTestingModule({
      providers: [ToastService, { provide: MessageService, useValue: messages }],
    });
    service = TestBed.inject(ToastService);
  });

  it('success() emits a success toast', () => {
    service.success('Бронь создана', 'Подробности');

    expect(messages.add).toHaveBeenCalledWith(
      expect.objectContaining({
        severity: 'success',
        summary: 'Бронь создана',
        detail: 'Подробности',
      }),
    );
  });

  it('info() and warn() use the matching severity', () => {
    service.info('Информация');
    service.warn('Внимание');

    expect(messages.add).toHaveBeenNthCalledWith(
      1,
      expect.objectContaining({ severity: 'info', summary: 'Информация' }),
    );
    expect(messages.add).toHaveBeenNthCalledWith(
      2,
      expect.objectContaining({ severity: 'warn', summary: 'Внимание' }),
    );
  });

  it('error() emits one error toast and includes the technical code', () => {
    service.error('Не удалось создать бронь', 'Интервал занят', 'BOOKING_CONFLICT');

    expect(messages.add).toHaveBeenCalledTimes(1);
    const options = messages.add.mock.calls[0][0] as Record<string, unknown>;
    expect(options['severity']).toBe('error');
    expect(options['summary']).toBe('Не удалось создать бронь');
    expect(JSON.stringify(options)).toContain('BOOKING_CONFLICT');
  });

  it('uses a 4-6 second lifetime when provided', () => {
    service.success('Готово');

    const options = messages.add.mock.calls[0][0] as Record<string, unknown>;
    if ('life' in options) {
      expect(options['life']).toBeGreaterThanOrEqual(4000);
      expect(options['life']).toBeLessThanOrEqual(6000);
    }
  });
});
