import { useEffect, useState, useRef, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import { Sparkles, Target, MessageSquare, ClipboardList, RefreshCw } from 'lucide-react';
import api, { extractErrorMessage } from '../services/api';
import { useMatchSocket } from '../hooks/useMatchSocket';
import ScoreboardHero from '../components/ScoreboardHero';
import { getDeliveryBadge, formatTime, saveScorecardCache, loadScorecardCache } from '../utils/formatters';
import { mergeBalls } from '../utils/liveFeed';

export default function LiveMatchPage() {
  const { id = 'demo' } = useParams();
  const [match, setMatch] = useState(null);
  const [score, setScore] = useState(null);
  const [balls, setBalls] = useState([]);
  const [summaries, setSummaries] = useState([]);
  const [error, setError] = useState('');
  const [staleCache, setStaleCache] = useState(false);
  const latestScoreSeq = useRef(0);
  const ballsRef = useRef([]);
  const scoreRef = useRef(null);

  const mergeBall = useCallback((incoming) => {
    if (!incoming || typeof incoming.seq !== 'number') return;
    const merged = mergeBalls(ballsRef.current, [incoming]);
    ballsRef.current = merged;
    setBalls(merged);
    if (incoming.seq >= latestScoreSeq.current && incoming.score) {
      latestScoreSeq.current = incoming.seq;
      scoreRef.current = incoming.score;
      setScore(incoming.score);
    }
  }, []);

  const updateCommentary = useCallback((msg) => {
    const updated = ballsRef.current.map((ball) =>
      ball.seq === msg.seq
        ? { ...ball, commentary: msg.commentary, commentarySource: msg.commentarySource, commentaryStatus: msg.commentaryStatus }
        : ball
    );
    ballsRef.current = updated;
    setBalls(updated);
  }, []);

  const { status, lastSeq, lastUpdated, syncSeq, reconnectNow } = useMatchSocket(id, {
    onBall: mergeBall,
    onCommentaryUpdate: updateCommentary,
    onInningsSummary: (s) => {
      if (s) setSummaries((prev) => [s, ...prev.filter((x) => x.innings !== s.innings)]);
    },
  });

  useEffect(() => {
    ballsRef.current = [];
    scoreRef.current = null;
    latestScoreSeq.current = 0;
    setMatch(null);
    setScore(null);
    setBalls([]);
  }, [id]);

  const loadSnapshot = useCallback(async () => {
    try {
      setError('');
      setStaleCache(false);
      const [mRes, bRes, sRes] = await Promise.all([
        api.get(`/api/matches/${id}`),
        api.get(`/api/matches/${id}/balls?since=0`),
        api.get(`/api/matches/${id}/summaries`),
      ]);
      setMatch(mRes.data);
      const snapshotSeq = Math.max(
        Number(mRes.data.lastSeq) || 0,
        ...(bRes.data?.balls || []).map((ball) => Number(ball.seq) || 0)
      );
      const hasNewerLiveScore = latestScoreSeq.current > snapshotSeq;
      if (!hasNewerLiveScore) {
        latestScoreSeq.current = snapshotSeq;
        scoreRef.current = mRes.data.currentScore;
        setScore(mRes.data.currentScore);
      }
      setSummaries(sRes.data || []);
      const allBalls = bRes.data?.balls || [];
      const merged = mergeBalls(ballsRef.current, allBalls);
      ballsRef.current = merged;
      setBalls(merged);
      if (snapshotSeq > 0) syncSeq(snapshotSeq);
      saveScorecardCache(id, {
        match: mRes.data,
        score: scoreRef.current,
        balls: merged,
      });
    } catch (err) {
      const cached = loadScorecardCache(id);
      if (cached?.data) {
        setMatch(cached.data.match);
        const cachedSeq = Number(cached.data.match?.lastSeq) || 0;
        if (cachedSeq >= latestScoreSeq.current) {
          latestScoreSeq.current = cachedSeq;
          scoreRef.current = cached.data.score;
          setScore(cached.data.score);
        }
        const merged = mergeBalls(ballsRef.current, cached.data.balls || []);
        ballsRef.current = merged;
        setBalls(merged);
        setStaleCache(true);
      }
      setError(extractErrorMessage(err, 'Unable to load match data'));
    }
  }, [id, syncSeq]);

  useEffect(() => {
    loadSnapshot();
  }, [loadSnapshot]);

  const latestBall = balls[0];
  const recentLabels = [...balls]
    .slice(0, 10)
    .reverse()
    .map((b) => getDeliveryBadge(b).label);

  return (
    <div className="space-y-6">
      {(error || staleCache) && (
        <div className="p-3 rounded-xl bg-amber-500/15 border border-amber-500/30 text-amber-700 dark:text-amber-300 text-sm flex items-center justify-between gap-3">
          <span>
            {staleCache ? 'Showing offline cached snapshot (may be stale). ' : ''}
            {error}
          </span>
          <button type="button" onClick={loadSnapshot} className="inline-flex items-center gap-1 font-semibold underline shrink-0">
            <RefreshCw className="w-3.5 h-3.5" /> Retry
          </button>
        </div>
      )}

      <ScoreboardHero
        match={match}
        score={score}
        recentBalls={recentLabels}
        status={status}
        lastSeq={lastSeq}
        onReconnect={reconnectNow}
      />

      <div className="grid lg:grid-cols-12 gap-6">
        <div className="lg:col-span-8 space-y-5">
          {latestBall && (
            <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 p-4 grid sm:grid-cols-3 gap-4">
              <div>
                <div className="text-[11px] uppercase font-semibold text-slate-500 dark:text-slate-400">On Strike</div>
                <div className="font-bold text-base mt-0.5">{latestBall.striker} *</div>
              </div>
              <div>
                <div className="text-[11px] uppercase font-semibold text-slate-500 dark:text-slate-400">Non-Striker</div>
                <div className="font-medium text-base mt-0.5">{latestBall.nonStriker}</div>
              </div>
              <div>
                <div className="text-[11px] uppercase font-semibold text-slate-500 dark:text-slate-400">Bowler</div>
                <div className="font-bold text-base mt-0.5">{latestBall.bowler}</div>
              </div>
            </div>
          )}

          <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 overflow-hidden">
            <div className="px-5 py-3.5 border-b border-slate-200 dark:border-slate-800 flex items-center justify-between">
              <h2 className="font-bold text-base">Ball-by-Ball Commentary</h2>
              <span className="text-xs text-slate-500 dark:text-slate-400">
                {lastUpdated ? `Updated ${lastUpdated.toLocaleTimeString()}` : `${balls.length} deliveries`}
              </span>
            </div>

            {balls.length === 0 ? (
              <div className="p-8 text-center text-sm text-slate-500">
                Waiting for the next simulated delivery...
              </div>
            ) : (
              <ul className="divide-y divide-slate-200 dark:divide-slate-800 max-h-[580px] overflow-y-auto scrollbar-thin">
                {balls.map((b) => {
                  const badge = getDeliveryBadge(b);
                  return (
                    <li key={b.seq} className="px-5 py-3.5 flex items-start gap-3.5 hover:bg-slate-50 dark:hover:bg-navy-800/40 transition-colors">
                      <div className="w-12 text-center shrink-0">
                        <div className="text-xs font-bold tabular-nums text-slate-600 dark:text-slate-300">
                          {b.overDisplay || `${b.over}.${b.ballNumber}`}
                        </div>
                        <div className="text-[10px] font-mono text-slate-400">#{b.seq}</div>
                      </div>
                      <span
                        className={`min-w-[36px] h-8 px-2 rounded-full border text-xs font-bold flex items-center justify-center shrink-0 ${badge.className}`}
                      >
                        {badge.label}
                      </span>
                      <div className="flex-1 min-w-0">
                        <div className="text-sm leading-relaxed">{b.commentary}</div>
                        <div className="mt-1 flex items-center gap-2 flex-wrap text-[11px] text-slate-500 dark:text-slate-400">
                          <span>{b.bowler} to {b.striker}</span>
                          {b.commentarySource === 'AI' ? (
                            <span className="inline-flex items-center gap-1 px-1.5 py-0.5 rounded bg-indigo-500/15 text-indigo-500 dark:text-indigo-300 font-semibold">
                              <Sparkles className="w-2.5 h-2.5" /> AI
                            </span>
                          ) : (
                            <span className="px-1.5 py-0.5 rounded bg-slate-200/70 dark:bg-navy-700 text-slate-500 dark:text-slate-400">
                              Factual
                            </span>
                          )}
                          <span>{formatTime(b.createdAt)}</span>
                        </div>
                      </div>
                    </li>
                  );
                })}
              </ul>
            )}
          </div>
        </div>

        <aside className="lg:col-span-4 space-y-5">
          <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 p-5 space-y-3">
            <h2 className="font-bold text-base">Quick Actions</h2>
            <div className="grid grid-cols-2 gap-2.5">
              <Link to={`/match/${id}/predictions`} className="flex items-center gap-2 p-3 rounded-xl bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 font-semibold text-sm hover:bg-emerald-500/20">
                <Target className="w-4 h-4" /> Predict Over
              </Link>
              <Link to={`/match/${id}/chat`} className="flex items-center gap-2 p-3 rounded-xl bg-blue-500/10 text-blue-700 dark:text-blue-400 font-semibold text-sm hover:bg-blue-500/20">
                <MessageSquare className="w-4 h-4" /> Fan Chat
              </Link>
              <Link to={`/match/${id}/scorecard`} className="flex items-center gap-2 p-3 rounded-xl bg-slate-100 dark:bg-navy-800 font-semibold text-sm hover:bg-slate-200 dark:hover:bg-navy-700">
                <ClipboardList className="w-4 h-4" /> Scorecard
              </Link>
              <Link to={`/match/${id}/ask`} className="flex items-center gap-2 p-3 rounded-xl bg-indigo-500/10 text-indigo-700 dark:text-indigo-300 font-semibold text-sm hover:bg-indigo-500/20">
                <Sparkles className="w-4 h-4" /> Ask Match AI
              </Link>
            </div>
          </div>

          {summaries.length > 0 && (
            <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 p-5 space-y-3">
              <h2 className="font-bold text-base">Latest Innings Summary</h2>
              <p className="text-sm text-slate-600 dark:text-slate-300 leading-relaxed">{summaries[0].summary}</p>
              <ul className="space-y-1.5 text-xs text-slate-600 dark:text-slate-400 list-disc pl-4">
                {(summaries[0].highlights || []).map((h, i) => (
                  <li key={i}>{h}</li>
                ))}
              </ul>
            </div>
          )}
        </aside>
      </div>
    </div>
  );
}
