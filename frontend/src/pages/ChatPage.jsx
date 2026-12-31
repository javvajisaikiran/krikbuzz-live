import { useEffect, useState, useRef, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import { Send, Loader2, ShieldAlert } from 'lucide-react';
import toast from 'react-hot-toast';
import api, { extractErrorMessage } from '../services/api';
import { useAuth } from '../context/AuthContext';
import { useMatchSocket } from '../hooks/useMatchSocket';
import { formatTime, initials } from '../utils/formatters';

export default function ChatPage() {
  const { id = 'demo' } = useParams();
  const { isAuthenticated, user } = useAuth();
  const [messages, setMessages] = useState([]);
  const [text, setText] = useState('');
  const [sending, setSending] = useState(false);
  const [feedback, setFeedback] = useState('');
  const [historyLoading, setHistoryLoading] = useState(true);
  const [historyError, setHistoryError] = useState('');
  const bottomRef = useRef(null);
  const seenIds = useRef(new Set());

  useMatchSocket(id, {
    onChat: (msg) => {
      if (!msg || seenIds.current.has(msg.id)) return;
      seenIds.current.add(msg.id);
      setMessages((prev) => [...prev, msg]);
    },
  });

  const loadHistory = useCallback(async () => {
    setHistoryLoading(true);
    setHistoryError('');
    try {
      const res = await api.get(`/api/matches/${id}/chat`);
      const list = res.data?.messages || [];
      setMessages((current) => {
        const byId = new Map(current.map((message) => [message.id, message]));
        for (const message of list) {
          if (!byId.has(message.id)) byId.set(message.id, message);
        }
        const merged = [...byId.values()].sort(
          (a, b) => new Date(a.createdAt).getTime() - new Date(b.createdAt).getTime()
        );
        seenIds.current = new Set(merged.map((message) => message.id));
        return merged;
      });
    } catch (err) {
      setHistoryError(extractErrorMessage(err, 'Unable to load chat history'));
    } finally {
      setHistoryLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadHistory();
  }, [loadHistory]);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages.length]);

  const handleSend = async (e) => {
    e.preventDefault();
    const trimmed = text.trim();
    if (!trimmed) return;
    setFeedback('');
    setSending(true);
    try {
      const res = await api.post(`/api/matches/${id}/chat`, { text: trimmed });
      setText('');
      if (res.data && !seenIds.current.has(res.data.id)) {
        seenIds.current.add(res.data.id);
        setMessages((prev) => [...prev, res.data]);
      }
    } catch (err) {
      const status = err?.response?.status;
      const msg = extractErrorMessage(err, 'Failed to send message');
      if (status === 422) {
        setFeedback(`Blocked by moderation: ${msg}`);
        toast.error('Message blocked by community moderation');
      } else if (status === 429) {
        setFeedback('Slow down! Rate limit is 5 messages per 10 seconds.');
        toast.error('Rate limit exceeded (max 5 msgs / 10s)');
      } else {
        setFeedback(msg);
      }
    } finally {
      setSending(false);
    }
  };

  return (
    <div className="max-w-3xl mx-auto space-y-4">
      <div>
        <h1 className="text-2xl font-extrabold">Live Fan Chat</h1>
        <p className="text-sm text-slate-500 dark:text-slate-400">
          AI-moderated real-time chat • Max 5 messages per 10 seconds
        </p>
      </div>

      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 overflow-hidden flex flex-col h-[540px]">
        <div className="flex-1 overflow-y-auto p-4 space-y-3 scrollbar-thin">
          {historyError && (
            <div role="alert" className="flex items-center justify-between gap-3 rounded-lg bg-rose-500/10 p-3 text-sm text-rose-600 dark:text-rose-400">
              <span>{historyError}</span>
              <button type="button" onClick={loadHistory} className="font-semibold underline">
                Retry
              </button>
            </div>
          )}
          {historyLoading && messages.length === 0 ? (
            <div className="h-full flex items-center justify-center text-sm text-slate-500">
              Loading chat history...
            </div>
          ) : messages.length === 0 ? (
            <div className="h-full flex items-center justify-center text-sm text-slate-500">
              No messages yet. Say hello to fellow cricket fans!
            </div>
          ) : (
            messages.map((m) => {
              const mine = user && m.userId === user.id;
              return (
                <div key={m.id} className={`flex items-start gap-2.5 ${mine ? 'flex-row-reverse' : ''}`}>
                  <div className="w-8 h-8 rounded-full bg-emerald-500/20 text-emerald-700 dark:text-emerald-300 text-xs font-bold flex items-center justify-center shrink-0">
                    {initials(m.userName)}
                  </div>
                  <div className={`max-w-[78%] rounded-2xl px-3.5 py-2 text-sm ${
                    mine
                      ? 'bg-emerald-500 text-navy-950 font-medium'
                      : 'bg-slate-100 dark:bg-navy-800'
                  }`}>
                    <div className={`text-[11px] font-semibold mb-0.5 flex items-center gap-2 ${mine ? 'text-navy-950/70' : 'text-slate-500 dark:text-slate-400'}`}>
                      <span>{m.userName}</span>
                      <span>{formatTime(m.createdAt)}</span>
                    </div>
                    <p className="break-words whitespace-pre-wrap">{m.text}</p>
                  </div>
                </div>
              );
            })
          )}
          <div ref={bottomRef} />
        </div>

        <div className="border-t border-slate-200 dark:border-slate-800 p-3 space-y-2 bg-slate-50 dark:bg-navy-800/50">
          {feedback && (
            <div role="alert" className="flex items-center gap-2 text-xs text-rose-600 dark:text-rose-400 px-2">
              <ShieldAlert className="w-4 h-4 shrink-0" />
              <span>{feedback}</span>
            </div>
          )}

          {isAuthenticated ? (
            <form onSubmit={handleSend} className="flex items-center gap-2">
              <div className="relative flex-1">
                <input
                  type="text"
                  aria-label="Chat message"
                  maxLength={300}
                  value={text}
                  onChange={(e) => setText(e.target.value)}
                  placeholder="Share your reaction..."
                  className="w-full px-3.5 py-2.5 pr-14 rounded-xl border border-slate-300 dark:border-slate-700 bg-white dark:bg-navy-900 text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500"
                />
                <span className="absolute right-3 top-1/2 -translate-y-1/2 text-[10px] text-slate-400 font-mono">
                  {text.length}/300
                </span>
              </div>
              <button
                type="submit"
                disabled={sending || !text.trim()}
                className="px-4 py-2.5 rounded-xl bg-emerald-500 hover:bg-emerald-600 disabled:opacity-50 text-navy-950 font-bold inline-flex items-center gap-1.5"
              >
                {sending ? <Loader2 className="w-4 h-4 animate-spin" /> : <Send className="w-4 h-4" />}
                <span className="hidden sm:inline">Send</span>
              </button>
            </form>
          ) : (
            <div className="text-center text-sm py-1">
              <Link to="/login" className="text-emerald-600 dark:text-emerald-400 font-semibold hover:underline">
                Log in
              </Link>{' '}
              to join the live fan chat.
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
