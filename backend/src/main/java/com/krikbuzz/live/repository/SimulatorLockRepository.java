package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.SimulatorLock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface SimulatorLockRepository extends JpaRepository<SimulatorLock, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM SimulatorLock l WHERE l.lockName = :name")
    Optional<SimulatorLock> findByLockNameForUpdate(@Param("name") String name);
}
