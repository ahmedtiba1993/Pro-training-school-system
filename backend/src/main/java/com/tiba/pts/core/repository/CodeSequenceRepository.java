package com.tiba.pts.core.repository;

import com.tiba.pts.core.domain.CodeSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CodeSequenceRepository extends JpaRepository<CodeSequence, Long> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT c FROM CodeSequence c WHERE c.scopeKey = :scopeKey")
  Optional<CodeSequence> findByScopeKeyForUpdate(@Param("scopeKey") String scopeKey);
}
