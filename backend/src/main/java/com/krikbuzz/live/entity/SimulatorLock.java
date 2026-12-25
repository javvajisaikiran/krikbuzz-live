package com.krikbuzz.live.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "simulator_locks")
public class SimulatorLock {
    @Id @Column(name = "lock_name", length = 64) private String lockName;
    @Column(name = "owner_id", nullable = false, length = 128) private String ownerId;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    public SimulatorLock() {}
    public SimulatorLock(String lockName, String ownerId, Instant expiresAt) {
        this.lockName = lockName; this.ownerId = ownerId; this.expiresAt = expiresAt; this.updatedAt = Instant.now();
    }
    public String getLockName() { return lockName; } public void setLockName(String lockName) { this.lockName = lockName; }
    public String getOwnerId() { return ownerId; } public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
    public Instant getExpiresAt() { return expiresAt; } public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public Instant getUpdatedAt() { return updatedAt; } public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
