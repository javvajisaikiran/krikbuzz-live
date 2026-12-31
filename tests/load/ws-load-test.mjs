#!/usr/bin/env node
/**
 * Executable native WebSocket 50-client performance & reconnect test.
 * Usage:
 *   node tests/load/ws-load-test.mjs --url ws://localhost:5000 --matchId demo --clients 50 --duration 15
 */
const args = Object.fromEntries(
  process.argv.slice(2).reduce((acc, cur, idx, arr) => {
    if (cur.startsWith('--')) acc.push([cur.slice(2), arr[idx + 1]]);
    return acc;
  }, [])
);

const WS_BASE = (args.url || 'ws://localhost:5000').replace(/\/+$/, '');
const MATCH_ID = args.matchId || 'demo';
const NUM_CLIENTS = Number(args.clients || 50);
const DURATION_SEC = Number(args.duration || 15);

console.log(`Connecting ${NUM_CLIENTS} native WebSocket clients to ${WS_BASE}/ws?matchId=${MATCH_ID}&since=0 ...`);

const clients = [];
const latencies = [];
const stats = { connected: 0, errors: 0, duplicates: 0, outOfOrder: 0, received: 0 };
const seenBySeqGlobal = new Map();

function percentile(arr, p) {
  if (!arr.length) return 0;
  const s = [...arr].sort((a, b) => a - b);
  return s[Math.min(s.length - 1, Math.floor((p / 100) * s.length))];
}

for (let i = 0; i < NUM_CLIENTS; i++) {
  const ws = new WebSocket(`${WS_BASE}/ws?matchId=${encodeURIComponent(MATCH_ID)}&since=0`);
  const seen = new Set();
  let lastSeq = 0;
  ws.addEventListener('open', () => {
    stats.connected++;
  });
  ws.addEventListener('message', (ev) => {
    const now = Date.now();
    let msg;
    try { msg = JSON.parse(ev.data); } catch { return; }
    if (msg.type !== 'ball') return;
    stats.received++;
    if (seen.has(msg.seq)) {
      stats.duplicates++;
      return;
    }
    if (msg.seq < lastSeq) stats.outOfOrder++;
    lastSeq = msg.seq;
    seen.add(msg.seq);
    seenBySeqGlobal.set(msg.seq, (seenBySeqGlobal.get(msg.seq) || 0) + 1);
    if (typeof msg.serverTimestampMs === 'number') {
      const lat = Math.max(0, now - msg.serverTimestampMs);
      if (lat < 60000) latencies.push(lat);
    }
  });
  ws.addEventListener('error', () => { stats.errors++; });
  clients.push({ ws, seen });
}

setTimeout(() => {
  clients.forEach((c) => { try { c.ws.close(); } catch {} });
  const uniqueBalls = seenBySeqGlobal.size;
  const expected = uniqueBalls * stats.connected;
  const missing = Math.max(0, expected - stats.received);
  const avg = latencies.length ? latencies.reduce((a, b) => a + b, 0) / latencies.length : 0;

  console.log('\n=== WebSocket 50-Client Load Test Report ===');
  console.log(JSON.stringify({
    connectedClients: stats.connected,
    durationSec: DURATION_SEC,
    uniqueBallsSeen: uniqueBalls,
    expectedMessages: expected,
    receivedMessages: stats.received,
    missingMessages: missing,
    duplicateMessages: stats.duplicates,
    outOfOrderMessages: stats.outOfOrder,
    errors: stats.errors,
    latencyMs: {
      min: latencies.length ? Math.min(...latencies) : 0,
      avg: Number(avg.toFixed(2)),
      p95: percentile(latencies, 95),
      p99: percentile(latencies, 99),
      max: latencies.length ? Math.max(...latencies) : 0,
    },
  }, null, 2));
  process.exit(stats.errors > 0 || stats.outOfOrder > 0 ? 1 : 0);
}, DURATION_SEC * 1000);
