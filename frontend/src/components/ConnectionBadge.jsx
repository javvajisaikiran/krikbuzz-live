import { Wifi, WifiOff, RefreshCw } from 'lucide-react';

export default function ConnectionBadge({ status, lastSeq, onReconnect }) {
  const styles = {
    live: 'bg-emerald-500/15 text-emerald-600 dark:text-emerald-400 border-emerald-500/30',
    connecting: 'bg-amber-500/15 text-amber-600 dark:text-amber-400 border-amber-500/30',
    reconnecting: 'bg-amber-500/15 text-amber-600 dark:text-amber-400 border-amber-500/30',
    offline: 'bg-rose-500/15 text-rose-600 dark:text-rose-400 border-rose-500/30',
  };

  const label = {
    live: 'Live',
    connecting: 'Connecting...',
    reconnecting: 'Reconnecting...',
    offline: 'Offline',
  }[status] || 'Connecting...';

  return (
    <div className={`inline-flex items-center gap-2 px-3 py-1 rounded-full border text-xs font-semibold ${styles[status] || styles.connecting}`}>
      {status === 'live' ? (
        <span className="relative flex h-2 w-2">
          <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-emerald-400 opacity-75" />
          <span className="relative inline-flex rounded-full h-2 w-2 bg-emerald-500" />
        </span>
      ) : status === 'offline' ? (
        <WifiOff className="w-3.5 h-3.5" />
      ) : (
        <Wifi className="w-3.5 h-3.5 animate-pulse" />
      )}
      <span>{label}</span>
      {lastSeq > 0 && <span className="opacity-70 font-mono">#{lastSeq}</span>}
      {status !== 'live' && onReconnect && (
        <button
          type="button"
          onClick={onReconnect}
          aria-label="Reconnect live feed"
          className="ml-1 hover:opacity-80"
        >
          <RefreshCw className="w-3 h-3" />
        </button>
      )}
    </div>
  );
}
