import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import {
  RoomControllerService,
  RoomSimpleResponse
} from '../../../../core/api';

export enum RoomType {
  CLASSROOM = 'CLASSROOM',
  COMPUTER_LAB = 'COMPUTER_LAB',
  WORKSHOP = 'WORKSHOP',
  MEETING_ROOM = 'MEETING_ROOM'
}

@Component({
  selector: 'app-teacher-rooms',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './rooms.html',
  styleUrl: './rooms.css'
})
export class TeacherRooms implements OnInit {
  private roomsService = inject(RoomControllerService);

  // --- STATE SIGNALS ---
  rooms = signal<RoomSimpleResponse[]>([]);
  isLoading = signal<boolean>(true);
  errorMessage = signal<string | null>(null);

  searchQuery = signal<string>('');
  selectedType = signal<string>('');

  roomTypeOptions = [
    { value: RoomType.CLASSROOM, label: 'Salle de Cours Standard' },
    { value: RoomType.COMPUTER_LAB, label: 'Laboratoire Informatique' },
    { value: RoomType.WORKSHOP, label: 'Atelier Technique' },
    { value: RoomType.MEETING_ROOM, label: 'Salle de Réunion / Soutenance' }
  ];

  // --- COMPUTED SIGNALS ---
  filteredRooms = computed(() => {
    let list = this.rooms();
    const query = this.searchQuery().toLowerCase().trim();
    const type = this.selectedType();

    if (query) {
      list = list.filter(
        room =>
          room.name?.toLowerCase().includes(query) ||
          room.code?.toLowerCase().includes(query) ||
          room.emplacement?.toLowerCase().includes(query)
      );
    }

    if (type) {
      list = list.filter(room => room.type === type);
    }

    return list;
  });

  totalRoomsCount = computed(() => this.rooms().length);

  computerLabsCount = computed(
    () => this.rooms().filter(r => r.type === RoomType.COMPUTER_LAB).length
  );

  standardClassroomsCount = computed(
    () => this.rooms().filter(r => r.type === RoomType.CLASSROOM).length
  );

  totalCapacity = computed(() =>
    this.rooms().reduce((acc, r) => acc + (r.capacity ?? 0), 0)
  );

  ngOnInit(): void {
    this.loadRooms();
  }

  loadRooms(): void {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    this.roomsService.getActiveRoomsSimple().subscribe({
      next: response => {
        this.isLoading.set(false);
        if (response?.data) {
          this.rooms.set(response.data);
        } else {
          this.rooms.set([]);
        }
      },
      error: err => {
        this.isLoading.set(false);
        console.error('Erreur chargement des salles:', err);
        this.errorMessage.set(
          'Impossible de récupérer la liste des salles disponibles. Veuillez réessayer.'
        );
      }
    });
  }

  getFriendlyType(type?: string): string {
    return this.roomTypeOptions.find(o => o.value === type)?.label ?? type ?? 'Salle';
  }
}
