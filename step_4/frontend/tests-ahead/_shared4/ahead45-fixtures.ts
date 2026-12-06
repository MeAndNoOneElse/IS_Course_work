export * from '../../src/testing/fixtures';

import type { ReturnResponse } from '@models/rent.model';

export function returnResponseFixture(overrides: Partial<ReturnResponse> = {}): ReturnResponse {
  return {
    id: 51,
    state: 'COMPLETED',
    inventoryState: 'AVAILABLE',
    repairRequestId: null,
    ...overrides,
  };
}