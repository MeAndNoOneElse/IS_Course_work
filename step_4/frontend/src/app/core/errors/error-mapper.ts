import { Injectable } from '@angular/core';

import type { ApiProblem } from '@models/api.model';

export type ErrorAction = 'inline' | 'toast' | 'login' | 'forbidden' | 'notFound' | 'retry';

export interface ErrorPresentation {
  message: string;
  detail?: string;
  code?: string;
  action: ErrorAction;
  fieldErrors: Record<string, string>;
}

interface ErrorRule {
  message: string;
  action: ErrorAction;
}

const GENERIC_MESSAGE = 'Не удалось выполнить операцию. Попробуйте позже.';
const NETWORK_MESSAGE = 'Нет связи с сервером';

const RULES: Record<string, ErrorRule> = {
  VALIDATION_ERROR: { message: 'Проверьте заполнение полей', action: 'inline' },
  INVALID_CREDENTIALS: { message: 'Неверный email или пароль', action: 'inline' },
  REFRESH_TOKEN_INVALID: { message: 'Сессия истекла. Войдите снова.', action: 'login' },
  UNAUTHORIZED: { message: 'Требуется вход', action: 'login' },
  FORBIDDEN: { message: 'Недостаточно прав', action: 'forbidden' },
  NOT_FOUND: { message: 'Объект не найден', action: 'notFound' },
  EMAIL_TAKEN: { message: 'Этот email уже используется', action: 'inline' },
  BOOKING_CONFLICT: { message: 'Конфликт брони', action: 'toast' },
  INVENTORY_NOT_AVAILABLE: { message: 'Инвентарь недоступен для этой операции', action: 'toast' },
  INVENTORY_NOT_ON_SPOT: { message: 'Инвентарь не числится на выбранной точке', action: 'toast' },
  RENT_ALREADY_CLOSED: { message: 'Аренда уже завершена', action: 'toast' },
  TRANSFER_INVALID_STATE: { message: 'Недопустимый статус перевозки', action: 'toast' },
  REPAIR_INVALID_STATE: { message: 'Недопустимый статус заявки на ремонт', action: 'toast' },
  ENTITY_IN_USE: { message: 'Объект используется и не может быть удалён', action: 'toast' },
  INTERNAL_ERROR: { message: GENERIC_MESSAGE, action: 'toast' },
};

@Injectable({ providedIn: 'root' })
export class ErrorMapper {
  present(problem: ApiProblem): ErrorPresentation {
    const fieldErrors = this.fieldErrors(problem);

    if (problem.network || problem.code === 'NETWORK') {
      return {
        message: NETWORK_MESSAGE,
        detail: problem.detail || undefined,
        code: problem.code,
        action: 'retry',
        fieldErrors,
      };
    }

    if (problem.code === 'TOKEN_EXPIRED') {
      return {
        message: '',
        detail: problem.detail || undefined,
        code: problem.code,
        action: 'retry',
        fieldErrors: {},
      };
    }

    const rule = RULES[problem.code];
    if (rule) {
      return {
        message: rule.message,
        detail: problem.detail || undefined,
        code: problem.code,
        action: rule.action,
        fieldErrors,
      };
    }

    return {
      message: GENERIC_MESSAGE,
      detail: problem.detail || undefined,
      code: problem.code,
      action: 'toast',
      fieldErrors,
    };
  }

  fieldErrors(problem: ApiProblem): Record<string, string> {
    const result: Record<string, string> = {};
    for (const error of problem.errors) {
      if (error.field) {
        result[error.field] = error.message;
      }
    }
    return result;
  }
}
