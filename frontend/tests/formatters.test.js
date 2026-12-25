import { describe, it, expect } from 'vitest';
import { getDeliveryBadge, initials } from '../src/utils/formatters';

describe('formatters', () => {
  it('returns correct delivery badge labels', () => {
    expect(getDeliveryBadge({ wicket: true }).label).toBe('W');
    expect(getDeliveryBadge({ wicket: false, batterRuns: 6 }).label).toBe('6');
    expect(getDeliveryBadge({ wicket: false, batterRuns: 4 }).label).toBe('4');
    expect(getDeliveryBadge({ wicket: false, extraType: 'WIDE', runs: 1 }).label).toBe('1wd');
    expect(getDeliveryBadge({ wicket: false, extraType: 'NO_BALL', runs: 2 }).label).toBe('2nb');
    expect(getDeliveryBadge({ wicket: false, batterRuns: 0, runs: 0 }).label).toBe('0');
  });

  it('computes user initials safely', () => {
    expect(initials('Virat Kohli')).toBe('VK');
    expect(initials('Rohit')).toBe('R');
    expect(initials('')).toBe('?');
  });
});
