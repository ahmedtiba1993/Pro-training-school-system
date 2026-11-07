import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import {
  LevelControllerService,
  LevelRequest,
  LevelResponse,
  ApiResponseListLevelResponse,
  ApiResponseLong
} from '../../../../../core/api';
import { ToastService } from '../../../../../shared/services/toast.service';

@Component({
  selector: 'app-level',
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './level.html',
  styleUrl: './level.css'
})
export class Level implements OnInit {
  private levelService = inject(LevelControllerService);
  private toastService = inject(ToastService);
  private fb = inject(FormBuilder);
  private destroyRef = inject(DestroyRef);

  levels = signal<LevelResponse[]>([]);
  isLoading = signal<boolean>(true);
  isModalOpen = signal<boolean>(false);
  isSubmitting = signal<boolean>(false);

  // --- Signals for the status confirmation modal ---
  isConfirmModalOpen = signal<boolean>(false);
  levelToToggle = signal<LevelResponse | null>(null);
  isToggling = signal<boolean>(false);

  editingLevelId = signal<number | null>(null);

  private accessLevelTranslations: Record<string, string> = {
    GRADE_9: '9ème Année de Base accomplie ou équivalant',
    SECONDARY_1: '1ère Année Secondaire accomplie ou équivalent',
    SECONDARY_2: '2ème Année Secondaire accomplie ou équivalent',
    SECONDARY_3: '3ème Année Secondaire accomplie ou équivalent',
    BACCALAUREATE: 'Baccalauréat accompli ou équivalent',
    BACHELORS_DEGREE: 'Licence ou équivalent',
    NONE: 'Accès libre (Sans condition)'
  };

  levelForm: FormGroup = this.fb.group({
    code: ['', [Validators.required, Validators.maxLength(10)]],
    label: ['', [Validators.required, Validators.maxLength(100)]],
    accessLevel: ['', [Validators.required]]
  });

  ngOnInit(): void {
    this.loadLevels();
  }

  loadLevels(): void {
    this.isLoading.set(true);
    this.levelService
      .getAllLevels()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response: ApiResponseListLevelResponse) => {
          if (response.success && response.data) {
            this.levels.set(response.data);
          } else {
            this.toastService.error(response.message || 'Erreur lors du chargement.');
          }
          this.isLoading.set(false);
        },
        error: () => {
          this.toastService.error('Erreur de connexion au serveur');
          this.isLoading.set(false);
        }
      });
  }

  // --- OPEN THE CONFIRMATION MODAL ---
  openToggleConfirmModal(level: LevelResponse): void {
    this.levelToToggle.set(level);
    this.isConfirmModalOpen.set(true);
  }

  // --- CLOSE THE CONFIRMATION MODAL ---
  closeConfirmModal(): void {
    this.isConfirmModalOpen.set(false);
    this.levelToToggle.set(null);
  }

  // --- CONFIRM AND CALL THE API ---
  confirmToggleLevelStatus(): void {
    const level = this.levelToToggle();
    if (!level || level.id == null) return;

    this.isToggling.set(true);
    const newStatus = !level.isActive;

    this.levelService
      .updateLevelStatus(level.id, newStatus)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (res: ApiResponseLong) => {
          if (res.success) {
            this.toastService.success(`Niveau ${newStatus ? 'activé' : 'désactivé'} avec succès`);
            this.levels.update(currentLevels =>
              currentLevels.map(l => (l.id === level.id ? { ...l, isActive: newStatus } : l))
            );
            this.closeConfirmModal();
          } else {
            this.toastService.error(res.message || 'Erreur lors du changement de statut');
          }
          this.isToggling.set(false);
        },
        error: () => {
          this.toastService.error('Erreur de connexion au serveur');
          this.isToggling.set(false);
        }
      });
  }

  openAddModal(): void {
    this.editingLevelId.set(null);
    this.levelForm.reset({ accessLevel: '' });
    this.levelForm.markAsUntouched();
    this.isModalOpen.set(true);
  }

  openEditModal(level: LevelResponse): void {
    this.editingLevelId.set(level.id ?? null);
    this.levelForm.patchValue({
      code: level.code,
      label: level.label,
      accessLevel: level.accessLevel || ''
    });
    this.levelForm.markAsUntouched();
    this.isModalOpen.set(true);
  }

  closeModal(): void {
    this.isModalOpen.set(false);
    this.editingLevelId.set(null);
  }

  private handleBackendErrors(
    payload: { message?: string; errors?: Array<{ message?: string }> } | null | undefined
  ): void {
    const errorMap: Record<string, string> = {
      SPECIALTY_LEVEL_CODE_ALREADY_EXISTS: 'Ce code existe déjà.',
      CODE_ALREADY_EXISTS: 'Ce code existe déjà.',
      SPECIALTY_LEVEL_LABEL_ALREADY_EXISTS: 'Ce nom existe déjà.',
      LABEL_ALREADY_EXISTS: 'Ce nom existe déjà.',
      SPECIALTY_LEVEL_CODE_LOCKED_TRAININGS_EXIST:
        'Impossible de modifier le code car des formations y sont déjà rattachées.',
      SPECIALTY_LEVEL_CODE_TOO_LONG: 'Le code ne doit pas dépasser 10 caractères.',
      SPECIALTY_LEVEL_LABEL_TOO_LONG: 'Le nom complet ne doit pas dépasser 100 caractères.',
      SPECIALTY_LEVEL_CODE_REQUIRED: 'Le code est obligatoire.',
      SPECIALTY_LEVEL_LABEL_REQUIRED: 'Le nom complet est obligatoire.',
      SPECIALTY_LEVEL_ACCESS_LEVEL_REQUIRED: "Le niveau d'accès est obligatoire."
    };

    if (payload?.errors && Array.isArray(payload.errors)) {
      payload.errors.forEach(err => {
        const key = err.message || '';
        const msg = errorMap[key] || key || 'Une erreur est survenue.';
        this.toastService.error(msg);
      });
    } else if (payload?.message && errorMap[payload.message]) {
      this.toastService.error(errorMap[payload.message]);
    } else {
      this.toastService.error(payload?.message || 'Erreur lors de la sauvegarde.');
    }
  }

  onSubmit(): void {
    if (this.levelForm.invalid) {
      this.levelForm.markAllAsTouched();
      return;
    }

    this.isSubmitting.set(true);
    const formValue = this.levelForm.value;
    const request: LevelRequest = {
      code: formValue.code,
      label: formValue.label,
      accessLevel: formValue.accessLevel
    };
    const currentId = this.editingLevelId();

    if (currentId !== null) {
      this.levelService
        .updateLevel(currentId, request)
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe({
          next: (res: ApiResponseLong) => {
            if (res.success) {
              const successMessages: Record<string, string> = {
                SPECIALTY_LEVEL_UPDATED: 'Niveau modifié avec succès',
                LEVEL_UPDATED_SUCCESSFULLY: 'Niveau modifié avec succès'
              };
              const toastMsg =
                (res.message && successMessages[res.message]) || 'Niveau modifié avec succès';
              this.toastService.success(toastMsg);
              this.closeModal();
              this.loadLevels();
            } else {
              this.handleBackendErrors(res);
            }
            this.isSubmitting.set(false);
          },
          error: (err: HttpErrorResponse) => {
            this.handleBackendErrors(err.error);
            this.isSubmitting.set(false);
          }
        });
    } else {
      this.levelService
        .createLevel(request)
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe({
          next: (res: ApiResponseLong) => {
            if (res.success) {
              const successMessages: Record<string, string> = {
                SPECIALTY_LEVEL_CREATED: 'Niveau ajouté avec succès',
                LEVEL_CREATED_SUCCESSFULLY: 'Niveau ajouté avec succès'
              };
              const toastMsg =
                (res.message && successMessages[res.message]) || 'Niveau ajouté avec succès';
              this.toastService.success(toastMsg);
              this.closeModal();
              this.loadLevels();
            } else {
              this.handleBackendErrors(res);
            }
            this.isSubmitting.set(false);
          },
          error: (err: HttpErrorResponse) => {
            this.handleBackendErrors(err.error);
            this.isSubmitting.set(false);
          }
        });
    }
  }

  getAccessLevelLabel(code: string | undefined): string {
    if (!code) return 'Non défini';
    return this.accessLevelTranslations[code] || code;
  }
}
