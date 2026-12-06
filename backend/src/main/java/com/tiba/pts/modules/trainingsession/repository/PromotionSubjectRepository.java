package com.tiba.pts.modules.trainingsession.repository;

import com.tiba.pts.modules.trainingsession.domain.entity.PromotionSubject;
import com.tiba.pts.modules.trainingsession.dto.response.PromotionSubjectResponse;
import com.tiba.pts.modules.trainingsession.repository.projection.PromotionStatsSummaryProjection;
import com.tiba.pts.modules.trainingsession.repository.projection.PromotionSubjectStatsProjection;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PromotionSubjectRepository extends JpaRepository<PromotionSubject, Long> {

  boolean existsByPromotionId(Long promotionId);

  /**
   * Checks if a subject is already assigned to a promotion for a given academic period.
   */
  boolean existsByPromotionIdAndSubjectIdAndAcademicPeriodId(
      Long promotionId, Long subjectId, Long academicPeriodId);

  /**
   * Checks if a subject is already assigned to a short-term promotion (without academic period).
   */
  boolean existsByPromotionIdAndSubjectIdAndAcademicPeriodIsNull(Long promotionId, Long subjectId);

  boolean existsByAcademicPeriodId(Long academicPeriodId);

  /**
   * Retrieves the list of all subjects assigned to a specific promotion.
   */
  @EntityGraph(attributePaths = {"subject"})
  List<PromotionSubject> findByPromotionId(Long promotionId);

  @Query(
      """
      SELECT new com.tiba.pts.modules.trainingsession.dto.response.PromotionSubjectResponse(
          ps.id,
          s.name,
          ps.theoryHours,
          ps.practicalHours,
          ps.totalHours,
          ps.coefficient
      )
      FROM PromotionSubject ps
      JOIN ps.subject s
      WHERE ps.promotion.id = :promotionId
      ORDER BY LOWER(s.name) ASC, ps.id ASC
      """)
  List<PromotionSubjectResponse> findResponsesByPromotionId(@Param("promotionId") Long promotionId);

  @EntityGraph(attributePaths = {"subject"})
  List<PromotionSubject> findByPromotionIdAndAcademicPeriodId(
      Long promotionId, Long academicPeriodId);

  @Query(
      """
      SELECT new com.tiba.pts.modules.trainingsession.dto.response.PromotionSubjectResponse(
          ps.id,
          s.name,
          ps.theoryHours,
          ps.practicalHours,
          ps.totalHours,
          ps.coefficient
      )
      FROM PromotionSubject ps
      JOIN ps.subject s
      WHERE ps.promotion.id = :promotionId
        AND ps.academicPeriod.id = :academicPeriodId
      ORDER BY LOWER(s.name) ASC, ps.id ASC
      """)
  List<PromotionSubjectResponse> findResponsesByPromotionIdAndAcademicPeriodId(
      @Param("promotionId") Long promotionId, @Param("academicPeriodId") Long academicPeriodId);

  @Query(
      """
      SELECT p.name AS promotionName,
             t.trainingType AS trainingType,
             p.status AS promotionStatus,
             ay.label AS academicYearLabel,
             l.code AS levelCode,
             sp.code AS specialtyCode,
             COUNT(ps.id) AS totalSubjects,
             COALESCE(SUM(ps.coefficient), 0) AS totalCoefficient,
             COALESCE(SUM(ps.totalHours), 0) AS globalHourlyVolume
      FROM Promotion p
      JOIN p.training t
      JOIN t.level l
      JOIN t.specialty sp
      LEFT JOIN AccreditedPromotion ap ON ap.id = p.id
      LEFT JOIN ap.academicYear ay
      LEFT JOIN PromotionSubject ps ON ps.promotion.id = p.id
      WHERE p.id = :promotionId
      GROUP BY p.id, p.name, t.trainingType, p.status, ay.label, l.code, sp.code
      """)
  Optional<PromotionStatsSummaryProjection> findStatsSummaryByPromotionId(
      @Param("promotionId") Long promotionId);

  @Query(
      """
      SELECT COUNT(ps) AS totalSubjects,
             COALESCE(SUM(ps.coefficient), 0) AS totalCoefficient,
             COALESCE(SUM(ps.totalHours), 0) AS globalHourlyVolume
      FROM PromotionSubject ps
      WHERE ps.promotion.id = :promotionId
      """)
  PromotionSubjectStatsProjection getStatsByPromotionId(@Param("promotionId") Long promotionId);
}
