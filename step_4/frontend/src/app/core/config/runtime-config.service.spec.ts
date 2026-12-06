import { TestBed } from '@angular/core/testing';

import { environment } from '@env/environment';
import { RuntimeConfigService } from './runtime-config.service';

function jsonResponse(body: unknown, init: { ok?: boolean; status?: number } = {}): Response {
  return {
    ok: init.ok ?? true,
    status: init.status ?? 200,
    json: async () => body,
    text: async () => JSON.stringify(body),
  } as unknown as Response;
}

// Covers FR-UI-UISYS (runtime config), PLAYBOOK §4.1, Module M1.
describe('RuntimeConfigService', () => {
  let fetchMock: ReturnType<typeof vi.fn>;

  function createService(): RuntimeConfigService {
    TestBed.configureTestingModule({ providers: [RuntimeConfigService] });
    return TestBed.inject(RuntimeConfigService);
  }

  beforeEach(() => {
    fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('loads /assets/config.json with cache disabled and exposes apiBaseUrl', async () => {
    fetchMock.mockResolvedValue(
      jsonResponse({ apiBaseUrl: 'http://localhost:28190/api/', notificationPollMs: 45000 }),
    );
    const service = createService();

    await service.load();

    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(fetchMock).toHaveBeenCalledWith(
      '/assets/config.json',
      expect.objectContaining({ cache: 'no-store' }),
    );
    expect(service.apiBaseUrl()).toBe('http://localhost:28190/api');
    expect(service.config().notificationPollMs).toBe(45000);
  });

  it('trims whitespace and removes a trailing slash from apiBaseUrl', async () => {
    fetchMock.mockResolvedValue(jsonResponse({ apiBaseUrl: '  http://localhost:28190/api/  ' }));
    const service = createService();

    await service.load();

    expect(service.apiBaseUrl()).toBe('http://localhost:28190/api');
  });

  it('falls back to the environment URL when the config request fails', async () => {
    fetchMock.mockRejectedValue(new Error('network down'));
    const service = createService();

    await service.load();

    expect(service.apiBaseUrl()).toBe(environment.apiBaseUrl);
  });

  it('falls back when apiBaseUrl is blank', async () => {
    fetchMock.mockResolvedValue(jsonResponse({ apiBaseUrl: '   ' }));
    const service = createService();

    await service.load();

    expect(service.apiBaseUrl()).toBe(environment.apiBaseUrl);
  });

  it('falls back when apiBaseUrl is missing', async () => {
    fetchMock.mockResolvedValue(jsonResponse({}));
    const service = createService();

    await service.load();

    expect(service.apiBaseUrl()).toBe(environment.apiBaseUrl);
  });

  it('clamps notificationPollMs below 30s up to 30000', async () => {
    fetchMock.mockResolvedValue(
      jsonResponse({ apiBaseUrl: 'http://api.test', notificationPollMs: 1000 }),
    );
    const service = createService();

    await service.load();

    expect(service.config().notificationPollMs).toBe(30000);
  });

  it('clamps notificationPollMs above 60s down to 60000', async () => {
    fetchMock.mockResolvedValue(
      jsonResponse({ apiBaseUrl: 'http://api.test', notificationPollMs: 120000 }),
    );
    const service = createService();

    await service.load();

    expect(service.config().notificationPollMs).toBe(60000);
  });

  it('defaults notificationPollMs to 45000', async () => {
    fetchMock.mockResolvedValue(jsonResponse({ apiBaseUrl: 'http://api.test' }));
    const service = createService();

    await service.load();

    expect(service.config().notificationPollMs).toBe(45000);
  });

  it('never logs secrets or tokens while loading config', async () => {
    const log = vi.spyOn(console, 'log').mockImplementation(() => undefined);
    const info = vi.spyOn(console, 'info').mockImplementation(() => undefined);
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => undefined);
    const error = vi.spyOn(console, 'error').mockImplementation(() => undefined);

    fetchMock.mockRejectedValue(new Error('offline'));
    const service = createService();
    await service.load();

    const printed = [...log.mock.calls, ...info.mock.calls, ...warn.mock.calls, ...error.mock.calls]
      .flat()
      .map((value) => String(value))
      .join(' ');

    expect(printed).not.toMatch(/accessToken|refreshToken|password|secret/i);
  });
});
