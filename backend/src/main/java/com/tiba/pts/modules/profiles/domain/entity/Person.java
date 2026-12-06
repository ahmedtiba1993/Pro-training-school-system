package com.tiba.pts.modules.profiles.domain.entity;

import com.tiba.pts.core.domain.BaseEntity;
import com.tiba.pts.modules.profiles.domain.enums.Gender;
import com.tiba.pts.modules.user.domain.entity.User;
import com.tiba.pts.modules.user.domain.enums.Role;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Entity
@Table(name = "persons")
@Inheritance(strategy = InheritanceType.JOINED)
@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
public abstract class Person extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "person_seq")
  @SequenceGenerator(name = "person_seq", sequenceName = "person_seq", allocationSize = 1)
  private Long id;

  @Column(name = "first_name", nullable = false)
  private String firstName;

  @Column(name = "last_name", nullable = false)
  private String lastName;

  @Column(name = "first_name_ar")
  private String firstNameAr;

  @Column(name = "last_name_ar")
  private String lastNameAr;

  @Column(unique = true)
  private String email;

  private String phone;

  @Column(unique = true)
  private String cin;

  @Enumerated(EnumType.STRING)
  private Gender gender;

  @OneToMany(mappedBy = "person", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
  @Builder.Default
  private List<User> users = new ArrayList<>();

  public User getUserByRole(Role role) {
    if (users == null || role == null) {
      return null;
    }
    return users.stream().filter(u -> u.getRole() == role).findFirst().orElse(null);
  }

  public User getUser() {
    if (users == null || users.isEmpty()) {
      return null;
    }
    return users.get(0);
  }

  @PrePersist
  @PreUpdate
  private void normalizeContactFields() {
    this.email = normalizeLower(this.email);
    this.cin = normalizeUpper(this.cin);
    this.phone = normalizeTrim(this.phone);
    this.firstName = normalizeTrim(this.firstName);
    this.lastName = normalizeTrim(this.lastName);
    this.firstNameAr = normalizeTrim(this.firstNameAr);
    this.lastNameAr = normalizeTrim(this.lastNameAr);
  }

  private static String normalizeTrim(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private static String normalizeLower(String value) {
    String trimmed = normalizeTrim(value);
    return trimmed != null ? trimmed.toLowerCase(Locale.ROOT) : null;
  }

  private static String normalizeUpper(String value) {
    String trimmed = normalizeTrim(value);
    return trimmed != null ? trimmed.toUpperCase(Locale.ROOT) : null;
  }
}
