package com.krikbuzz.live.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public class ClientSession {
    private static final Logger log = LoggerFactory.getLogger(ClientSession.class);
    public record QueuedEvent(long seq, String type, String payload) {}

    private final WebSocketSession session;
    private final String matchId;
    private final BlockingQueue<String> outboundQueue;
    private final Object replayLock = new Object();
    private final List<QueuedEvent> replayBuffer = new ArrayList<>();
    private final AtomicBoolean replaying = new AtomicBoolean(true);
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final AtomicLong lastBallSeq = new AtomicLong(0);
    private final AtomicLong lastActivityMs = new AtomicLong(System.currentTimeMillis());
    private volatile long replayHighWaterMark = 0L;

    public ClientSession(WebSocketSession session, String matchId, long sinceSeq, int maxQueueSize) {
        this.session = session;
        this.matchId = matchId;
        this.outboundQueue = new ArrayBlockingQueue<>(Math.max(32, maxQueueSize));
        this.lastBallSeq.set(Math.max(0L, sinceSeq));
    }

    public String getId() { return session.getId(); }
    public String getMatchId() { return matchId; }
    public boolean isClosed() { return closed.get() || !session.isOpen(); }
    public long getLastActivityMs() { return lastActivityMs.get(); }
    public void touch() { lastActivityMs.set(System.currentTimeMillis()); }
    public void setReplayHighWaterMark(long hwm) { this.replayHighWaterMark = hwm; }

    public void sendReplayBall(long seq, String payload) {
        if (isClosed()) return;
        synchronized (replayLock) {
            if (seq <= lastBallSeq.get()) return;
            enqueueRaw(payload);
            lastBallSeq.set(seq);
        }
    }

    public void completeReplayAndDrainBuffer() {
        synchronized (replayLock) {
            List<QueuedEvent> balls = new ArrayList<>();
            List<QueuedEvent> others = new ArrayList<>();
            for (QueuedEvent e : replayBuffer) {
                if ("ball".equals(e.type())) balls.add(e); else others.add(e);
            }
            balls.sort(Comparator.comparingLong(QueuedEvent::seq));
            for (QueuedEvent e : balls) {
                if (e.seq() > lastBallSeq.get()) { enqueueRaw(e.payload()); lastBallSeq.set(e.seq()); }
            }
            for (QueuedEvent e : others) enqueueRaw(e.payload());
            replayBuffer.clear();
            replaying.set(false);
        }
    }

    public void deliverLiveEvent(String type, long seq, String payload) {
        if (isClosed()) return;
        synchronized (replayLock) {
            if (replaying.get()) {
                if ("ball".equals(type) && seq <= replayHighWaterMark) return;
                if (replayBuffer.size() < 512) replayBuffer.add(new QueuedEvent(seq, type, payload));
                return;
            }
            if ("ball".equals(type)) {
                if (seq <= lastBallSeq.get()) return;
                lastBallSeq.set(seq);
            }
            enqueueRaw(payload);
        }
    }

    public void enqueueRaw(String payload) {
        if (isClosed()) return;
        if (!outboundQueue.offer(payload)) {
            log.warn("Closing slow WebSocket client {} on match {} (queue full)", getId(), matchId);
            close();
        }
    }

    public void drainOutbound() {
        if (isClosed()) return;
        String msg;
        while ((msg = outboundQueue.poll()) != null) {
            if (!session.isOpen()) { closed.set(true); return; }
            try {
                synchronized (session) { session.sendMessage(new TextMessage(msg)); }
            } catch (IOException | IllegalStateException ex) { close(); return; }
        }
    }

    public void close() {
        if (closed.compareAndSet(false, true)) {
            outboundQueue.clear();
            try { if (session.isOpen()) session.close(); } catch (IOException ignored) {}
        }
    }
}
