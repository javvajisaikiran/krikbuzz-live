import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Radio, ShieldCheck, Sparkles, Target, MessageSquare, Zap, ArrowRight } from 'lucide-react';
import api from '../services/api';

export default function LandingPage() {
  const [match, setMatch] = useState(null);

  useEffect(() => {
    api.get('/api/matches')
      .then((res) => {
        const list = res.data || [];
        setMatch(list.find((m) => m.id === 'demo') || list[0] || null);
      })
      .catch(() => {});
  }, []);

  const features = [
    { icon: Radio, title: 'Sub-Second WebSocket', desc: 'Native WebSocket streaming with sequence-cursor reconnect replay so you never miss a ball.' },
    { icon: Target, title: 'Over Predictions', desc: 'Predict 0–5, 6–10, or 11+ runs before each over locks, earn 10/3/0 points, climb the leaderboard.' },
    { icon: MessageSquare, title: 'Moderated Fan Chat', desc: 'Real-time match chat protected by rolling rate limits and layered AI safety moderation.' },
    { icon: Sparkles, title: 'Grounded AI Assistant', desc: 'Ask the Match answers using verified database statistics — never invented numbers.' },
    { icon: Zap, title: 'Async AI Commentary', desc: 'Live scores never wait on LLMs. Factual commentary streams immediately, AI upgrades in place.' },
    { icon: ShieldCheck, title: 'Production Security', desc: 'JWT auth, BCrypt hashing, server-side fan/admin RBAC, and transactional MySQL persistence.' },
  ];

  const score = match?.currentScore;

  return (
    <div className="space-y-12 py-4">
      <section className="grid lg:grid-cols-12 gap-8 items-center">
        <div className="lg:col-span-7 space-y-6">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-emerald-500/15 text-emerald-700 dark:text-emerald-400 text-xs font-semibold border border-emerald-500/25">
            <span className="h-2 w-2 rounded-full bg-emerald-500 animate-pulse" />
            AI-Powered Real-Time Cricket Match Centre
          </div>
          <h1 className="text-4xl sm:text-5xl font-extrabold tracking-tight leading-tight">
            Every ball. <span className="text-emerald-500">Under a second.</span> Zero missed deliveries.
          </h1>
          <p className="text-base sm:text-lg text-slate-600 dark:text-slate-300 max-w-2xl">
            Follow our continuously simulated India vs Australia T20 match with native WebSocket updates,
            network-drop replay recovery, live over predictions, moderated fan chat, and grounded Gemini AI insights.
          </p>
          <div className="flex flex-wrap gap-3">
            <Link
              to="/match/demo"
              className="inline-flex items-center gap-2 px-6 py-3 rounded-xl bg-emerald-500 hover:bg-emerald-600 text-navy-950 font-bold transition-colors shadow-sm"
            >
              Join Live Match <ArrowRight className="w-4 h-4" />
            </Link>
            <Link
              to="/signup"
              className="inline-flex items-center gap-2 px-6 py-3 rounded-xl border border-slate-300 dark:border-slate-700 hover:bg-slate-100 dark:hover:bg-navy-800 font-semibold transition-colors"
            >
              Create Fan Account
            </Link>
          </div>
        </div>

        <div className="lg:col-span-5">
          <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 shadow-lg p-6 space-y-5">
            <div className="flex items-center justify-between">
              <span className="text-xs font-bold uppercase tracking-wider px-2.5 py-1 rounded-full bg-rose-500/15 text-rose-500">
                Simulated Match Live
              </span>
              <span className="text-xs font-mono text-slate-500">
                {match ? `seq #${match.lastSeq}` : 'Connecting...'}
              </span>
            </div>
            <div>
              <div className="text-sm text-slate-500 dark:text-slate-400 font-medium">
                {match?.title || 'India vs Australia — Simulated T20'}
              </div>
              <div className="mt-2 flex items-baseline gap-3">
                <span className="text-4xl font-extrabold tabular-nums">
                  {score ? `${score.battingTeamShort} ${score.runs}/${score.wickets}` : 'IND —/—'}
                </span>
                <span className="text-lg font-semibold text-slate-500 tabular-nums">
                  {score ? `(${score.overs} ov)` : ''}
                </span>
              </div>
              {score && (
                <div className="mt-2 text-xs text-slate-500 dark:text-slate-400">
                  CRR: <strong className="text-slate-900 dark:text-slate-100">{Number(score.currentRunRate).toFixed(2)}</strong>
                  {score.target != null && (
                    <> • Target: <strong className="text-slate-900 dark:text-slate-100">{score.target}</strong></>
                  )}
                </div>
              )}
            </div>
            <div className="grid grid-cols-2 gap-3 pt-2 border-t border-slate-200 dark:border-slate-800">
              <Link
                to="/match/demo"
                className="text-center py-2.5 rounded-xl bg-emerald-500/15 text-emerald-700 dark:text-emerald-400 font-semibold text-sm hover:bg-emerald-500/25 transition-colors"
              >
                Open Match Centre
              </Link>
              <Link
                to="/match/demo/predictions"
                className="text-center py-2.5 rounded-xl bg-slate-100 dark:bg-navy-800 font-semibold text-sm hover:bg-slate-200 dark:hover:bg-navy-700 transition-colors"
              >
                Make Prediction
              </Link>
            </div>
            <p className="text-[11px] text-slate-500 dark:text-slate-400">
              Note: This is a continuously simulated T20 fixture generated by the Krikbuzz Live backend engine, not a real-world match.
            </p>
          </div>
        </div>
      </section>

      <section className="grid sm:grid-cols-2 lg:grid-cols-3 gap-5">
        {features.map((f) => {
          const Icon = f.icon;
          return (
            <div
              key={f.title}
              className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 p-5 space-y-2.5 hover:border-emerald-500/40 transition-colors"
            >
              <div className="w-10 h-10 rounded-xl bg-emerald-500/15 text-emerald-600 dark:text-emerald-400 flex items-center justify-center">
                <Icon className="w-5 h-5" />
              </div>
              <h2 className="font-bold text-base">{f.title}</h2>
              <p className="text-sm text-slate-600 dark:text-slate-400 leading-relaxed">{f.desc}</p>
            </div>
          );
        })}
      </section>
    </div>
  );
}
