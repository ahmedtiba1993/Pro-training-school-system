import { Component, HostListener, OnInit, inject, signal, computed } from '@angular/core';
import { FormBuilder, Validators, ReactiveFormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { finalize } from 'rxjs/operators';
import {
  RoomControllerService,
  RoomStatusStatsResponse,
  RoomResponse,
  RoomRequest,
  RoomUpdateRequest
} from '../../../../core/api';
import { ToastService } from '../../../../shared/services/toast.service';

export const RoomType = {
  CLASSROOM: RoomResponse.TypeEnum.Classroom,
  COMPUTER_LAB: RoomResponse.TypeEnum.ComputerLab,
  WORKSHOP: RoomResponse.TypeEnum.Workshop,
  MEETING_ROOM: RoomResponse.TypeEnum.MeetingRoom
} as const;
export type RoomType = RoomResponse.TypeEnum;

export const RoomStatus = {
  DRAFT: RoomResponse.StatusEnum.Draft,
  ACTIVE: RoomResponse.StatusEnum.Active,
  MAINTENANCE: RoomResponse.StatusEnum.Maintenance,
  ARCHIVED: RoomResponse.StatusEnum.Archived
} as const;
export type RoomStatus = RoomResponse.StatusEnum;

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
    ROOM_ROOM_DELETED_SUCCESSFULLY: 'La salle a été supprimée avec succès.',
    ROOM_ROOM_ACTIVATED_SUCCESSFULLY: 'La salle a été activée avec succès.',
    ROOM_ROOM_PUT_IN_MAINTENANCE_SUCCESSFULLY: 'La salle a été mise en maintenance avec succès.',
    ROOM_PUT_IN_MAINTENANCE_SUCCESSFULLY: 'La salle a été mise en maintenance avec succès.',
    ROOM_ROOM_ARCHIVED_SUCCESSFULLY: 'La salle a été archivée avec succès.',
    ROOM_ARCHIVED_SUCCESSFULLY: 'La salle a été archivée avec succès.',
    ROOM_ACTIVATED_SUCCESSFULLY: 'La salle a été activée avec succès.',
    ROOM_DELETED_SUCCESSFULLY: 'La salle a été supprimée avec succès.',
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
    ROOM_ROOM_NOT_FOUND: 'Salle introuvable.',
    ROOM_CANNOT_MODIFY_ARCHIVED: 'Une salle archivée ne peut plus être modifiée.',
    ROOM_CANNOT_SET_MAINTENANCE_NON_ACTIVE: 'Seule une salle active peut être mise en maintenance.',
    ROOM_CANNOT_ARCHIVE_INVALID_STATUS: 'Seule une salle active ou en maintenance peut être archivée.',
    ROOM_CANNOT_DELETE_NON_DRAFT: "Seule une salle en cours d'aménagement peut être supprimée.",
    ROOM_ALREADY_ACTIVE: 'Cette salle est déjà active.',
    ROOM_CANNOT_ACTIVATE_ARCHIVED: 'Une salle archivée ne peut pas être réactivée.',
    ROOM_CODE_REQUIRED: 'Le code de la salle est obligatoire.',
    ROOM_CODE_TOO_LONG: 'Le code ne doit pas dépasser 50 caractères.',
    ROOM_NAME_REQUIRED: 'Le nom de la salle est obligatoire.',
    ROOM_NAME_TOO_LONG: 'Le nom ne doit pas dépasser 100 caractères.',
    ROOM_EMPLACEMENT_REQUIRED: "L'emplacement de la salle est obligatoire.",
    ROOM_EMPLACEMENT_TOO_LONG: "L'emplacement ne doit pas dépasser 255 caractères.",
    ROOM_CAPACITY_REQUIRED: 'La capacité est obligatoire.',
    ROOM_CAPACITY_MUST_BE_GREATER_THAN_ZERO: 'La capacité doit être supérieure à zéro.',
    ROOM_CAPACITY_EXCEEDS_MAXIMUM_LIMIT: 'La capacité ne peut pas dépasser 2000 places.',
    ROOM_TYPE_REQUIRED: 'Le type de salle est obligatoire.',
    DATA_INTEGRITY_VIOLATION: "Une contrainte d'unicité a été violée (code ou nom déjà existant)."
  };

  // --- MAIN STATE SIGNALS ---
  roomStats = signal<RoomStatusStatsResponse | null>(null);
  rooms = signal<RoomResponse[]>([]);
  isLoading = signal<boolean>(true);

  isModalOpen = signal<boolean>(false);
  isEditModalOpen = signal<boolean>(false);
  editingRoomId = signal<number | null>(null);
  isSubmitting = signal<boolean>(false);

  isDeleteModalOpen = signal<boolean>(false);
  roomToDelete = signal<RoomResponse | null>(null);
  isDeleting = signal<boolean>(false);

  isActivateModalOpen = signal<boolean>(false);
  roomToActivate = signal<RoomResponse | null>(null);
  isActivating = signal<boolean>(false);

  isMaintenanceModalOpen = signal<boolean>(false);
  roomToMaintenance = signal<RoomResponse | null>(null);
  isPuttingInMaintenance = signal<boolean>(false);

  isArchiveModalOpen = signal<boolean>(false);
  roomToArchive = signal<RoomResponse | null>(null);
  isArchiving = signal<boolean>(false);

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
    code: ['', [Validators.required, Validators.maxLength(50)]],
    name: ['', [Validators.required, Validators.maxLength(100)]],
    emplacement: ['', [Validators.required, Validators.maxLength(255)]],
    capacity: [30, [Validators.required, Validators.min(1), Validators.max(2000)]],
    type: [RoomType.CLASSROOM as RoomType, [Validators.required]]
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

  ngOnInit(): void {
    this.refreshDashboard();
  }

  refreshDashboard(): void {
    this.isLoading.set(true);
    forkJoin({
      stats: this.roomsService.getRoomStatusStats(),
      rooms: this.roomsService.getAllRooms()
    })
      .pipe(finalize(() => this.isLoading.set(false)))
      .subscribe({
        next: ({ stats, rooms }) => {
          if (stats?.data) {
            this.roomStats.set(stats.data);
          }
          if (Array.isArray(rooms?.data)) {
            this.rooms.set(rooms.data);
          } else if ((rooms?.data as any)?.content) {
            this.rooms.set((rooms.data as any).content);
          } else {
            this.rooms.set([]);
          }
        },
        error: (err) => {
          this.handleBackendError(err, 'Impossible de charger les données des salles.');
        }
      });
  }

  openActivateModal(room: RoomResponse): void {
    this.roomToActivate.set(room);
    this.isActivateModalOpen.set(true);
  }

  closeActivateModal(): void {
    this.isActivateModalOpen.set(false);
    this.roomToActivate.set(null);
  }

  confirmActivate(): void {
    const room = this.roomToActivate();
    if (!room?.id || this.isActivating()) return;

    this.isActivating.set(true);
    this.roomsService.activateRoom(room.id).subscribe({
      next: (res) => {
        this.isActivating.set(false);
        this.closeActivateModal();
        this.refreshDashboard();
        const msg = (res?.message && this.successMessages[res.message]) || 'La salle a été activée avec succès.';
        this.toastService.success(msg);
      },
      error: (err) => {
        this.isActivating.set(false);
        this.closeActivateModal();
        this.handleBackendError(err, "Impossible d'activer la salle.");
      }
    });
  }

  openMaintenanceModal(room: RoomResponse): void {
    this.roomToMaintenance.set(room);
    this.isMaintenanceModalOpen.set(true);
  }

  closeMaintenanceModal(): void {
    this.isMaintenanceModalOpen.set(false);
    this.roomToMaintenance.set(null);
  }

  confirmMaintenance(): void {
    const room = this.roomToMaintenance();
    if (!room?.id || this.isPuttingInMaintenance()) return;

    this.isPuttingInMaintenance.set(true);
    this.roomsService.putRoomInMaintenance(room.id).subscribe({
      next: (res) => {
        this.isPuttingInMaintenance.set(false);
        this.closeMaintenanceModal();
        this.refreshDashboard();
        const msg = (res?.message && this.successMessages[res.message]) || 'La salle a été mise en maintenance avec succès.';
        this.toastService.success(msg);
      },
      error: (err) => {
        this.isPuttingInMaintenance.set(false);
        this.closeMaintenanceModal();
        this.handleBackendError(err, 'Impossible de mettre la salle en maintenance.');
      }
    });
  }

  openArchiveModal(room: RoomResponse): void {
    this.roomToArchive.set(room);
    this.isArchiveModalOpen.set(true);
  }

  closeArchiveModal(): void {
    this.isArchiveModalOpen.set(false);
    this.roomToArchive.set(null);
  }

  confirmArchive(): void {
    const room = this.roomToArchive();
    if (!room?.id || this.isArchiving()) return;

    this.isArchiving.set(true);
    this.roomsService.archiveRoom(room.id).subscribe({
      next: (res) => {
        this.isArchiving.set(false);
        this.closeArchiveModal();
        this.refreshDashboard();
        const msg = (res?.message && this.successMessages[res.message]) || 'La salle a été archivée avec succès.';
        this.toastService.success(msg);
      },
      error: (err) => {
        this.isArchiving.set(false);
        this.closeArchiveModal();
        this.handleBackendError(err, "Impossible d'archiver la salle.");
      }
    });
  }

  openDeleteModal(room: RoomResponse): void {
    this.roomToDelete.set(room);
    this.isDeleteModalOpen.set(true);
  }

  closeDeleteModal(): void {
    this.isDeleteModalOpen.set(false);
    this.roomToDelete.set(null);
  }

  confirmDelete(): void {
    const room = this.roomToDelete();
    if (!room?.id || this.isDeleting()) return;

    this.isDeleting.set(true);
    this.roomsService.deleteRoom(room.id).subscribe({
      next: (res) => {
        this.isDeleting.set(false);
        this.closeDeleteModal();
        this.refreshDashboard();
        const msg = (res?.message && this.successMessages[res.message]) || 'La salle a été supprimée avec succès.';
        this.toastService.success(msg);
      },
      error: (err) => {
        this.isDeleting.set(false);
        this.closeDeleteModal();
        this.handleBackendError(err, 'Impossible de supprimer la salle.');
      }
    });
  }

  openModal(): void {
    this.roomForm.reset({
      code: '',
      name: '',
      emplacement: '',
      capacity: 30,
      type: RoomType.CLASSROOM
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
      type: formVal.type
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
    if (room.status === RoomStatus.ARCHIVED) return;
    this.editingRoomId.set(room.id ?? null);
    this.roomForm.patchValue({
      code: room.code ?? '',
      name: room.name ?? '',
      emplacement: room.emplacement ?? '',
      capacity: room.capacity ?? 30,
      type: room.type ?? RoomType.CLASSROOM
    });
    this.isEditModalOpen.set(true);
  }

  closeEditModal(): void {
    this.isEditModalOpen.set(false);
    this.editingRoomId.set(null);
  }

  @HostListener('document:keydown.escape')
  handleEscape(): void {
    if (this.isModalOpen()) {
      this.closeModal();
    } else if (this.isEditModalOpen()) {
      this.closeEditModal();
    } else if (this.isDeleteModalOpen()) {
      this.closeDeleteModal();
    } else if (this.isActivateModalOpen()) {
      this.closeActivateModal();
    } else if (this.isMaintenanceModalOpen()) {
      this.closeMaintenanceModal();
    } else if (this.isArchiveModalOpen()) {
      this.closeArchiveModal();
    }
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
      type: formVal.type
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
