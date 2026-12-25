package com.krikbuzz.live.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "predictions", uniqueConstraints = {@UniqueConstraint(name = "uk_predictions_unique", columnNames = {"user_id", "match_id", "innings", "over_number"})})
public class Prediction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "user_id", nullable = false) private User user;
    @Column(name = "match_id", nullable = false, length = 64) private String matchId;
    @Column(nullable = false) private long innings;
    @Column(name = "over_number", nullable = false) private int overNumber;
    @Column(nullable = false, length = 16) private String bucket;
    @Column private Integer points;
    @Column(name = "actual_runs") private Integer actualRuns;
    @Column(nullable = false, length = 20) private String status = "PENDING";
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();
    @Column(name = "scored_at") private Instant scoredAt;

    public Prediction() {}
    public Long getId() { return id; } public void setId(Long id) { this.id = id; }
    public User getUser() { return user; } public void setUser(User user) { this.user = user; }
    public String getMatchId() { return matchId; } public void setMatchId(String matchId) { this.matchId = matchId; }
    public long getInnings() { return innings; } public void setInnings(long innings) { this.innings = innings; }
    public int getOverNumber() { return overNumber; } public void setOverNumber(int overNumber) { this.overNumber = overNumber; }
    public String getBucket() { return bucket; } public void setBucket(String bucket) { this.bucket = bucket; }
    public Integer getPoints() { return points; } public void setPoints(Integer points) { this.points = points; }
    public Integer getActualRuns() { return actualRuns; } public void setActualRuns(Integer actualRuns) { this.actualRuns = actualRuns; }
    public String getStatus() { return status; } public void setStatus(String status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; } public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getScoredAt() { return scoredAt; } public void setScoredAt(Instant scoredAt) { this.scoredAt = scoredAt; }
}
