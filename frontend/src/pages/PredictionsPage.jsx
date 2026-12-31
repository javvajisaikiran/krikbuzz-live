import { useEffect, useState, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import { Target, Lock, CheckCircle2, Loader2 } from 'lucide-react';
import toast from 'react-hot-toast';
import api, { extractErrorMessage } from '../services/api';
import { useAuth } from '../context/AuthContext';
import { useMatchSocket } from '../hooks/useMatchSocket';

const BUCKETS = [
  { id: '0-5', label: '0–5 Runs', desc: 'Tight bowling / wickets' },
  { id: '6-10', label: '6–10 Runs', desc: 'Balanced over' },
  { id: '11+', label: '11+ Runs', desc: 'Big-hitting over' },
];

export default function PredictionsPage() {
  const { id = 'demo' } = useParams();
  const { isAuthenticated } = useAuth();
  const [statusData, setStatusData] = useState(null);
  const [selected, setSelected] = useState('6-10');
  const [submitting, setSubmitting] = useState(false);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');

  const load = useCallback(async () => {
    setLoadError('');
    try {
      const res = await api.get(`/api/matches/${id}/predictions/status`);
      setStatusData(res.data);
    } catch (err) {
      setLoadError(extractErrorMessage(err, 'Unable to load prediction status'));
    } finally {
      setLoading(false);
    }
  }, [id]);

  useMatchSocket(id, {
    onBall: () => load(),
    onLeaderboard: () => load(),
    onPredictionUpdate: () => load(),
  });

  useEffect(() => {
    if (isAuthenticated) load();
    else setLoading(false);
  }, [isAuthenticated, load]);

  const handleSubmit = async () => {
    if (!statusData || !statusData.nextOverOpen) return;
    setSubmitting(true);
    try {
      await api.post(`/api/matches/${id}/predictions`, {
        innings: statusData.currentInnings,
        over: statusData.nextOver,
        bucket: selected,
      });
      toast.success(`Prediction "${selected}" locked in for Over ${statusData.nextOver}!`);
      await load();
    } catch (err) {
      toast.error(extractErrorMessage(err, 'Could not submit prediction'));
      load();
    } finally {
      setSubmitting(false);
    }
  };

  if (!isAuthenticated) {
    return (
      <div className="max-w-lg mx-auto py-12 text-center space-y-4">
        <div className="w-12 h-12 rounded-2xl bg-emerald-500/15 text-emerald-500 flex items-center justify-center mx-auto">
          <Target className="w-6 h-6" />
        </div>
        <h1 className="text-2xl font-extrabold">Predict Every Over</h1>
        <p className="text-slate-500 dark:text-slate-400">
          Log in to predict runs for the upcoming over (10 pts exact, 3 pts adjacent, 0 pts miss) and climb the leaderboard.
        </p>
        <div className="flex justify-center gap-3">
          <Link to="/login" className="px-5 py-2.5 rounded-xl bg-emerald-500 text-navy-950 font-bold">Log in</Link>
          <Link to="/signup" className="px-5 py-2.5 rounded-xl border border-slate-300 dark:border-slate-700 font-semibold">Sign up</Link>
        </div>
      </div>
    );
  }

  if (loading && !statusData) {
    return <div className="py-12 text-center text-sm text-slate-500">Loading prediction window...</div>;
  }

  const alreadyPicked = statusData?.userNextPrediction;

  return (
    <div className="max-w-3xl mx-auto space-y-6">
      <div className="flex items-center justify-between gap-4 flex-wrap">
        <div>
          <h1 className="text-2xl font-extrabold">Over Predictions</h1>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            Exact bucket: <strong>10 pts</strong> • Adjacent: <strong>3 pts</strong> • Miss: <strong>0 pts</strong>
          </p>
        </div>
        <Link to={`/match/${id}/leaderboard`} className="text-sm font-semibold text-emerald-600 dark:text-emerald-400 hover:underline">
          View Leaderboard →
        </Link>
      </div>

      {loadError && (
        <div role="alert" className="flex items-center justify-between gap-3 rounded-xl bg-rose-500/10 p-3 text-sm text-rose-600 dark:text-rose-400">
          <span>{loadError}</span>
          <button type="button" onClick={load} className="font-semibold underline">
            Retry
          </button>
        </div>
      )}

      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 p-6 space-y-5">
        <div className="flex items-center justify-between flex-wrap gap-2">
          <div>
            <div className="text-xs uppercase font-semibold text-slate-500">Upcoming Prediction Window</div>
            <h2 className="text-xl font-bold mt-0.5">
              Over {statusData?.nextOver} <span className="text-sm font-normal text-slate-500">(Innings #{statusData?.currentInnings})</span>
            </h2>
          </div>
          {statusData?.nextOverOpen ? (
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-emerald-500/15 text-emerald-600 dark:text-emerald-400 text-xs font-bold">
              <CheckCircle2 className="w-3.5 h-3.5" /> Open
            </span>
          ) : (
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-amber-500/15 text-amber-600 dark:text-amber-400 text-xs font-bold">
              <Lock className="w-3.5 h-3.5" /> Locked
            </span>
          )}
        </div>

        {alreadyPicked ? (
          <div className="p-4 rounded-xl bg-emerald-500/10 border border-emerald-500/30 text-sm">
            You predicted <strong>{alreadyPicked.bucket} runs</strong> for Over {alreadyPicked.over}.
            Waiting for the over to complete to score automatically!
          </div>
        ) : (
          <>
            <div className="grid sm:grid-cols-3 gap-3">
              {BUCKETS.map((b) => (
                <button
                  key={b.id}
                  type="button"
                  onClick={() => setSelected(b.id)}
                  aria-pressed={selected === b.id}
                  className={`p-4 rounded-xl border text-left transition-all ${
                    selected === b.id
                      ? 'border-emerald-500 bg-emerald-500/15 ring-2 ring-emerald-500/30'
                      : 'border-slate-200 dark:border-slate-700 hover:bg-slate-50 dark:hover:bg-navy-800'
                  }`}
                >
                  <div className="font-extrabold text-lg">{b.label}</div>
                  <div className="text-xs text-slate-500 dark:text-slate-400 mt-1">{b.desc}</div>
                </button>
              ))}
            </div>

            <button
              type="button"
              onClick={handleSubmit}
              disabled={!statusData?.nextOverOpen || submitting}
              className="w-full py-3 rounded-xl bg-emerald-500 hover:bg-emerald-600 disabled:opacity-50 text-navy-950 font-bold flex items-center justify-center gap-2 transition-colors"
            >
              {submitting && <Loader2 className="w-4 h-4 animate-spin" />}
              Submit Prediction for Over {statusData?.nextOver}
            </button>
          </>
        )}
      </div>

      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 overflow-hidden">
        <div className="px-5 py-3.5 border-b border-slate-200 dark:border-slate-800 font-bold">
          Your Prediction History
        </div>
        {!statusData?.history?.length ? (
          <div className="p-6 text-center text-sm text-slate-500">No predictions submitted yet.</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="text-left text-xs uppercase text-slate-500 border-b border-slate-200 dark:border-slate-800">
                <tr>
                  <th className="px-5 py-3">Over</th>
                  <th className="px-3 py-3">Pick</th>
                  <th className="px-3 py-3">Actual</th>
                  <th className="px-3 py-3">Status</th>
                  <th className="px-5 py-3 text-right">Points</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                {statusData.history.map((p) => (
                  <tr key={p.id}>
                    <td className="px-5 py-3 font-medium">Inn {p.innings} • Ov {p.over}</td>
                    <td className="px-3 py-3 font-bold">{p.bucket}</td>
                    <td className="px-3 py-3 tabular-nums">{p.actualRuns ?? '—'}</td>
                    <td className="px-3 py-3">
                      <span className={`text-xs px-2 py-0.5 rounded-full font-semibold ${
                        p.status === 'SCORED' ? 'bg-emerald-500/15 text-emerald-600 dark:text-emerald-400'
                          : p.status === 'VOID' ? 'bg-slate-500/15 text-slate-500'
                          : 'bg-amber-500/15 text-amber-600 dark:text-amber-400'
                      }`}>{p.status}</span>
                    </td>
                    <td className="px-5 py-3 text-right font-extrabold tabular-nums">{p.points ?? '—'}</td>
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
