import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { FormBuilder, Validators, ReactiveFormsModule } from '@angular/forms';
import {
  RoomControllerService,
  RoomStatusStatsResponse,
  RoomResponse,
  RoomRequest,
  RoomUpdateRequest
} from '../../../../core/api';
import { ToastService } from '../../../../shared/services/toast.service';

export enum RoomType {
  CLASSROOM = 'CLASSROOM',
  COMPUTER_LAB = 'COMPUTER_LAB',
  WORKSHOP = 'WORKSHOP',
  MEETING_ROOM = 'MEETING_ROOM'
}

export enum RoomStatus {
  DRAFT = 'DRAFT',
  ACTIVE = 'ACTIVE',
  MAINTENANCE = 'MAINTENANCE',
  ARCHIVED = 'ARCHIVED'
}

@Component({
  selector: 'app-room',
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './room.html',
  styleUrl: './room.css'
})
export class Room implements OnInit {
  private roomsService = inject(RoomControllerService);
  private fb = inject(FormBuilder);
  private toastService = inject(ToastService);

  readonly successMessages: Record<string, string> = {
    ROOM_ROOM_CREATED_SUCCESSFULLY: 'La salle a été créée avec succès.',
    ROOM_ROOM_UPDATED_SUCCESSFULLY: 'La salle a été modifiée avec succès.',
    ROOM_ROOM_STATUS_CHANGED_SUCCESSFULLY: 'Le statut de la salle a été modifié avec succès.',
    ROOM_ROOM_ACTIVE_LIST_RETRIEVED_SUCCESSFULLY: 'Liste des salles récupérée avec succès.',
    // Backward compatibility
    ROOM_CREATED_SUCCESSFULLY: 'La salle a été créée avec succès.',
    ROOM_UPDATED_SUCCESSFULLY: 'La salle a été modifiée avec succès.',
    ROOM_STATUS_CHANGED: 'Le statut de la salle a été modifié avec succès.',
    ACTIVE_ROOM_LIST_RETRIEVED: 'Liste des salles récupérée avec succès.'
  };

  readonly errorMessages: Record<string, string> = {
    ROOM_NAME_ALREADY_EXISTS: 'Une salle avec ce nom existe déjà.',
    ROOM_CODE_ALREADY_EXISTS: 'Une salle avec ce code existe déjà.',
    ROOM_NOT_FOUND: 'Salle introuvable.',
    ROOM_ROOM_NOT_FOUND: 'Salle introuvable.'
  };

  // --- MAIN STATE SIGNALS ---
  roomStats = signal<RoomStatusStatsResponse | null>(null);
  rooms = signal<RoomResponse[]>([]);

  isModalOpen = signal<boolean>(false);
  isEditModalOpen = signal<boolean>(false);
  editingRoomId = signal<number | null>(null);
  isSubmitting = signal<boolean>(false);

  isConfirmModalOpen = signal<boolean>(false);
  pendingRoomId = signal<number | null>(null);
  pendingStatus = signal<RoomStatus | null>(null);

  searchQuery = signal<string>('');
  selectedType = signal<string>('');
  selectedStatus = signal<string>('');

  roomTypeOptions = [
    { value: RoomType.CLASSROOM, label: 'Salle de Cours Standard' },
    { value: RoomType.COMPUTER_LAB, label: 'Laboratoire Informatique' },
    { value: RoomType.WORKSHOP, label: 'Atelier Technique' },
    { value: RoomType.MEETING_ROOM, label: 'Salle de Réunion / Soutenance' }
  ];

  roomStatusOptions = [
    { value: RoomStatus.DRAFT, label: "En cours d'aménagement" },
    { value: RoomStatus.ACTIVE, label: 'Disponible' },
    { value: RoomStatus.MAINTENANCE, label: 'En Maintenance' },
    { value: RoomStatus.ARCHIVED, label: 'Archivée' }
  ];

  roomForm = this.fb.nonNullable.group({
    code: ['', [Validators.required]],
    name: ['', [Validators.required]],
    emplacement: ['', [Validators.required]],
    capacity: [30, [Validators.required, Validators.min(1)]],
    type: [RoomType.CLASSROOM, [Validators.required]],
    status: [RoomStatus.ACTIVE, [Validators.required]]
  });

  filteredRooms = computed(() => {
    let list = this.rooms();
    const query = this.searchQuery()
      .toLowerCase()
      .trim();
    const type = this.selectedType();
    const status = this.selectedStatus();

    if (query) {
      list = list.filter(
        room =>
          room.name?.toLowerCase().includes(query) ||
          room.code?.toLowerCase().includes(query) ||
          room.emplacement?.toLowerCase().includes(query)
      );
    }
    if (type) list = list.filter(room => room.type === type);
    if (status) list = list.filter(room => room.status === status);

    return list;
  });

  pendingStatusLabel = computed(() => {
    const status = this.pendingStatus();
    return this.roomStatusOptions.find(o => o.value === status)?.label ?? '';
  });

  ngOnInit(): void {
    this.refreshDashboard();
  }

  refreshDashboard(): void {
    this.roomsService.getRoomStatusStats().subscribe({
      next: response => {
        if (response?.data) this.roomStats.set(response.data);
      },
      error: err => console.error('Erreur stats:', err)
    });

    this.roomsService.getAllRooms({ page: 0, size: 1000 }).subscribe({
      next: response => {
        if (response?.data?.content) {
          this.rooms.set(response.data.content);
        } else if (Array.isArray(response?.data)) {
          this.rooms.set(response.data as any);
        } else {
          this.rooms.set([]);
        }
      },
      error: err => console.error('Erreur liste salles:', err)
    });
  }

  triggerStatusChange(id: number, newStatus: string): void {
    this.pendingRoomId.set(id);
    this.pendingStatus.set(newStatus as RoomStatus);
    this.isConfirmModalOpen.set(true);
  }

  cancelStatusChange(): void {
    this.isConfirmModalOpen.set(false);
    this.pendingRoomId.set(null);
    this.pendingStatus.set(null);
    this.rooms.set([...this.rooms()]);
  }

  confirmStatusChange(): void {
    const id = this.pendingRoomId();
    const newStatus = this.pendingStatus();
    if (id === null || !newStatus) return;

    this.roomsService.changeRoomStatus(id, newStatus as any).subscribe({
      next: (res) => {
        this.isConfirmModalOpen.set(false);
        this.pendingRoomId.set(null);
        this.pendingStatus.set(null);
        this.refreshDashboard();
        const msg = (res?.message && this.successMessages[res.message]) || 'Le statut de la salle a été modifié avec succès.';
        this.toastService.success(msg);
      },
      error: err => {
        this.isConfirmModalOpen.set(false);
        this.handleBackendError(err, 'Impossible de modifier le statut de la salle.');
      }
    });
  }

  openModal(): void {
    this.roomForm.reset({
      code: '',
      name: '',
      emplacement: '',
      capacity: 30,
      type: RoomType.CLASSROOM,
      status: RoomStatus.ACTIVE
    });
    this.isModalOpen.set(true);
  }

  closeModal(): void {
    this.isModalOpen.set(false);
  }

  handleFormSubmit(): void {
    if (this.roomForm.invalid || this.isSubmitting()) return;
    this.isSubmitting.set(true);
    const formVal = this.roomForm.getRawValue();
    const requestPayload: RoomRequest = {
      code: formVal.code.trim(),
      name: formVal.name.trim(),
      emplacement: formVal.emplacement.trim(),
      capacity: formVal.capacity,
      type: formVal.type as unknown as RoomRequest.TypeEnum
    };

    this.roomsService.createRoom(requestPayload).subscribe({
      next: (res) => {
        this.isSubmitting.set(false);
        this.closeModal();
        this.refreshDashboard();
        const msg = (res?.message && this.successMessages[res.message]) || 'La salle a été créée avec succès.';
        this.toastService.success(msg);
      },
      error: err => {
        this.isSubmitting.set(false);
        this.handleBackendError(err, 'Une erreur est survenue lors de la création.');
      }
    });
  }

  openEditModal(room: RoomResponse): void {
    this.editingRoomId.set(room.id ?? null);
    this.roomForm.patchValue({
      code: room.code ?? '',
      name: room.name ?? '',
      emplacement: room.emplacement ?? '',
      capacity: room.capacity ?? 30,
      type: (room.type as RoomType) ?? RoomType.CLASSROOM,
      status: (room.status as RoomStatus) ?? RoomStatus.ACTIVE
    });
    this.isEditModalOpen.set(true);
  }

  closeEditModal(): void {
    this.isEditModalOpen.set(false);
    this.editingRoomId.set(null);
  }

  handleEditFormSubmit(): void {
    const roomId = this.editingRoomId();
    if (this.roomForm.invalid || this.isSubmitting() || roomId === null) return;

    this.isSubmitting.set(true);
    const formVal = this.roomForm.getRawValue();
    const requestPayload: RoomUpdateRequest = {
      name: formVal.name.trim(),
      emplacement: formVal.emplacement.trim(),
      capacity: formVal.capacity,
      type: formVal.type as unknown as RoomUpdateRequest.TypeEnum
    };

    this.roomsService.updateRoom(roomId, requestPayload).subscribe({
      next: (res) => {
        this.isSubmitting.set(false);
        this.closeEditModal();
        this.refreshDashboard();
        const msg = (res?.message && this.successMessages[res.message]) || 'La salle a été modifiée avec succès.';
        this.toastService.success(msg);
      },
      error: err => {
        this.isSubmitting.set(false);
        this.handleBackendError(err, 'Une erreur est survenue lors de la modification.');
      }
    });
  }

  getFriendlyType(type?: string): string {
    return this.roomTypeOptions.find(o => o.value === type)?.label ?? type ?? 'Inconnu';
  }

  /**
   * Centralizes and translates backend technical error messages for the user
   */
  private handleBackendError(err: any, fallbackMessage: string): void {
    const backendMessage = err?.error?.message;

    if (backendMessage && this.errorMessages[backendMessage]) {
      this.toastService.error(this.errorMessages[backendMessage]);
    } else if (err?.error?.errors && Array.isArray(err.error.errors) && err.error.errors.length > 0) {
      err.error.errors.forEach((e: { field?: string; message?: string }) => {
        const msg = (e.message && this.errorMessages[e.message]) || e.message || fallbackMessage;
        this.toastService.error(msg);
      });
    } else {
      this.toastService.error(backendMessage || fallbackMessage);
    }
  }
}
