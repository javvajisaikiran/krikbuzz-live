import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { Sparkles, Send, Mic, MicOff, Volume2, Loader2 } from 'lucide-react';
import toast from 'react-hot-toast';
import api, { extractErrorMessage } from '../services/api';

const SUGGESTIONS = [
  'Who is the top scorer?',
  'Who has taken the most wickets?',
  'What is the current score?',
  'What happened in the last over?',
  'How many sixes have been hit?',
  'What is the required run rate?',
];

export default function AskMatchPage() {
  const { id = 'demo' } = useParams();
  const [question, setQuestion] = useState('');
  const [loading, setLoading] = useState(false);
  const [listening, setListening] = useState(false);
  const [items, setItems] = useState([]);

  const ask = async (q) => {
    const trimmed = q.trim();
    if (!trimmed) return;
    setLoading(true);
    setQuestion('');
    setItems((prev) => [...prev, { role: 'user', text: trimmed }]);
    try {
      const res = await api.post(`/api/matches/${id}/ask`, { question: trimmed });
      setItems((prev) => [
        ...prev,
        {
          role: 'assistant',
          text: res.data.answer,
          source: res.data.source,
          seq: res.data.matchSeq,
          innings: res.data.innings,
        },
      ]);
    } catch (err) {
      setItems((prev) => [
        ...prev,
        { role: 'assistant', text: extractErrorMessage(err, 'Unable to answer right now.'), error: true },
      ]);
    } finally {
      setLoading(false);
    }
  };

  // Bonus 3: Voice Ask the Match using Web Speech API
  const toggleVoice = () => {
    const SR = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SR) {
      toast.error('Voice recognition is not supported in this browser.');
      return;
    }
    const recognition = new SR();
    recognition.lang = 'en-US';
    recognition.interimResults = false;
    setListening(true);
    recognition.onresult = (e) => {
      const spoken = e.results?.[0]?.[0]?.transcript || '';
      if (spoken) {
        setQuestion(spoken);
        ask(spoken);
      }
    };
    recognition.onerror = () => toast.error('Could not capture voice input');
    recognition.onend = () => setListening(false);
    recognition.start();
  };

  const speak = (text) => {
    if ('speechSynthesis' in window) {
      window.speechSynthesis.cancel();
      window.speechSynthesis.speak(new SpeechSynthesisUtterance(text));
    }
  };

  return (
    <div className="max-w-3xl mx-auto space-y-5">
      <div>
        <h1 className="text-2xl font-extrabold flex items-center gap-2">
          <Sparkles className="w-6 h-6 text-indigo-400" /> Ask the Match
        </h1>
        <p className="text-sm text-slate-500 dark:text-slate-400">
          Grounded cricket assistant backed by verified live match statistics. Unsupported questions are refused.
        </p>
      </div>

      <div className="flex flex-wrap gap-2">
        {SUGGESTIONS.map((s) => (
          <button
            key={s}
            type="button"
            disabled={loading}
            onClick={() => ask(s)}
            className="text-xs px-3 py-1.5 rounded-full border border-slate-300 dark:border-slate-700 bg-white dark:bg-navy-900 hover:border-emerald-500 hover:text-emerald-600 dark:hover:text-emerald-400 transition-colors"
          >
            {s}
          </button>
        ))}
      </div>

      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-navy-900 p-5 min-h-[360px] flex flex-col justify-between gap-4">
        <div className="space-y-4 overflow-y-auto max-h-[420px] scrollbar-thin">
          {items.length === 0 ? (
            <div className="py-16 text-center text-sm text-slate-500">
              Ask a question about the current score, top scorer, wickets, strike rate, or last over.
            </div>
          ) : (
            items.map((it, idx) => (
              <div key={idx} className={`flex ${it.role === 'user' ? 'justify-end' : 'justify-start'}`}>
                <div
                  className={`max-w-[85%] rounded-2xl px-4 py-2.5 text-sm leading-relaxed ${
                    it.role === 'user'
                      ? 'bg-emerald-500 text-navy-950 font-semibold'
                      : it.error
                      ? 'bg-rose-500/15 text-rose-500'
                      : 'bg-slate-100 dark:bg-navy-800'
                  }`}
                >
                  <p>{it.text}</p>
                  {it.role === 'assistant' && !it.error && (
                    <div className="mt-1.5 flex items-center justify-between gap-3 text-[10px] text-slate-500 dark:text-slate-400">
                      <span>
                        Grounded ({it.source || 'deterministic'}) • Inn {it.innings} • seq #{it.seq}
                      </span>
                      <button type="button" onClick={() => speak(it.text)} aria-label="Read answer aloud" className="hover:text-emerald-500">
                        <Volume2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  )}
                </div>
              </div>
            ))
          )}
          {loading && (
            <div className="flex items-center gap-2 text-xs text-slate-500">
              <Loader2 className="w-3.5 h-3.5 animate-spin" /> Checking verified match statistics...
            </div>
          )}
        </div>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            ask(question);
          }}
          className="flex items-center gap-2"
        >
          <input
            type="text"
            value={question}
            onChange={(e) => setQuestion(e.target.value)}
            placeholder="Ask about the match..."
            className="flex-1 px-4 py-2.5 rounded-xl border border-slate-300 dark:border-slate-700 bg-white dark:bg-navy-800 text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500"
          />
          <button
            type="button"
            onClick={toggleVoice}
            aria-label="Ask using voice"
            className={`p-2.5 rounded-xl border transition-colors ${
              listening
                ? 'border-rose-500 bg-rose-500/20 text-rose-500 animate-pulse'
                : 'border-slate-300 dark:border-slate-700 hover:bg-slate-100 dark:hover:bg-navy-800'
            }`}
          >
            {listening ? <MicOff className="w-4 h-4" /> : <Mic className="w-4 h-4" />}
          </button>
          <button
            type="submit"
            disabled={loading || !question.trim()}
            className="px-4 py-2.5 rounded-xl bg-emerald-500 hover:bg-emerald-600 disabled:opacity-50 text-navy-950 font-bold inline-flex items-center gap-1.5"
          >
            <Send className="w-4 h-4" />
          </button>
        </form>
      </div>
    </div>
  );
}
