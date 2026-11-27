package com.tiba.pts.modules.subject.domain.entity;

import com.tiba.pts.core.domain.BaseEntity;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.subject.domain.enums.SubjectStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Entity
@Table(
    name = "subjects",
    uniqueConstraints = {
      @UniqueConstraint(
          name = "uk_subjects_training_name",
          columnNames = {"training_id", "name"})
    })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Subject extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "subject_seq")
  @SequenceGenerator(name = "subject_seq", sequenceName = "subject_seq", allocationSize = 1)
  private Long id;

  @Column(nullable = false, unique = true, updatable = false, length = 50)
  private String code;

  @Column(nullable = false, length = 255)
  private String name;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(nullable = false)
  private Integer theoryHours;

  @Column(nullable = false)
  private Integer practicalHours;

  @Column(nullable = false)
  private Integer totalHours;

  @Column(name = "default_coefficient", nullable = false, precision = 5, scale = 2)
  private BigDecimal defaultCoefficient;

  @Column(length = 500)
  private String pdfFilePath;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private SubjectStatus status;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "training_id", nullable = false, foreignKey = @ForeignKey(name = "fk_subjects_training"))
  private Training training;
}
