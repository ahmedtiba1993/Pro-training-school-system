package com.tiba.pts.modules.room.domain.entity;

import com.tiba.pts.core.domain.BaseEntity;
import com.tiba.pts.modules.room.domain.enums.RoomStatus;
import com.tiba.pts.modules.room.domain.enums.RoomType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "rooms")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class Room extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "room_seq")
  @SequenceGenerator(name = "room_seq", sequenceName = "room_seq", allocationSize = 1)
  private Long id;

  @Column(nullable = false, unique = true, length = 50)
  private String code;

  @Column(nullable = false, unique = true, length = 100)
  private String name;

  @Column(nullable = false, length = 255)
  private String emplacement;

  @Column(nullable = false)
  private Integer capacity;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private RoomType type;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  @Builder.Default
  private RoomStatus status = RoomStatus.DRAFT;
}
