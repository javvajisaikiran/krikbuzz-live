import { useState } from 'react';
import { Bell, BellOff } from 'lucide-react';
import toast from 'react-hot-toast';
import ConnectionBadge from './ConnectionBadge';
import { getShortBallBadge } from '../utils/formatters';

export default function ScoreboardHero({ match, score, recentBalls = [], status, lastSeq, onReconnect }) {
  const [notifyEnabled, setNotifyEnabled] = useState(
    () => typeof window !== 'undefined' && localStorage.getItem('kb_wicket_notify') === 'true'
  );

  const toggleNotifications = async () => {
    if (!('Notification' in window)) {
      toast.error('Browser notifications are not supported on this device');
      return;
    }
    if (notifyEnabled) {
      localStorage.setItem('kb_wicket_notify', 'false');
      setNotifyEnabled(false);
      toast('Wicket alerts disabled');
      return;
    }
    const perm = await Notification.requestPermission();
    if (perm === 'granted') {
      localStorage.setItem('kb_wicket_notify', 'true');
      setNotifyEnabled(true);
      toast.success('Wicket push alerts enabled!');
    } else {
      toast.error('Notification permission denied');
    }
  };

  if (!match) {
    return (
      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 p-6 animate-pulse">
        <div className="h-6 w-48 bg-slate-200 dark:bg-navy-700 rounded mb-4" />
        <div className="h-12 w-64 bg-slate-200 dark:bg-navy-700 rounded" />
      </div>
    );
  }

  return (
    <section
      aria-live="polite"
      className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 shadow-sm overflow-hidden"
    >
      <div className="px-5 py-3 border-b border-slate-200 dark:border-slate-800 flex flex-wrap items-center justify-between gap-2 bg-slate-50 dark:bg-navy-800/60">
        <div className="flex items-center gap-2.5 flex-wrap">
          <span className="text-xs font-bold uppercase tracking-wider px-2 py-0.5 rounded bg-emerald-500/15 text-emerald-700 dark:text-emerald-400">
            Simulated T20
          </span>
          <span className="text-sm font-medium text-slate-600 dark:text-slate-300">
            {match.title}
          </span>
          <span className="text-xs text-slate-500 dark:text-slate-400">
            Cycle #{match.currentCycle} • Inn {match.currentInningsNumber}
          </span>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={toggleNotifications}
            aria-label={notifyEnabled ? 'Disable wicket alerts' : 'Enable wicket alerts'}
            className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium border transition-colors ${
              notifyEnabled
                ? 'bg-indigo-500/15 text-indigo-600 dark:text-indigo-300 border-indigo-500/30'
                : 'border-slate-200 dark:border-slate-700 text-slate-500 dark:text-slate-400 hover:bg-slate-100 dark:hover:bg-navy-700'
            }`}
          >
            {notifyEnabled ? <Bell className="w-3.5 h-3.5" /> : <BellOff className="w-3.5 h-3.5" />}
            <span className="hidden sm:inline">{notifyEnabled ? 'Alerts On' : 'Wicket Alerts'}</span>
          </button>
          <ConnectionBadge status={status} lastSeq={lastSeq} onReconnect={onReconnect} />
        </div>
      </div>

      <div className="p-5 sm:p-6 flex flex-col md:flex-row md:items-center justify-between gap-6">
        <div>
          <div className="flex items-center gap-3 mb-2">
            <span className="inline-flex items-center justify-center w-9 h-9 rounded-full bg-blue-600 text-white text-xs font-bold">
              {score?.battingTeamShort || match.teamA?.shortName || 'IND'}
            </span>
            <h1 className="text-xl sm:text-2xl font-bold">
              {score?.battingTeam || match.teamA?.name}
            </h1>
            <span className="text-sm text-slate-500 dark:text-slate-400">vs</span>
            <span className="text-base font-medium text-slate-600 dark:text-slate-300">
              {score?.bowlingTeam || match.teamB?.name}
            </span>
          </div>

          <div className="flex items-baseline gap-3 flex-wrap">
            <div className="text-4xl sm:text-5xl font-extrabold tracking-tight tabular-nums">
              {score ? `${score.runs}/${score.wickets}` : '0/0'}
            </div>
            <div className="text-lg sm:text-xl font-semibold text-slate-500 dark:text-slate-400 tabular-nums">
              ({score?.overs || '0.0'} / {match.oversPerInnings} ov)
            </div>
          </div>

          {match.resultSummary && (
            <div className="mt-2 inline-block px-3 py-1 rounded-lg bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 text-sm font-semibold">
              {match.resultSummary}
            </div>
          )}
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-center">
          <StatPill label="CRR" value={score ? Number(score.currentRunRate).toFixed(2) : '0.00'} />
          <StatPill
            label="RRR"
            value={score?.requiredRunRate != null ? Number(score.requiredRunRate).toFixed(2) : '—'}
          />
          <StatPill label="Target" value={score?.target ?? '—'} />
          <StatPill label="Balls Left" value={score?.ballsRemaining ?? match.oversPerInnings * 6} />
        </div>
      </div>

      {recentBalls.length > 0 && (
        <div className="px-5 py-3 border-t border-slate-200 dark:border-slate-800 flex items-center gap-2 overflow-x-auto scrollbar-thin">
          <span className="text-xs font-semibold uppercase tracking-wider text-slate-500 dark:text-slate-400 shrink-0 mr-1">
            Recent
          </span>
          {recentBalls.map((b, idx) => (
            <span
              key={idx}
              className={`min-w-[32px] h-8 px-2 rounded-full flex items-center justify-center text-xs font-bold shrink-0 ${getShortBallBadge(b)}`}
            >
              {b}
            </span>
          ))}
        </div>
      )}
    </section>
  );
}

function StatPill({ label, value }) {
  return (
    <div className="rounded-xl bg-slate-100 dark:bg-navy-800 px-3.5 py-2.5 border border-slate-200/70 dark:border-slate-700/60">
      <div className="text-[11px] uppercase tracking-wider font-semibold text-slate-500 dark:text-slate-400">
        {label}
      </div>
      <div className="text-lg font-bold tabular-nums mt-0.5">{value}</div>
    </div>
  );
}
