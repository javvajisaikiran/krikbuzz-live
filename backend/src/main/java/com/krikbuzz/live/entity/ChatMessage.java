package com.krikbuzz.live.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "chat_messages")
public class ChatMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "user_id", nullable = false) private Long userId;
    @Column(name = "match_id", nullable = false, length = 64) private String matchId;
    @Column(name = "user_name", nullable = false, length = 100) private String userName;
    @Column(nullable = false, length = 500) private String message;
    @Column(name = "moderation_status", nullable = false, length = 20) private String moderationStatus = "APPROVED";
    @Column(name = "moderation_reason") private String moderationReason;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();

    public ChatMessage() {}
    public Long getId() { return id; } public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; } public void setUserId(Long userId) { this.userId = userId; }
    public String getMatchId() { return matchId; } public void setMatchId(String matchId) { this.matchId = matchId; }
    public String getUserName() { return userName; } public void setUserName(String userName) { this.userName = userName; }
    public String getMessage() { return message; } public void setMessage(String message) { this.message = message; }
    public String getModerationStatus() { return moderationStatus; } public void setModerationStatus(String moderationStatus) { this.moderationStatus = moderationStatus; }
    public String getModerationReason() { return moderationReason; } public void setModerationReason(String moderationReason) { this.moderationReason = moderationReason; }
    public Instant getCreatedAt() { return createdAt; } public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
