package com.tiba.pts.modules.trainingsession.repository;

import com.tiba.pts.modules.trainingsession.domain.entity.ContinuousPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContinuousPromotionRepository extends JpaRepository<ContinuousPromotion, Long> {

  @Override
  @EntityGraph(attributePaths = {"training.level", "training.specialty"})
  Page<ContinuousPromotion> findAll(Pageable pageable);

  @Override
  @EntityGraph(attributePaths = {"training.level", "training.specialty"})
  Optional<ContinuousPromotion> findById(Long id);

  @EntityGraph(attributePaths = {"training.level", "training.specialty"})
  Page<ContinuousPromotion> findByStatus(PromotionStatus status, Pageable pageable);

  @EntityGraph(attributePaths = {"training.level", "training.specialty"})
  List<ContinuousPromotion> findByStatus(PromotionStatus status, Sort sort);

  boolean existsByNameIgnoreCase(String name);
}
