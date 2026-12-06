package com.tiba.pts.modules.profiles.repository;

import com.tiba.pts.modules.profiles.domain.entity.RefTeacherSpecialty;
import com.tiba.pts.modules.profiles.domain.enums.TeacherStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface RefTeacherSpecialtyRepository extends JpaRepository<RefTeacherSpecialty, Long> {

  interface SpecialtyWithActiveTeacherCount {
    Long getId();

    String getCode();

    String getLabel();

    String getDescription();

    long getTeacherCount();
  }

  Set<RefTeacherSpecialty> findByIdIn(Set<Long> ids);

  boolean existsByCode(String code);

  boolean existsByCodeIgnoreCase(String code);

  boolean existsByLabel(String label);

  boolean existsByLabelIgnoreCase(String label);

  boolean existsByLabelAndIdNot(String label, Long id);

  boolean existsByLabelIgnoreCaseAndIdNot(String label, Long id);

  @Query(
      "SELECT s.id AS id, s.code AS code, s.label AS label, s.description AS description, "
          + "COUNT(t.id) AS teacherCount "
          + "FROM RefTeacherSpecialty s "
          + "LEFT JOIN s.teachers t ON t.status = :activeStatus "
          + "WHERE (:keyword IS NULL OR :keyword = '' "
          + "OR LOWER(s.label) LIKE LOWER(CONCAT('%', :keyword, '%'))) "
          + "GROUP BY s.id, s.code, s.label, s.description "
          + "ORDER BY s.label ASC")
  List<SpecialtyWithActiveTeacherCount> findAllWithActiveTeacherCount(
      @Param("keyword") String keyword, @Param("activeStatus") TeacherStatus activeStatus);

  @Query(
      "SELECT s.id AS id, s.code AS code, s.label AS label, s.description AS description, "
          + "COUNT(t.id) AS teacherCount "
          + "FROM RefTeacherSpecialty s "
          + "LEFT JOIN s.teachers t ON t.status = :activeStatus "
          + "WHERE s.id = :id "
          + "GROUP BY s.id, s.code, s.label, s.description")
  Optional<SpecialtyWithActiveTeacherCount> findByIdWithActiveTeacherCount(
      @Param("id") Long id, @Param("activeStatus") TeacherStatus activeStatus);
}
