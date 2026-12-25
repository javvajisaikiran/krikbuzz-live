import { useEffect, useRef, useState, useCallback } from 'react';
import { getWsBaseUrl } from '../services/api';

export function useMatchSocket(matchId, handlers = {}) {
  const [status, setStatus] = useState('connecting'); // connecting | live | reconnecting | offline
  const [lastSeq, setLastSeq] = useState(() => {
    const saved = Number(localStorage.getItem(`kb_seq_${matchId}`));
    return Number.isFinite(saved) && saved > 0 ? saved : 0;
  });
  const [lastUpdated, setLastUpdated] = useState(null);

  const wsRef = useRef(null);
  const seqRef = useRef(lastSeq);
  const retryRef = useRef(0);
  const timerRef = useRef(null);
  const pingRef = useRef(null);
  const handlersRef = useRef(handlers);
  const activeRef = useRef(true);

  handlersRef.current = handlers;

  const updateSeq = useCallback(
    (seq) => {
      if (seq > seqRef.current) {
        seqRef.current = seq;
        setLastSeq(seq);
        localStorage.setItem(`kb_seq_${matchId}`, String(seq));
      }
    },
    [matchId]
  );

  const connect = useCallback(() => {
    if (!activeRef.current || !matchId) return;
    if (wsRef.current && (wsRef.current.readyState === WebSocket.OPEN || wsRef.current.readyState === WebSocket.CONNECTING)) {
      return;
    }

    const since = seqRef.current;
    const url = `${getWsBaseUrl()}/ws?matchId=${encodeURIComponent(matchId)}&since=${since}`;
    setStatus(retryRef.current > 0 ? 'reconnecting' : 'connecting');

    const ws = new WebSocket(url);
    wsRef.current = ws;

    ws.onopen = () => {
      if (!activeRef.current) {
        ws.close();
        return;
      }
      retryRef.current = 0;
      setStatus('live');
      clearInterval(pingRef.current);
      pingRef.current = setInterval(() => {
        if (ws.readyState === WebSocket.OPEN) {
          ws.send(JSON.stringify({ type: 'ping' }));
        }
      }, 25000);
    };

    ws.onmessage = (event) => {
      let msg;
      try {
        msg = JSON.parse(event.data);
      } catch {
        return;
      }
      setLastUpdated(new Date());

      switch (msg.type) {
        case 'ball':
          if (typeof msg.seq === 'number') {
            handlersRef.current.onBall?.(msg);
            updateSeq(msg.seq);
            // Bonus: Wicket browser notification if user opted in
            if (msg.wicket && localStorage.getItem('kb_wicket_notify') === 'true' && 'Notification' in window && Notification.permission === 'granted') {
              try {
                new Notification('WICKET! — Krikbuzz Live', {
                  body: `${msg.dismissedPlayer || msg.striker} is OUT (${msg.wicketType || 'wicket'}) off ${msg.bowler}!`,
                });
              } catch {
                // Ignore notification errors
              }
            }
          }
          break;
        case 'commentary_update':
          handlersRef.current.onCommentaryUpdate?.(msg);
          break;
        case 'chat':
          handlersRef.current.onChat?.(msg.message);
          break;
        case 'leaderboard':
          handlersRef.current.onLeaderboard?.(msg);
          break;
        case 'prediction_update':
          handlersRef.current.onPredictionUpdate?.(msg);
          break;
        case 'innings_summary':
          handlersRef.current.onInningsSummary?.(msg.summary);
          break;
        default:
          break;
      }
    };

    ws.onclose = () => {
      clearInterval(pingRef.current);
      wsRef.current = null;
      if (!activeRef.current) return;
      const attempt = Math.min(retryRef.current++, 6);
      const baseDelay = Math.min(1000 * Math.pow(2, attempt), 15000);
      const jitter = Math.floor(Math.random() * 400);
      setStatus(navigator.onLine ? 'reconnecting' : 'offline');
      timerRef.current = setTimeout(connect, baseDelay + jitter);
    };

    ws.onerror = () => {
      // onclose handles reconnect
    };
  }, [matchId, updateSeq]);

  useEffect(() => {
    activeRef.current = true;
    const saved = Number(localStorage.getItem(`kb_seq_${matchId}`));
    seqRef.current = Number.isFinite(saved) && saved > 0 ? saved : 0;
    setLastSeq(seqRef.current);
    connect();

    const onOnline = () => {
      retryRef.current = 0;
      connect();
    };
    const onOffline = () => setStatus('offline');
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);

    return () => {
      activeRef.current = false;
      clearTimeout(timerRef.current);
      clearInterval(pingRef.current);
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
      if (wsRef.current) {
        wsRef.current.close();
        wsRef.current = null;
      }
    };
  }, [matchId, connect]);

  const reconnectNow = useCallback(() => {
    retryRef.current = 0;
    if (wsRef.current) {
      wsRef.current.close();
    } else {
      connect();
    }
  }, [connect]);

  return { status, lastSeq, lastUpdated, syncSeq: updateSeq, reconnectNow };
}
