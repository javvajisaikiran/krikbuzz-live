import { useEffect, useState, useCallback } from 'react';
import { useParams } from 'react-router-dom';
import { Trophy, Medal } from 'lucide-react';
import api from '../services/api';
import { useMatchSocket } from '../hooks/useMatchSocket';

export default function LeaderboardPage() {
  const { id = 'demo' } = useParams();
  const [data, setData] = useState({ leaderboard: [], currentUser: null });
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    try {
      const res = await api.get(`/api/matches/${id}/leaderboard`);
      setData(res.data || { leaderboard: [], currentUser: null });
    } finally {
      setLoading(false);
    }
  }, [id]);

  useMatchSocket(id, {
    onLeaderboard: () => load(),
  });

  useEffect(() => {
    load();
  }, [load]);

  const rows = data.leaderboard || [];
  const top3 = rows.slice(0, 3);

  return (
    <div className="max-w-4xl mx-auto space-y-6">
      <div className="flex items-center justify-between flex-wrap gap-3">
        <div>
          <h1 className="text-2xl font-extrabold flex items-center gap-2">
            <Trophy className="w-6 h-6 text-amber-400" /> Live Leaderboard
          </h1>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            Updated automatically as each over completes. Tie-break: Points → Exact Picks → Fewer Attempts.
          </p>
        </div>
        {data.currentUser && (
          <div className="px-4 py-2 rounded-xl bg-emerald-500/15 border border-emerald-500/30 text-sm font-semibold">
            Your Rank: <strong>#{data.currentUser.rank}</strong> ({data.currentUser.totalPoints} pts)
          </div>
        )}
      </div>

      {top3.length > 0 && (
        <div className="grid sm:grid-cols-3 gap-4">
          {top3.map((entry, idx) => (
            <div
              key={entry.userId}
              className={`rounded-2xl border p-5 text-center ${
                idx === 0
                  ? 'border-amber-500/50 bg-amber-500/10'
                  : 'border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900'
              }`}
            >
              <Medal className={`w-7 h-7 mx-auto mb-2 ${idx === 0 ? 'text-amber-400' : idx === 1 ? 'text-slate-400' : 'text-amber-700'}`} />
              <div className="text-xs font-bold uppercase text-slate-500">Rank #{entry.rank}</div>
              <div className="font-extrabold text-lg mt-1 truncate">{entry.name}</div>
              <div className="text-2xl font-extrabold text-emerald-500 tabular-nums mt-1">{entry.totalPoints} pts</div>
              <div className="text-xs text-slate-500 mt-1">{entry.correctPredictions} exact • {Number(entry.accuracy).toFixed(1)}% acc</div>
            </div>
          ))}
        </div>
      )}

      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 overflow-hidden">
        {loading ? (
          <div className="p-8 text-center text-sm text-slate-500">Loading leaderboard...</div>
        ) : rows.length === 0 ? (
          <div className="p-8 text-center text-sm text-slate-500">
            No scored predictions yet. Be the first to predict the upcoming over!
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="text-left text-xs uppercase text-slate-500 border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-navy-800/50">
                <tr>
                  <th className="px-5 py-3">Rank</th>
                  <th className="px-4 py-3">Fan</th>
                  <th className="px-3 py-3 text-right">Points</th>
                  <th className="px-3 py-3 text-right">Exact</th>
                  <th className="px-3 py-3 text-right">Total</th>
                  <th className="px-5 py-3 text-right">Accuracy</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                {rows.map((r) => (
                  <tr
                    key={r.userId}
                    className={r.currentUser ? 'bg-emerald-500/10 font-semibold' : 'hover:bg-slate-50 dark:hover:bg-navy-800/40'}
                  >
                    <td className="px-5 py-3 font-bold tabular-nums">#{r.rank}</td>
                    <td className="px-4 py-3">
                      {r.name} {r.currentUser && <span className="text-[10px] ml-1 px-1.5 py-0.5 rounded bg-emerald-500 text-navy-950 font-bold uppercase">You</span>}
                    </td>
                    <td className="px-3 py-3 text-right font-extrabold tabular-nums text-emerald-600 dark:text-emerald-400">{r.totalPoints}</td>
                    <td className="px-3 py-3 text-right tabular-nums">{r.correctPredictions}</td>
                    <td className="px-3 py-3 text-right tabular-nums">{r.totalPredictions}</td>
                    <td className="px-5 py-3 text-right tabular-nums">{Number(r.accuracy).toFixed(1)}%</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
