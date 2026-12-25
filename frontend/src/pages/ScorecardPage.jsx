import { useEffect, useState, useCallback } from 'react';
import { useParams } from 'react-router-dom';
import { BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer, CartesianGrid } from 'recharts';
import { RefreshCw } from 'lucide-react';
import api, { extractErrorMessage } from '../services/api';
import { saveScorecardCache, loadScorecardCache } from '../utils/formatters';

export default function ScorecardPage() {
  const { id = 'demo' } = useParams();
  const [data, setData] = useState(null);
  const [selectedIdx, setSelectedIdx] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    try {
      setError('');
      const res = await api.get(`/api/matches/${id}/scorecard`);
      setData(res.data);
      saveScorecardCache(`${id}_full`, res.data);
      if (res.data?.innings?.length > 0 && selectedIdx >= res.data.innings.length) {
        setSelectedIdx(res.data.innings.length - 1);
      }
    } catch (err) {
      const cached = loadScorecardCache(`${id}_full`);
      if (cached?.data) setData(cached.data);
      setError(extractErrorMessage(err, 'Failed to load scorecard'));
    } finally {
      setLoading(false);
    }
  }, [id, selectedIdx]);

  useEffect(() => {
    load();
    const timer = setInterval(load, 6000);
    return () => clearInterval(timer);
  }, [load]);

  if (loading && !data) {
    return <div className="py-12 text-center text-sm text-slate-500">Loading scorecard...</div>;
  }

  const inningsList = data?.innings || [];
  const inn = inningsList[selectedIdx] || inningsList[0];

  const chartData = (inn?.batting || []).slice(0, 8).map((b) => ({
    name: b.player.split(' ').slice(-1)[0],
    runs: b.runs,
  }));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-extrabold">Detailed Scorecard</h1>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            {data?.title} • Cycle #{data?.currentCycle} • {data?.simulated ? 'Simulated T20' : 'Match'}
          </p>
        </div>
        <button type="button" onClick={load} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-slate-300 dark:border-slate-700 text-sm font-medium hover:bg-slate-100 dark:hover:bg-navy-800">
          <RefreshCw className="w-4 h-4" /> Refresh
        </button>
      </div>

      {error && (
        <div className="p-3 rounded-xl bg-amber-500/15 border border-amber-500/30 text-amber-600 dark:text-amber-300 text-sm">{error}</div>
      )}

      {inningsList.length > 1 && (
        <div className="flex gap-2">
          {inningsList.map((i, idx) => (
            <button
              key={i.inningsId}
              type="button"
              onClick={() => setSelectedIdx(idx)}
              className={`px-4 py-2 rounded-xl text-sm font-semibold transition-colors ${
                selectedIdx === idx
                  ? 'bg-emerald-500 text-navy-950'
                  : 'bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 hover:bg-slate-100 dark:hover:bg-navy-800'
              }`}
            >
              {i.battingTeamShort} ({i.totalRuns}/{i.wickets})
            </button>
          ))}
        </div>
      )}

      {!inn ? (
        <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 p-8 text-center text-sm text-slate-500">
          No innings data recorded yet.
        </div>
      ) : (
        <>
          <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 overflow-hidden">
            <div className="px-5 py-3.5 border-b border-slate-200 dark:border-slate-800 flex flex-wrap justify-between items-center gap-2 bg-slate-50 dark:bg-navy-800/60">
              <h2 className="font-bold">{inn.battingTeam} Batting</h2>
              <span className="font-extrabold tabular-nums">
                {inn.totalRuns}/{inn.wickets} ({inn.overs} ov, RR {Number(inn.currentRunRate).toFixed(2)})
              </span>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead className="text-left text-xs uppercase text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-slate-800">
                  <tr>
                    <th className="px-5 py-3">Batter</th>
                    <th className="px-3 py-3 text-right">R</th>
                    <th className="px-3 py-3 text-right">B</th>
                    <th className="px-3 py-3 text-right">4s</th>
                    <th className="px-3 py-3 text-right">6s</th>
                    <th className="px-5 py-3 text-right">SR</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                  {inn.batting.map((b) => (
                    <tr key={b.player} className="hover:bg-slate-50 dark:hover:bg-navy-800/40">
                      <td className="px-5 py-3">
                        <div className="font-semibold">{b.player}{b.batting ? ' *' : ''}</div>
                        <div className="text-xs text-slate-500">{b.dismissal}</div>
                      </td>
                      <td className="px-3 py-3 text-right font-bold tabular-nums">{b.runs}</td>
                      <td className="px-3 py-3 text-right tabular-nums text-slate-500">{b.balls}</td>
                      <td className="px-3 py-3 text-right tabular-nums">{b.fours}</td>
                      <td className="px-3 py-3 text-right tabular-nums">{b.sixes}</td>
                      <td className="px-5 py-3 text-right tabular-nums">{Number(b.strikeRate).toFixed(1)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="px-5 py-3 border-t border-slate-200 dark:border-slate-800 text-sm flex flex-wrap justify-between gap-2 bg-slate-50/70 dark:bg-navy-800/30">
              <span><strong>Extras:</strong> {inn.extras.total} (wd {inn.extras.wides}, nb {inn.extras.noBalls}, b {inn.extras.byes}, lb {inn.extras.legByes})</span>
              <span><strong>Total:</strong> {inn.totalRuns}/{inn.wickets} ({inn.overs} ov)</span>
            </div>
          </div>

          <div className="grid lg:grid-cols-12 gap-6">
            <div className="lg:col-span-7 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 overflow-hidden">
              <div className="px-5 py-3.5 border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-navy-800/60">
                <h2 className="font-bold">{inn.bowlingTeam} Bowling</h2>
              </div>
              <div className="overflow-x-auto">
                <table className="w-full text-sm">
                  <thead className="text-left text-xs uppercase text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-slate-800">
                    <tr>
                      <th className="px-5 py-3">Bowler</th>
                      <th className="px-3 py-3 text-right">O</th>
                      <th className="px-3 py-3 text-right">M</th>
                      <th className="px-3 py-3 text-right">R</th>
                      <th className="px-3 py-3 text-right">W</th>
                      <th className="px-5 py-3 text-right">Econ</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                    {inn.bowling.map((bw) => (
                      <tr key={bw.player}>
                        <td className="px-5 py-3 font-semibold">{bw.player}</td>
                        <td className="px-3 py-3 text-right tabular-nums">{bw.overs}</td>
                        <td className="px-3 py-3 text-right tabular-nums">{bw.maidens}</td>
                        <td className="px-3 py-3 text-right tabular-nums">{bw.runs}</td>
                        <td className="px-3 py-3 text-right font-bold tabular-nums text-emerald-600 dark:text-emerald-400">{bw.wickets}</td>
                        <td className="px-5 py-3 text-right tabular-nums">{Number(bw.economy).toFixed(2)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>

            <div className="lg:col-span-5 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 p-5">
              <h2 className="font-bold mb-4">Top Batters — Runs</h2>
              {chartData.length > 0 ? (
                <div className="h-56">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={chartData}>
                      <CartesianGrid strokeDasharray="3 3" stroke="rgba(148,163,184,0.2)" />
                      <XAxis dataKey="name" tick={{ fontSize: 11, fill: '#94a3b8' }} />
                      <YAxis tick={{ fontSize: 11, fill: '#94a3b8' }} />
                      <Tooltip contentStyle={{ backgroundColor: '#0b1326', border: '1px solid #334155', borderRadius: 8 }} />
                      <Bar dataKey="runs" fill="#10b981" radius={[6, 6, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              ) : (
                <p className="text-sm text-slate-500">No batting chart data yet.</p>
              )}
            </div>
          </div>

          {inn.fallOfWickets?.length > 0 && (
            <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 p-5">
              <h2 className="font-bold mb-3">Fall of Wickets</h2>
              <div className="flex flex-wrap gap-2">
                {inn.fallOfWickets.map((f) => (
                  <span key={f.wicketNumber} className="px-3 py-1.5 rounded-lg bg-rose-500/10 border border-rose-500/20 text-xs font-medium">
                    <strong>{f.wicketNumber}-{f.teamRuns}</strong> ({f.player}, {f.overDisplay})
                  </span>
                ))}
              </div>
            </div>
          )}
        </>
      )}
    </div>
  );
}
