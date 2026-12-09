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
import type { RepairCenter } from '@models/catalog.model';

export function repairCenterFixture(overrides: Partial<RepairCenter> = {}): RepairCenter {
  return { id: 1, address: 'Ремонтный двор, 2', ...overrides };
}