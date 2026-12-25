package com.krikbuzz.live.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "balls", uniqueConstraints = {@UniqueConstraint(name = "uk_balls_match_seq", columnNames = {"match_id", "seq"})})
public class Ball {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "match_id", nullable = false, length = 64) private String matchId;
    @Column(nullable = false) private long seq;
    @Column(nullable = false) private long innings;
    @Column(name = "innings_number", nullable = false) private int inningsNumber;
    @Column(name = "match_cycle", nullable = false) private int matchCycle;
    @Column(name = "over_number", nullable = false) private int overNumber;
    @Column(name = "ball_number", nullable = false) private int ballNumber;
    @Column(nullable = false, length = 100) private String striker;
    @Column(name = "non_striker", nullable = false, length = 100) private String nonStriker;
    @Column(nullable = false, length = 100) private String bowler;
    @Column(name = "batter_runs", nullable = false) private int batterRuns;
    @Column(name = "extra_runs", nullable = false) private int extraRuns;
    @Column(name = "extra_type", length = 20) private String extraType;
    @Column(name = "total_runs", nullable = false) private int totalRuns;
    @Column(name = "is_wicket", nullable = false) private boolean wicket;
    @Column(name = "wicket_type", length = 40) private String wicketType;
    @Column(name = "dismissed_player", length = 100) private String dismissedPlayer;
    @Column(name = "is_legal", nullable = false) private boolean legal = true;
    @Column(nullable = false, length = 500) private String commentary;
    @Column(name = "commentary_source", nullable = false, length = 20) private String commentarySource = "FALLBACK";
    @Column(name = "commentary_status", nullable = false, length = 20) private String commentaryStatus = "PENDING";
    @Column(name = "commentary_attempts", nullable = false) private int commentaryAttempts = 0;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();

    public Ball() {}
    public Long getId() { return id; } public void setId(Long id) { this.id = id; }
    public String getMatchId() { return matchId; } public void setMatchId(String matchId) { this.matchId = matchId; }
    public long getSeq() { return seq; } public void setSeq(long seq) { this.seq = seq; }
    public long getInnings() { return innings; } public void setInnings(long innings) { this.innings = innings; }
    public int getInningsNumber() { return inningsNumber; } public void setInningsNumber(int inningsNumber) { this.inningsNumber = inningsNumber; }
    public int getMatchCycle() { return matchCycle; } public void setMatchCycle(int matchCycle) { this.matchCycle = matchCycle; }
    public int getOverNumber() { return overNumber; } public void setOverNumber(int overNumber) { this.overNumber = overNumber; }
    public int getBallNumber() { return ballNumber; } public void setBallNumber(int ballNumber) { this.ballNumber = ballNumber; }
    public String getStriker() { return striker; } public void setStriker(String striker) { this.striker = striker; }
    public String getNonStriker() { return nonStriker; } public void setNonStriker(String nonStriker) { this.nonStriker = nonStriker; }
    public String getBowler() { return bowler; } public void setBowler(String bowler) { this.bowler = bowler; }
    public int getBatterRuns() { return batterRuns; } public void setBatterRuns(int batterRuns) { this.batterRuns = batterRuns; }
    public int getExtraRuns() { return extraRuns; } public void setExtraRuns(int extraRuns) { this.extraRuns = extraRuns; }
    public String getExtraType() { return extraType; } public void setExtraType(String extraType) { this.extraType = extraType; }
    public int getTotalRuns() { return totalRuns; } public void setTotalRuns(int totalRuns) { this.totalRuns = totalRuns; }
    public boolean isWicket() { return wicket; } public void setWicket(boolean wicket) { this.wicket = wicket; }
    public String getWicketType() { return wicketType; } public void setWicketType(String wicketType) { this.wicketType = wicketType; }
    public String getDismissedPlayer() { return dismissedPlayer; } public void setDismissedPlayer(String dismissedPlayer) { this.dismissedPlayer = dismissedPlayer; }
    public boolean isLegal() { return legal; } public void setLegal(boolean legal) { this.legal = legal; }
    public String getCommentary() { return commentary; } public void setCommentary(String commentary) { this.commentary = commentary; }
    public String getCommentarySource() { return commentarySource; } public void setCommentarySource(String commentarySource) { this.commentarySource = commentarySource; }
    public String getCommentaryStatus() { return commentaryStatus; } public void setCommentaryStatus(String commentaryStatus) { this.commentaryStatus = commentaryStatus; }
    public int getCommentaryAttempts() { return commentaryAttempts; } public void setCommentaryAttempts(int commentaryAttempts) { this.commentaryAttempts = commentaryAttempts; }
    public Instant getCreatedAt() { return createdAt; } public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
