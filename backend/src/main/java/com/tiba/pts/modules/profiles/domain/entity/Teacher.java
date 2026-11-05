package com.tiba.pts.modules.profiles.domain.entity;

import com.tiba.pts.modules.profiles.domain.enums.ContractType;
import com.tiba.pts.modules.profiles.domain.enums.AcademicDegree;
import com.tiba.pts.modules.profiles.domain.enums.TeacherStatus;
import com.tiba.pts.modules.user.domain.entity.User;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "teachers")
@PrimaryKeyJoinColumn(foreignKey = @ForeignKey(name = "fk_teachers_person"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class Teacher extends Person {

  @Column(nullable = false, unique = true)
  private String code;

  @Enumerated(EnumType.STRING)
  @Column(name = "contract_type", nullable = false)
  private ContractType contractType;

  @Column(name = "hire_date", nullable = false)
  private LocalDate hireDate;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  @Builder.Default
  private TeacherStatus status = TeacherStatus.ONBOARDING;

  @Enumerated(EnumType.STRING)
  @Column(name = "academic_degree", nullable = false)
  private AcademicDegree degree;

  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(
      name = "teacher_specialties",
      joinColumns =
          @JoinColumn(
              name = "teacher_id",
              foreignKey = @ForeignKey(name = "fk_teacher_specialties_teacher")),
      inverseJoinColumns =
          @JoinColumn(
              name = "specialty_id",
              foreignKey = @ForeignKey(name = "fk_teacher_specialties_specialty")))
  @Builder.Default
  private Set<RefTeacherSpecialty> specialties = new HashSet<>();

  @Override
  public User getUser() {
    return getUserByRole(com.tiba.pts.modules.user.domain.enums.Role.ROLE_TEACHER);
  }
}
