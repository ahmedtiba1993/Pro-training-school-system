package com.tiba.pts.modules.documents.domain.entity;

import com.tiba.pts.core.domain.BaseEntity;
import com.tiba.pts.modules.documents.domain.enums.DocumentCondition;
import com.tiba.pts.modules.documents.domain.enums.DocumentNature;
import com.tiba.pts.modules.specialty.domain.entity.Level;
import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "enrollment_documents")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class EnrollmentDocument extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "registration_document_seq")
  @SequenceGenerator(
      name = "registration_document_seq",
      sequenceName = "registration_document_seq",
      allocationSize = 1)
  private Long id;

  @Column(nullable = false, unique = true, updatable = false, length = 50)
  private String code;

  @Column(nullable = false, unique = true)
  private String label;

  @Column(nullable = false, unique = true)
  private String labelAr;

  @Column(nullable = false)
  private Integer quantity;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private DocumentNature nature;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private DocumentCondition condition;

  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(
      name = "registration_document_levels",
      joinColumns =
          @JoinColumn(
              name = "document_id",
              foreignKey =
                  @ForeignKey(name = "fk_registration_document_levels_document")),
      inverseJoinColumns =
          @JoinColumn(
              name = "level_id",
              foreignKey = @ForeignKey(name = "fk_registration_document_levels_level")))
  private Set<Level> levels = new HashSet<>();

  @Column(name = "mandatory", nullable = false)
  private Boolean mandatory;

  @Column(name = "is_active", nullable = false)
  private Boolean isActive = false;
}
