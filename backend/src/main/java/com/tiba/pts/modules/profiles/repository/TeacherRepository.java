package com.tiba.pts.modules.profiles.repository;

import com.tiba.pts.modules.profiles.domain.entity.Teacher;
import com.tiba.pts.modules.profiles.domain.enums.ContractType;
import com.tiba.pts.modules.profiles.domain.enums.TeacherStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TeacherRepository extends JpaRepository<Teacher, Long> {

  boolean existsByCode(String code);

  boolean existsByEmail(String email);

  boolean existsByCin(String cin);

  long countByStatus(TeacherStatus status);

  @Query(
      "SELECT t.id FROM Teacher t "
          + "WHERE (:status IS NULL OR t.status = :status) "
          + "AND (:contractType IS NULL OR t.contractType = :contractType) "
          + "AND (:specialtyId IS NULL OR EXISTS ("
          + "SELECT 1 FROM t.specialties s WHERE s.id = :specialtyId)) "
          + "AND (:keyword IS NULL OR :keyword = '' OR "
          + "LOWER(t.firstName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
          + "LOWER(t.lastName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
          + "LOWER(t.phone) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
          + "LOWER(t.cin) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
          + "LOWER(t.code) LIKE LOWER(CONCAT('%', :keyword, '%')))")
  Page<Long> searchTeacherIds(
      @Param("keyword") String keyword,
      @Param("specialtyId") Long specialtyId,
      @Param("contractType") ContractType contractType,
      @Param("status") TeacherStatus status,
      Pageable pageable);

  @Query("SELECT DISTINCT t FROM Teacher t LEFT JOIN FETCH t.specialties WHERE t.id IN :ids")
  List<Teacher> findAllWithSpecialtiesByIdIn(@Param("ids") List<Long> ids);

  boolean existsByPhone(String phone);

  // Retrieve teachers with a specific specialty and a specific status
  List<Teacher> findBySpecialtiesIdAndStatus(Long specialtyId, TeacherStatus status);

  @Query(
      "SELECT t FROM Teacher t JOIN t.specialties s WHERE s.id = :specialtyId AND t.status = :status")
  List<Teacher> findAllBySpecialtyIdAndStatus(
      @Param("specialtyId") Long specialtyId, @Param("status") TeacherStatus status);

  List<Teacher> findByStatus(TeacherStatus status);
}
