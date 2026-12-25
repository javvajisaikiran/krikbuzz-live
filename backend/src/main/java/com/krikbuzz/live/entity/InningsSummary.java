package com.krikbuzz.live.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "innings_summaries", uniqueConstraints = {@UniqueConstraint(name = "uk_summaries_match_innings", columnNames = {"match_id", "innings"})})
public class InningsSummary {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "match_id", nullable = false, length = 64) private String matchId;
    @Column(nullable = false) private long innings;
    @Column(name = "innings_number", nullable = false) private int inningsNumber;
    @Column(name = "summary_text", nullable = false, columnDefinition = "TEXT") private String summaryText;
    @Column(name = "highlights_json", nullable = false, columnDefinition = "TEXT") private String highlightsJson;
    @Column(name = "top_batter", length = 160) private String topBatter;
    @Column(name = "top_bowler", length = 160) private String topBowler;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();

    public InningsSummary() {}
    public Long getId() { return id; } public void setId(Long id) { this.id = id; }
    public String getMatchId() { return matchId; } public void setMatchId(String matchId) { this.matchId = matchId; }
    public long getInnings() { return innings; } public void setInnings(long innings) { this.innings = innings; }
    public int getInningsNumber() { return inningsNumber; } public void setInningsNumber(int inningsNumber) { this.inningsNumber = inningsNumber; }
    public String getSummaryText() { return summaryText; } public void setSummaryText(String summaryText) { this.summaryText = summaryText; }
    public String getHighlightsJson() { return highlightsJson; } public void setHighlightsJson(String highlightsJson) { this.highlightsJson = highlightsJson; }
    public String getTopBatter() { return topBatter; } public void setTopBatter(String topBatter) { this.topBatter = topBatter; }
    public String getTopBowler() { return topBowler; } public void setTopBowler(String topBowler) { this.topBowler = topBowler; }
    public Instant getCreatedAt() { return createdAt; } public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
