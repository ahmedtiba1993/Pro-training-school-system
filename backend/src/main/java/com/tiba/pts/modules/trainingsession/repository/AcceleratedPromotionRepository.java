package com.tiba.pts.modules.trainingsession.repository;

import com.tiba.pts.modules.trainingsession.domain.entity.AcceleratedPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AcceleratedPromotionRepository extends JpaRepository<AcceleratedPromotion, Long> {

  @Override
  @EntityGraph(attributePaths = {"training.level", "training.specialty"})
  Page<AcceleratedPromotion> findAll(Pageable pageable);

  @Override
  @EntityGraph(attributePaths = {"training.level", "training.specialty"})
  Optional<AcceleratedPromotion> findById(Long id);

  // To retrieve with a limit
  @EntityGraph(attributePaths = {"training.level", "training.specialty"})
  Page<AcceleratedPromotion> findByStatus(PromotionStatus status, Pageable pageable);

  // To retrieve all of a status
  @EntityGraph(attributePaths = {"training.level", "training.specialty"})
  List<AcceleratedPromotion> findByStatus(PromotionStatus status, Sort sort);
}
