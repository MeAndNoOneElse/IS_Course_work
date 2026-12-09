/**
 * HTTP testing helpers shared by service/interceptor specs.
 */
import { EnvironmentProviders, Provider } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';

import type { ApiProblem } from '@models/api.model';

export type HttpTestProvider = Provider | EnvironmentProviders;

export function provideHttpTest(): HttpTestProvider[] {
  return [provideHttpClient(), provideHttpClientTesting()];
}

/** Builds an RFC7807-shaped body for `req.flush(..., { status, headers })`. */
export function problemBody(problem: Partial<ApiProblem> = {}): Record<string, unknown> {
  return {
    type: problem.type ?? 'about:blank',
    title: problem.title ?? 'Error',
    status: problem.status ?? 500,
    code: problem.code ?? 'INTERNAL_ERROR',
    detail: problem.detail ?? '',
    instance: problem.instance,
    errors: problem.errors ?? [],
  };
}
