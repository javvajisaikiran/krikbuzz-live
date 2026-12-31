import { describe, expect, it } from 'vitest';
import { mergeBalls } from '../src/utils/liveFeed';

describe('live ball feed merging', () => {
  it('keeps newer socket events when an older snapshot arrives and deduplicates sequences', () => {
    const live = [{ seq: 5, runs: 6 }, { seq: 4, runs: 1 }];
    const snapshot = [{ seq: 3, runs: 2 }, { seq: 4, runs: 0 }];

    expect(mergeBalls(live, snapshot)).toEqual([
      { seq: 5, runs: 6 },
      { seq: 4, runs: 1 },
      { seq: 3, runs: 2 },
    ]);
  });

  it('retains only the newest 120 deliveries', () => {
    const balls = Array.from({ length: 125 }, (_, index) => ({ seq: index + 1 }));

    const merged = mergeBalls([], balls);

    expect(merged).toHaveLength(120);
    expect(merged[0].seq).toBe(125);
    expect(merged.at(-1).seq).toBe(6);
  });
});
