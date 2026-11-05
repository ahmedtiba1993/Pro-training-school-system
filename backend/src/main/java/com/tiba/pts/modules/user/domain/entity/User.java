package com.tiba.pts.modules.user.domain.entity;

import com.tiba.pts.modules.profiles.domain.entity.Person;
import com.tiba.pts.modules.user.domain.enums.Role;
import com.tiba.pts.modules.user.domain.enums.UserStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
@Entity
@Table(
    name = "users",
    uniqueConstraints = {
      @UniqueConstraint(
          name = "uk_users_person_role",
          columnNames = {"person_id", "role"})
    })
public class User implements UserDetails {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(unique = true, nullable = false)
  private String username;

  @Column(nullable = false)
  private String password;

  @Enumerated(EnumType.STRING)
  private Role role;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  @ColumnDefault("'PENDING'")
  private UserStatus status;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "person_id",
      referencedColumnName = "id",
      foreignKey = @ForeignKey(name = "fk_users_person"))
  private Person person;

  @Column(nullable = false)
  @Builder.Default
  @ColumnDefault("true")
  private boolean forcePasswordChange = true;

  @Column(name = "last_login_at")
  private Instant lastLoginAt;

  @Column(name = "password_changed_at")
  private Instant passwordChangedAt;

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return role != null ? List.of(new SimpleGrantedAuthority(role.name())) : List.of();
  }

  @Override
  public boolean isAccountNonExpired() {
    return true;
  }

  @Override
  public boolean isAccountNonLocked() {
    return status != UserStatus.SUSPENDED;
  }

  @Override
  public boolean isCredentialsNonExpired() {
    return true;
  }

  @Override
  public boolean isEnabled() {
    return status == UserStatus.ACTIVE || status == UserStatus.PENDING;
  }
}
