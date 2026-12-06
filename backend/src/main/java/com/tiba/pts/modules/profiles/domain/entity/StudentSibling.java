package com.tiba.pts.modules.profiles.domain.entity;

import com.tiba.pts.core.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "siblings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudentSibling extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "student_sibling_seq")
  @SequenceGenerator(
      name = "student_sibling_seq",
      sequenceName = "student_sibling_seq",
      allocationSize = 1)
  private Long id;

  @Column(name = "full_name", nullable = false)
  private String fullName;

  @Column(nullable = false)
  private Integer age;

  @Column(name = "school_or_workplace")
  private String schoolOrWorkplace;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "student_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_siblings_student"))
  private Student student;
}
