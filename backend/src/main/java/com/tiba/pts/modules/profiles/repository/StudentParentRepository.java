package com.tiba.pts.modules.profiles.repository;

import com.tiba.pts.modules.profiles.domain.entity.StudentParent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StudentParentRepository extends JpaRepository<StudentParent, Long> {

  interface GuardianContactProjection {
    Long getStudentId();

    String getPhone();
  }

  @Query(
      "SELECT sp.student.id AS studentId, p.phone AS phone "
          + "FROM StudentParent sp JOIN sp.parent p "
          + "WHERE sp.student.id IN :studentIds "
          + "AND sp.isLegalGuardian = true "
          + "AND p.phone IS NOT NULL "
          + "AND TRIM(p.phone) <> '' "
          + "ORDER BY sp.id ASC")
  List<GuardianContactProjection> findGuardianPhonesByStudentIds(
      @Param("studentIds") List<Long> studentIds);
}
