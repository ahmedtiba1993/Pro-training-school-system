package com.tiba.pts.modules.trainingsession.repository;

import com.tiba.pts.modules.trainingsession.domain.entity.AccreditedPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.repository.projection.PromotionStatusStatsProjection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AccreditedPromotionRepository extends JpaRepository<AccreditedPromotion, Long> {

  @Override
  @EntityGraph(attributePaths = {"training.level", "training.specialty", "academicYear"})
  Page<AccreditedPromotion> findAll(Pageable pageable);

  @Override
  @EntityGraph(attributePaths = {"training.level", "training.specialty", "academicYear"})
  Optional<AccreditedPromotion> findById(Long id);

  // To retrieve with a limit
  @EntityGraph(attributePaths = {"training.level", "training.specialty", "academicYear"})
  Page<AccreditedPromotion> findByStatus(PromotionStatus status, Pageable pageable);

  // To retrieve all of a status
  @EntityGraph(attributePaths = {"training.level", "training.specialty", "academicYear"})
  List<AccreditedPromotion> findByStatus(PromotionStatus status, Sort sort);

  boolean existsByTrainingIdAndAcademicYearId(Long trainingId, Long academicYearId);

  boolean existsByTrainingIdAndAcademicYearIdAndNameIgnoreCase(
      Long trainingId, Long academicYearId, String name);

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

  @Modifying
  @Query(
      """
        UPDATE AccreditedPromotion p
        SET p.startDate = :startDate,
            p.endDate = :endDate
        WHERE p.academicYear.id = :yearId
        AND p.status != 'CANCELLED'
        AND p.status != 'COMPLETED'
    """)
  void updateDatesByAcademicYearId(
      @Param("startDate") LocalDate startDate,
      @Param("endDate") LocalDate endDate,
      @Param("yearId") Long yearId);

  @Query(
      """
        SELECT MAX(p.registrationDeadline)
        FROM AccreditedPromotion p
        WHERE p.academicYear.id = :yearId
        AND p.status != 'CANCELLED'
    """)
  Optional<LocalDate> findMaxRegistrationDeadlineByAcademicYearId(
      @Param("yearId") Long yearId);

  @Query(
      """
      SELECT p.status AS status,
             COUNT(p) AS promotionCount,
             COALESCE(SUM(p.enrollmentCount), 0) AS totalEnrollments
      FROM AccreditedPromotion p
      WHERE p.status IN :statuses
      GROUP BY p.status
  """)
  List<PromotionStatusStatsProjection> getStatsByStatuses(
      @Param("statuses") List<PromotionStatus> statuses);

  List<AccreditedPromotion> findByStatusIn(List<PromotionStatus> statuses, Sort sort);

  Page<AccreditedPromotion> findByStatusIn(List<PromotionStatus> statuses, Pageable pageable);

  @Query(
      "SELECT COUNT(p) FROM AccreditedPromotion p WHERE p.training.id = :trainingId AND p.academicYear.id = :academicYearId")
  long countByTrainingAndAcademicYear(
      @Param("trainingId") Long trainingId, @Param("academicYearId") Long academicYearId);
}
