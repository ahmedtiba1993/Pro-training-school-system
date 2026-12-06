package com.tiba.pts.core.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "code_sequences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class CodeSequence extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "code_sequence_seq")
  @SequenceGenerator(
      name = "code_sequence_seq",
      sequenceName = "code_sequence_seq",
      allocationSize = 1)
  private Long id;

  @Column(name = "scope_key", nullable = false, unique = true, length = 64)
  private String scopeKey;

  @Column(name = "last_value", nullable = false)
  private Long lastValue;
}
