package com.tiba.pts.modules.trainingsession.repository;

import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.trainingsession.domain.entity.Promotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.response.PromotionStatisticsResponse;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PromotionRepository extends JpaRepository<Promotion, Long> {

  @Query("SELECT p.training.id FROM Promotion p WHERE p.id = :id")
  Optional<Long> findTrainingIdById(@Param("id") Long id);

  @EntityGraph(attributePaths = {"training.level", "training.specialty"})
  @Query("SELECT p FROM Promotion p WHERE p.id = :id")
  Optional<Promotion> findWithTrainingDetailsById(@Param("id") Long id);

  @Query(
      """
      SELECT new com.tiba.pts.modules.trainingsession.dto.response.PromotionStatisticsResponse(
          COUNT(CASE WHEN p.status = PLANNED THEN 1 END),
          COUNT(CASE WHEN p.status = ENROLLMENT THEN 1 END),
          COUNT(CASE WHEN p.status = IN_PROGRESS THEN 1 END),
          COUNT(CASE WHEN p.status = CLOSING THEN 1 END),
          COALESCE(SUM(CASE WHEN p.status != CANCELLED THEN p.enrollmentCount ELSE 0 END), 0L)
      )
      FROM Promotion p
      WHERE (:trainingType IS NULL OR p.training.trainingType = :trainingType)
      """)
  PromotionStatisticsResponse getStatisticsByTrainingType(
      @Param("trainingType") TrainingType trainingType);

  @Query(
      """
      SELECT p FROM Promotion p
      WHERE p.training.id = :trainingId
        AND p.enrollmentCount < p.capacity
        AND (p.status = com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus.ENROLLMENT
             OR (p.status = com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus.IN_PROGRESS
                 AND CURRENT_DATE >= p.registrationOpeningDate
                 AND CURRENT_DATE <= p.registrationDeadline))
      """)
  List<Promotion> findOpenForEnrollmentByTrainingId(@Param("trainingId") Long trainingId);

  boolean existsByTrainingId(Long id);

  boolean existsByCodeIgnoreCase(String generatedCode);

  long countByCodeStartingWithIgnoreCase(String prefix);

  List<Promotion> findByStatusIn(List<PromotionStatus> statuses);

  @Query(
      "SELECT COALESCE(SUM(p.enrollmentCount), 0) FROM Promotion p WHERE p.status = com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus.IN_PROGRESS")
  long countActiveSessionStudents();
}
