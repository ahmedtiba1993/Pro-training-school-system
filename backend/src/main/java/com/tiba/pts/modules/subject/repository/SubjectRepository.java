package com.tiba.pts.modules.subject.repository;

import com.tiba.pts.modules.subject.domain.entity.Subject;
import com.tiba.pts.modules.subject.domain.enums.SubjectStatus;
import com.tiba.pts.modules.subject.dto.response.SubjectShortResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SubjectRepository extends JpaRepository<Subject, Long> {
  boolean existsByCode(String code);

  boolean existsByTrainingIdAndNameIgnoreCase(Long trainingId, String name);

  boolean existsByTrainingIdAndNameIgnoreCaseAndIdNot(Long trainingId, String name, Long id);

  Optional<Subject> findByCode(String code);

  @EntityGraph(attributePaths = {"training"})
  Optional<Subject> findWithTrainingById(Long id);

  @Query(
      """
      SELECT new com.tiba.pts.modules.subject.dto.response.SubjectShortResponse(
          s.id, s.name, s.defaultCoefficient, s.theoryHours, s.practicalHours
      )
      FROM Subject s
      WHERE s.training.id = :trainingId
        AND s.status = :status
      ORDER BY LOWER(s.name) ASC, s.id ASC
      """)
  List<SubjectShortResponse> findShortByTrainingIdAndStatus(
      @Param("trainingId") Long trainingId, @Param("status") SubjectStatus status);

  @Query(
      """
      SELECT s
      FROM Subject s
      LEFT JOIN FETCH s.training t
      LEFT JOIN FETCH t.level
      LEFT JOIN FETCH t.specialty
      WHERE s.id = :id
      """)
  Optional<Subject> findByIdWithDetails(@Param("id") Long id);

  @Query(
      """
      SELECT s
      FROM Subject s
      LEFT JOIN FETCH s.training t
      LEFT JOIN FETCH t.level
      LEFT JOIN FETCH t.specialty
      ORDER BY s.createdDate DESC, s.id DESC
      """)
  List<Subject> findAllWithDetails();

  @Query(
      value =
          """
          SELECT s
          FROM Subject s
          LEFT JOIN FETCH s.training t
          LEFT JOIN FETCH t.level l
          LEFT JOIN FETCH t.specialty sp
          WHERE (CAST(:search AS string) IS NULL
                 OR TRIM(CAST(:search AS string)) = ''
                 OR LOWER(s.name) LIKE LOWER(CONCAT('%', TRIM(CAST(:search AS string)), '%'))
                 OR LOWER(s.code) LIKE LOWER(CONCAT('%', TRIM(CAST(:search AS string)), '%')))
          AND (CAST(:levelId AS long) IS NULL OR l.id = :levelId)
          AND (CAST(:trainingId AS long) IS NULL OR t.id = :trainingId)
          """,
      countQuery =
          """
          SELECT COUNT(s)
          FROM Subject s
          LEFT JOIN s.training t
          LEFT JOIN t.level l
          WHERE (CAST(:search AS string) IS NULL
                 OR TRIM(CAST(:search AS string)) = ''
                 OR LOWER(s.name) LIKE LOWER(CONCAT('%', TRIM(CAST(:search AS string)), '%'))
                 OR LOWER(s.code) LIKE LOWER(CONCAT('%', TRIM(CAST(:search AS string)), '%')))
          AND (CAST(:levelId AS long) IS NULL OR l.id = :levelId)
          AND (CAST(:trainingId AS long) IS NULL OR t.id = :trainingId)
          """)
  Page<Subject> findAllPagedWithDetails(
      @Param("search") String search,
      @Param("levelId") Long levelId,
      @Param("trainingId") Long trainingId,
      Pageable pageable);
}
