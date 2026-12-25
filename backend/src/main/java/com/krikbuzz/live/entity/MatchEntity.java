package com.krikbuzz.live.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "matches")
public class MatchEntity {
    @Id @Column(length = 64) private String id;
    @Column(nullable = false, length = 160) private String title;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "team_a_id", nullable = false) private Team teamA;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "team_b_id", nullable = false) private Team teamB;
    @Column(nullable = false, length = 32) private String status = "LIVE";
    @Column(name = "current_innings_id") private Long currentInningsId;
    @Column(name = "current_innings_number", nullable = false) private int currentInningsNumber = 1;
    @Column(name = "current_cycle", nullable = false) private int currentCycle = 1;
    @Column(name = "last_seq", nullable = false) private long lastSeq = 0L;
    @Column(name = "overs_per_innings", nullable = false) private int oversPerInnings = 20;
    @Column(nullable = false) private boolean simulated = true;
    @Column(name = "result_summary") private String resultSummary;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();
    @Column(name = "updated_at", nullable = false) private Instant updatedAt = Instant.now();

    public MatchEntity() {}
    public String getId() { return id; } public void setId(String id) { this.id = id; }
    public String getTitle() { return title; } public void setTitle(String title) { this.title = title; }
    public Team getTeamA() { return teamA; } public void setTeamA(Team teamA) { this.teamA = teamA; }
    public Team getTeamB() { return teamB; } public void setTeamB(Team teamB) { this.teamB = teamB; }
    public String getStatus() { return status; } public void setStatus(String status) { this.status = status; }
    public Long getCurrentInningsId() { return currentInningsId; } public void setCurrentInningsId(Long currentInningsId) { this.currentInningsId = currentInningsId; }
    public int getCurrentInningsNumber() { return currentInningsNumber; } public void setCurrentInningsNumber(int currentInningsNumber) { this.currentInningsNumber = currentInningsNumber; }
    public int getCurrentCycle() { return currentCycle; } public void setCurrentCycle(int currentCycle) { this.currentCycle = currentCycle; }
    public long getLastSeq() { return lastSeq; } public void setLastSeq(long lastSeq) { this.lastSeq = lastSeq; }
    public int getOversPerInnings() { return oversPerInnings; } public void setOversPerInnings(int oversPerInnings) { this.oversPerInnings = oversPerInnings; }
    public boolean isSimulated() { return simulated; } public void setSimulated(boolean simulated) { this.simulated = simulated; }
    public String getResultSummary() { return resultSummary; } public void setResultSummary(String resultSummary) { this.resultSummary = resultSummary; }
    public Instant getCreatedAt() { return createdAt; } public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; } public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
