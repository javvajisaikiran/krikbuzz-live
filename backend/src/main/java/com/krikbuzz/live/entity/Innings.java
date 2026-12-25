package com.krikbuzz.live.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "innings")
public class Innings {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "match_id", nullable = false, length = 64) private String matchId;
    @Column(name = "innings_number", nullable = false) private int inningsNumber;
    @Column(name = "match_cycle", nullable = false) private int matchCycle;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "batting_team_id", nullable = false) private Team battingTeam;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "bowling_team_id", nullable = false) private Team bowlingTeam;
    @Column(name = "total_runs", nullable = false) private int totalRuns;
    @Column(nullable = false) private int wickets;
    @Column(name = "legal_balls", nullable = false) private int legalBalls;
    @Column(name = "extras_total", nullable = false) private int extrasTotal;
    @Column(nullable = false) private int wides;
    @Column(name = "no_balls", nullable = false) private int noBalls;
    @Column(nullable = false) private int byes;
    @Column(name = "leg_byes", nullable = false) private int legByes;
    @Column private Integer target;
    @Column(nullable = false, length = 32) private String status = "IN_PROGRESS";
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();
    @Column(name = "completed_at") private Instant completedAt;

    public Innings() {}
    public Long getId() { return id; } public void setId(Long id) { this.id = id; }
    public String getMatchId() { return matchId; } public void setMatchId(String matchId) { this.matchId = matchId; }
    public int getInningsNumber() { return inningsNumber; } public void setInningsNumber(int inningsNumber) { this.inningsNumber = inningsNumber; }
    public int getMatchCycle() { return matchCycle; } public void setMatchCycle(int matchCycle) { this.matchCycle = matchCycle; }
    public Team getBattingTeam() { return battingTeam; } public void setBattingTeam(Team battingTeam) { this.battingTeam = battingTeam; }
    public Team getBowlingTeam() { return bowlingTeam; } public void setBowlingTeam(Team bowlingTeam) { this.bowlingTeam = bowlingTeam; }
    public int getTotalRuns() { return totalRuns; } public void setTotalRuns(int totalRuns) { this.totalRuns = totalRuns; }
    public int getWickets() { return wickets; } public void setWickets(int wickets) { this.wickets = wickets; }
    public int getLegalBalls() { return legalBalls; } public void setLegalBalls(int legalBalls) { this.legalBalls = legalBalls; }
    public int getExtrasTotal() { return extrasTotal; } public void setExtrasTotal(int extrasTotal) { this.extrasTotal = extrasTotal; }
    public int getWides() { return wides; } public void setWides(int wides) { this.wides = wides; }
    public int getNoBalls() { return noBalls; } public void setNoBalls(int noBalls) { this.noBalls = noBalls; }
    public int getByes() { return byes; } public void setByes(int byes) { this.byes = byes; }
    public int getLegByes() { return legByes; } public void setLegByes(int legByes) { this.legByes = legByes; }
    public Integer getTarget() { return target; } public void setTarget(Integer target) { this.target = target; }
    public String getStatus() { return status; } public void setStatus(String status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; } public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getCompletedAt() { return completedAt; } public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
}
