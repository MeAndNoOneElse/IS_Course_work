import { TestBed } from '@angular/core/testing';

import { ErrorMapper, type ErrorAction } from './error-mapper';
import { problemFixture } from '../../../testing/fixtures';

type Case = [code: string, status: number, message: string, action: ErrorAction];

// Covers PLAYBOOK §4.7, NFR-UI-10, Module M1.
describe('ErrorMapper', () => {
  let mapper: ErrorMapper;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [ErrorMapper] });
    mapper = TestBed.inject(ErrorMapper);
  });

  const cases: Case[] = [
    ['VALIDATION_ERROR', 400, 'Проверьте заполнение полей', 'inline'],
    ['INVALID_CREDENTIALS', 401, 'Неверный email или пароль', 'inline'],
    ['REFRESH_TOKEN_INVALID', 401, 'Сессия истекла. Войдите снова.', 'login'],
    ['UNAUTHORIZED', 401, 'Требуется вход', 'login'],
    ['FORBIDDEN', 403, 'Недостаточно прав', 'forbidden'],
    ['NOT_FOUND', 404, 'Объект не найден', 'notFound'],
    ['EMAIL_TAKEN', 409, 'Этот email уже используется', 'inline'],
    ['BOOKING_CONFLICT', 409, 'Конфликт брони', 'toast'],
    ['INVENTORY_NOT_AVAILABLE', 409, 'Инвентарь недоступен для этой операции', 'toast'],
    ['INVENTORY_NOT_ON_SPOT', 409, 'Инвентарь не числится на выбранной точке', 'toast'],
    ['RENT_ALREADY_CLOSED', 409, 'Аренда уже завершена', 'toast'],
    ['TRANSFER_INVALID_STATE', 409, 'Недопустимый статус перевозки', 'toast'],
    ['REPAIR_INVALID_STATE', 409, 'Недопустимый статус заявки на ремонт', 'toast'],
    ['ENTITY_IN_USE', 409, 'Объект используется и не может быть удалён', 'toast'],
  ];

  it.each(cases)('maps %s to "%s" with action %s', (code, status, message, action) => {
    const problem = problemFixture({ status, code, detail: 'Деталь' });
    const presentation = mapper.present(problem);

    expect(presentation.message).toBe(message);
    expect(presentation.action).toBe(action);
    expect(presentation.detail).toBe('Деталь');
    expect(presentation.code).toBe(code);
  });

  it('does not surface a user-facing message for TOKEN_EXPIRED; it is a retry action', () => {
    const presentation = mapper.present(problemFixture({ status: 401, code: 'TOKEN_EXPIRED' }));

    expect(presentation.action).toBe('retry');
    expect(presentation.message).toBe('');
  });

  it('maps NETWORK to a retryable "Нет связи с сервером" message', () => {
    const presentation = mapper.present(
      problemFixture({ status: 0, code: 'NETWORK', detail: '', network: true }),
    );

    expect(presentation.message).toBe('Нет связи с сервером');
    expect(presentation.action).toBe('retry');
  });

  it.each([
    ['INTERNAL_ERROR', 500],
    ['SOMETHING_UNKNOWN', 500],
    ['SOMETHING_UNKNOWN', 502],
  ])('maps unknown %s/%s to a generic toast message', (code, status) => {
    const presentation = mapper.present(problemFixture({ status, code }));

    expect(presentation.message).toBe(
      'Не удалось выполнить операцию. Попробуйте позже.',
    );
    expect(presentation.action).toBe('toast');
    expect(presentation.code).toBeTruthy();
  });

  it('extracts field errors into a field -> message map', () => {
    const problem = problemFixture({
      status: 400,
      code: 'VALIDATION_ERROR',
      errors: [
        { field: 'email', message: 'Некорректный email' },
        { field: 'password', message: 'Слишком короткий пароль' },
      ],
    });

    expect(mapper.fieldErrors(problem)).toEqual({
      email: 'Некорректный email',
      password: 'Слишком короткий пароль',
    });

    const presentation = mapper.present(problem);
    expect(presentation.fieldErrors).toEqual({
      email: 'Некорректный email',
      password: 'Слишком короткий пароль',
    });
  });

  it('returns an empty field-error map when the server sends no errors', () => {
    const problem = problemFixture({ status: 400, code: 'VALIDATION_ERROR', errors: [] });

    expect(mapper.fieldErrors(problem)).toEqual({});
    expect(mapper.present(problem).fieldErrors).toEqual({});
  });
});
