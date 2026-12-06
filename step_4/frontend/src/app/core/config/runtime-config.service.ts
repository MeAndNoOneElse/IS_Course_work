import { computed, Injectable, signal } from '@angular/core';

import { environment } from '@env/environment';

import type { RuntimeConfig } from './runtime-config.model';

const CONFIG_URL = '/assets/config.json';
const REQUEST_TIMEOUT_MS = 3000;
const DEFAULT_POLL_MS = 45_000;
const MIN_POLL_MS = 30_000;
const MAX_POLL_MS = 60_000;

function normalizeBaseUrl(raw: unknown): string {
  if (typeof raw !== 'string') {
    return '';
  }
  return raw.trim().replace(/\/+$/, '');
}

function clampPollMs(raw: unknown): number {
  if (typeof raw !== 'number' || !Number.isFinite(raw)) {
    return DEFAULT_POLL_MS;
  }
  return Math.min(MAX_POLL_MS, Math.max(MIN_POLL_MS, Math.round(raw)));
}

@Injectable({ providedIn: 'root' })
export class RuntimeConfigService {
  private readonly state = signal<RuntimeConfig>({
    apiBaseUrl: normalizeBaseUrl(environment.apiBaseUrl) || environment.apiBaseUrl,
    notificationPollMs: DEFAULT_POLL_MS,
  });

  readonly config = this.state.asReadonly();
  readonly apiBaseUrl = computed(() => this.state().apiBaseUrl);

  async load(): Promise<void> {
    try {
      const response = await this.fetchConfig();
      if (!response.ok) {
        throw new Error(`Runtime config request failed with status ${response.status}`);
      }
      const payload: unknown = await response.json();
      const record =
        payload && typeof payload === 'object' ? (payload as Record<string, unknown>) : {};
      const apiBaseUrl = normalizeBaseUrl(record['apiBaseUrl']) || environment.apiBaseUrl;
      this.state.set({
        apiBaseUrl,
        notificationPollMs: clampPollMs(record['notificationPollMs']),
      });
    } catch {
      this.state.set({
        apiBaseUrl: normalizeBaseUrl(environment.apiBaseUrl) || environment.apiBaseUrl,
        notificationPollMs: DEFAULT_POLL_MS,
      });
      this.warnFallback();
    }
  }

  private async fetchConfig(): Promise<Response> {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);
    try {
      return await fetch(CONFIG_URL, { cache: 'no-store', signal: controller.signal });
    } finally {
      clearTimeout(timer);
    }
  }

  private warnFallback(): void {
    if (!environment.production) {
      console.warn('[gp] Runtime config unavailable, using environment fallback.');
    }
  }
}
