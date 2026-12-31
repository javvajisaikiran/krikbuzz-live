export function mergeBalls(current, incoming, limit = 120) {
  const bySeq = new Map();
  for (const ball of [...incoming, ...current]) {
    if (ball && typeof ball.seq === 'number') bySeq.set(ball.seq, ball);
  }
  return [...bySeq.values()]
    .sort((a, b) => b.seq - a.seq)
    .slice(0, limit);
}
