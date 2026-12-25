export function getDeliveryBadge(ball) {
  if (ball.wicket) {
    return { label: 'W', className: 'bg-rose-600 text-white border-rose-500' };
  }
  if (ball.extraType === 'WIDE') {
    return { label: `${ball.runs}wd`, className: 'bg-amber-500/20 text-amber-400 border-amber-500/40' };
  }
  if (ball.extraType === 'NO_BALL') {
    return { label: `${ball.runs}nb`, className: 'bg-amber-500/20 text-amber-400 border-amber-500/40' };
  }
  if (ball.extraType === 'BYE') {
    return { label: `${ball.extraRuns}b`, className: 'bg-slate-600/30 text-slate-300 border-slate-500/40' };
  }
  if (ball.extraType === 'LEG_BYE') {
    return { label: `${ball.extraRuns}lb`, className: 'bg-slate-600/30 text-slate-300 border-slate-500/40' };
  }
  if (ball.batterRuns === 6) {
    return { label: '6', className: 'bg-indigo-600 text-white border-indigo-400' };
  }
  if (ball.batterRuns === 4) {
    return { label: '4', className: 'bg-emerald-600 text-white border-emerald-400' };
  }
  return {
    label: String(ball.runs ?? 0),
    className: 'bg-slate-200 text-slate-800 border-slate-300 dark:bg-navy-700 dark:text-slate-200 dark:border-slate-600',
  };
}

export function getShortBallBadge(label) {
  const s = String(label || '0');
  if (s === 'W') return 'bg-rose-600 text-white';
  if (s === '6') return 'bg-indigo-600 text-white';
  if (s === '4') return 'bg-emerald-600 text-white';
  if (s.includes('wd') || s.includes('nb')) return 'bg-amber-500/25 text-amber-300 border border-amber-500/40';
  return 'bg-slate-200 text-slate-800 dark:bg-navy-700 dark:text-slate-200';
}

export function formatTime(isoString) {
  if (!isoString) return '';
  try {
    return new Date(isoString).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
  } catch {
    return '';
  }
}

export function initials(name) {
  if (!name) return '?';
  return name
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase() || '')
    .join('');
}

export function saveScorecardCache(matchId, data) {
  try {
    localStorage.setItem(`kb_scorecard_${matchId}`, JSON.stringify({ data, savedAt: Date.now() }));
  } catch {
    // Ignore quota errors
  }
}

export function loadScorecardCache(matchId) {
  try {
    const raw = localStorage.getItem(`kb_scorecard_${matchId}`);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}
