import { useEffect, useState, useCallback } from 'react';
import { Shield, Play, Pause, StepForward, RotateCcw, RefreshCw } from 'lucide-react';
import toast from 'react-hot-toast';
import api, { extractErrorMessage } from '../services/api';

export default function AdminPage() {
  const [status, setStatus] = useState(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      const res = await api.get('/api/admin/status?matchId=demo');
      setStatus(res.data);
    } catch (err) {
      toast.error(extractErrorMessage(err, 'Unable to load admin status'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
    const t = setInterval(load, 4000);
    return () => clearInterval(t);
  }, [load]);

  const control = async (payload, label) => {
    setBusy(true);
    try {
      await api.post('/api/matches/demo/simulate', payload);
      toast.success(label);
      await load();
    } catch (err) {
      toast.error(extractErrorMessage(err, 'Action failed'));
    } finally {
      setBusy(false);
    }
  };

  if (loading && !status) {
    return <div className="py-12 text-center text-sm text-slate-500">Loading admin dashboard...</div>;
  }

  const sim = status?.simulator || {};
  const ai = status?.ai || {};

  return (
    <div className="max-w-5xl mx-auto space-y-6">
      <div className="flex items-center justify-between flex-wrap gap-3">
        <div>
          <h1 className="text-2xl font-extrabold flex items-center gap-2">
            <Shield className="w-6 h-6 text-amber-400" /> Admin Control Centre
          </h1>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            Authorized simulation & operational telemetry (no secrets exposed).
          </p>
        </div>
        <button type="button" onClick={load} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-slate-300 dark:border-slate-700 text-sm">
          <RefreshCw className="w-4 h-4" /> Refresh
        </button>
      </div>

      <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <MetricCard label="Simulator" value={sim.paused ? 'PAUSED' : sim.enabled ? 'RUNNING' : 'OFF'} />
        <MetricCard label="Last Sequence" value={`#${sim.lastSeq ?? 0}`} />
        <MetricCard label="Connected Clients" value={sim.connectedClients ?? 0} />
        <MetricCard label="Match Cycle" value={`#${sim.currentCycle ?? 1}`} />
      </div>

      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 p-6 space-y-4">
        <h2 className="font-bold text-base">Simulation Controls</h2>
        <div className="flex flex-wrap gap-3">
          <button
            type="button"
            disabled={busy}
            onClick={() => control({ action: 'pause' }, 'Simulator paused')}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-amber-500/20 text-amber-700 dark:text-amber-300 font-semibold text-sm hover:bg-amber-500/30"
          >
            <Pause className="w-4 h-4" /> Pause
          </button>
          <button
            type="button"
            disabled={busy}
            onClick={() => control({ action: 'resume' }, 'Simulator resumed')}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-emerald-500/20 text-emerald-700 dark:text-emerald-300 font-semibold text-sm hover:bg-emerald-500/30"
          >
            <Play className="w-4 h-4" /> Resume
          </button>
          <button
            type="button"
            disabled={busy}
            onClick={() => control({ balls: 1 }, 'Generated 1 delivery')}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-blue-500/20 text-blue-700 dark:text-blue-300 font-semibold text-sm hover:bg-blue-500/30"
          >
            <StepForward className="w-4 h-4" /> Step +1 Ball
          </button>
          <button
            type="button"
            disabled={busy}
            onClick={() => control({ balls: 6 }, 'Generated 6 deliveries')}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-indigo-500/20 text-indigo-700 dark:text-indigo-300 font-semibold text-sm hover:bg-indigo-500/30"
          >
            <StepForward className="w-4 h-4" /> Step +6 Balls
          </button>
          <button
            type="button"
            disabled={busy}
            onClick={() => control({ action: 'next_cycle' }, 'Started next demo match cycle')}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-slate-200 dark:bg-navy-800 font-semibold text-sm hover:bg-slate-300 dark:hover:bg-navy-700"
          >
            <RotateCcw className="w-4 h-4" /> New Cycle
          </button>
        </div>
      </div>

      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 p-6 space-y-3">
        <h2 className="font-bold text-base">AI Commentary Status</h2>
        <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-3 text-sm">
          <div className="p-3 rounded-xl bg-slate-100 dark:bg-navy-800">Provider: <strong>{ai.provider || 'none'}</strong></div>
          <div className="p-3 rounded-xl bg-slate-100 dark:bg-navy-800">Configured: <strong>{ai.configured ? 'Yes' : 'No'}</strong></div>
          <div className="p-3 rounded-xl bg-slate-100 dark:bg-navy-800">AI Generated: <strong>{ai.generatedCommentary ?? 0}</strong></div>
          <div className="p-3 rounded-xl bg-slate-100 dark:bg-navy-800">Pending / Fallback: <strong>{(ai.pendingCommentary ?? 0) + (ai.failedCommentary ?? 0)}</strong></div>
        </div>
        <div className="text-xs text-slate-500">Leader node ID: <code>{sim.instanceId}</code></div>
      </div>
    </div>
  );
}

function MetricCard({ label, value }) {
  return (
    <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 p-5">
      <div className="text-xs uppercase font-semibold text-slate-500 dark:text-slate-400">{label}</div>
      <div className="text-2xl font-extrabold mt-1 tabular-nums">{value}</div>
    </div>
  );
}
