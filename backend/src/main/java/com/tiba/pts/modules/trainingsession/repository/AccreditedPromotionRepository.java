package com.tiba.pts.modules.trainingsession.repository;

import com.tiba.pts.modules.trainingsession.domain.entity.AccreditedPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AccreditedPromotionRepository extends JpaRepository<AccreditedPromotion, Long> {

  @Override
  @EntityGraph(attributePaths = {"training.level", "training.specialty", "academicYear"})
  Page<AccreditedPromotion> findAll(Pageable pageable);

  @Override
  @EntityGraph(attributePaths = {"training.level", "training.specialty", "academicYear"})
  Optional<AccreditedPromotion> findById(Long id);

  @EntityGraph(attributePaths = {"training.level", "training.specialty", "academicYear"})
  List<AccreditedPromotion> findByStatus(PromotionStatus status, Pageable pageable);

  boolean existsByTrainingIdAndAcademicYearIdAndStatusNot(
      Long trainingId, Long academicYearId, PromotionStatus status);

  boolean existsByAcademicYearId(Long academicYearId);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
      """
        UPDATE AccreditedPromotion p
        SET p.status = :newStatus,
            p.modifiedDate = CURRENT_TIMESTAMP
        WHERE p.academicYear.id = :yearId
        AND p.status NOT IN ('CANCELLED', 'COMPLETED')
    """)
  void updateStatusByAcademicYearId(
      @Param("newStatus") PromotionStatus newStatus, @Param("yearId") Long yearId);

  @Query(
      """
      SELECT COUNT(p) > 0
      FROM AccreditedPromotion p
      WHERE p.academicYear.id = :yearId
        AND p.status NOT IN ('CANCELLED', 'COMPLETED')
        AND NOT EXISTS (
          SELECT 1 FROM PromotionSubject ps WHERE ps.promotion.id = p.id
        )
      """)
  boolean existsActivePromotionWithoutSubjectsByAcademicYearId(@Param("yearId") Long yearId);

  List<AccreditedPromotion> findByStatusIn(List<PromotionStatus> statuses, Pageable pageable);

  @Query(
      "SELECT COUNT(p) FROM AccreditedPromotion p WHERE p.training.id = :trainingId AND p.academicYear.id = :academicYearId")
  long countByTrainingAndAcademicYear(
      @Param("trainingId") Long trainingId, @Param("academicYearId") Long academicYearId);
}
