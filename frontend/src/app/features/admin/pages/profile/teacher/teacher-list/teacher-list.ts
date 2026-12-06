import { Component, inject, OnInit, signal } from '@angular/core';
import {
  FormBuilder,
  FormGroup,
  ReactiveFormsModule,
  Validators,
  FormControl
} from '@angular/forms';
import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';

import { TeacherControllerService } from '../../../../../../core/api/api/teacher-controller.service';
import { RefTeacherSpecialtyControllerService } from '../../../../../../core/api/api/ref-teacher-specialty-controller.service';
import { TeacherResponse } from '../../../../../../core/api/model/teacher-response';
import { RefTeacherSpecialtySimpleResponse } from '../../../../../../core/api/model/ref-teacher-specialty-simple-response';
import { TeacherRequest } from '../../../../../../core/api/model/teacher-request';
import { TeacherFiltreRequest } from '../../../../../../core/api/model/teacher-filtre-request';
import { PaginationComponent } from '../../../../../../shared/components/pagination/pagination';
import { ModalDialogComponent } from '../../../../../../shared/components/modal-dialog/modal-dialog';
import { ToastService } from '../../../../../../shared/services/toast.service';
import { InitialsPipe } from '../../../../../../shared/pipes/initials.pipe';
import {
  TeacherContractPipe,
  TeacherDegreePipe,
  TeacherStatusPipe
} from '../../../../../../shared/pipes/teacher-display.pipes';

@Component({
  selector: 'app-teacher-list',
  standalone: true,
  imports: [
    ReactiveFormsModule,
    DatePipe,
    PaginationComponent,
    ModalDialogComponent,
    InitialsPipe,
    TeacherStatusPipe,
    TeacherContractPipe,
    TeacherDegreePipe
  ],
  templateUrl: './teacher-list.html',
  styleUrls: ['./teacher-list.css']
})
export class TeacherList implements OnInit {
  private teacherService = inject(TeacherControllerService);
  private specialtyService = inject(RefTeacherSpecialtyControllerService);
  private fb = inject(FormBuilder);
  private readonly toastService = inject(ToastService);

  // === GLOBAL STATE ===
  teachers = signal<TeacherResponse[]>([]);
  specialties = signal<RefTeacherSpecialtySimpleResponse[]>([]);
  activeTeachersCount = signal<number>(0);

  // === PAGINATION & LOADING ===
  isLoading = signal<boolean>(false);
  isActiveCountLoading = signal<boolean>(true);
  currentPage = signal<number>(0);
  pageSize = signal<number>(5);
  totalElements = signal<number>(0);

  // === MODAL STATE ===
  isModalOpen = signal<boolean>(false);
  isSubmitting = signal<boolean>(false);
  errorMessage = signal<string | null>(null);
  statusErrorMessage = signal<string | null>(null);

  // Signal to distinguish Create (null) from Edit (teacher ID)
  editingTeacherId = signal<number | null>(null);
  selectedSpecialtyIds = signal<ReadonlySet<number>>(new Set());

  isDetailsModalOpen = signal<boolean>(false);
  isDetailsLoading = signal<boolean>(false);
  selectedTeacher = signal<TeacherResponse | null>(null);

  isStatusModalOpen = signal<boolean>(false);
  targetTeacherId = signal<number | null>(null);

  // === FORMS ===
  filterForm: FormGroup;
  createForm: FormGroup;
  statusControl: FormControl<TeacherResponse.StatusEnum | null>;

  constructor() {
    this.filterForm = this.fb.group({
      keyword: [''],
      specialtyId: [''],
      contractType: [''],
      status: ['']
    });

    this.createForm = this.fb.group({
      firstName: ['', Validators.required],
      lastName: ['', Validators.required],
      email: ['', [Validators.required, Validators.email]],
      phone: ['', Validators.required],
      cin: ['', Validators.required],
      gender: ['MALE', Validators.required],
      contractType: ['CDI', Validators.required],
      hireDate: ['', Validators.required],
      degree: ['ENGINEERING_DEGREE', Validators.required],
      specialtyIds: [[], Validators.required]
    });

    this.statusControl = this.fb.control<TeacherResponse.StatusEnum | null>(
      null,
      Validators.required
    );
  }

  ngOnInit(): void {
    this.loadSpecialties();
    this.loadActiveCount();
    this.loadTeachers();
  }

  // === SEARCH ACTIONS ===
  onSearch(): void {
    this.currentPage.set(0);
    this.loadTeachers();
  }

  // === API DATA LOADING ===
  loadSpecialties(): void {
    this.specialtyService.getAllTeacherSpecialtiesSimple().subscribe({
      next: res => this.specialties.set(res.data ?? []),
      error: () => this.toastService.error('Impossible de charger la liste des spécialités.')
    });
  }

  loadActiveCount(): void {
    this.isActiveCountLoading.set(true);
    this.teacherService.getActiveTeachersCount().subscribe({
      next: res => {
        this.activeTeachersCount.set(res.data ?? 0);
        this.isActiveCountLoading.set(false);
      },
      error: () => this.isActiveCountLoading.set(false)
    });
  }

  loadTeachers(): void {
    this.isLoading.set(true);
    const filters = this.filterForm.value;

    const filtreRequest: TeacherFiltreRequest = {
      keyword: filters.keyword || undefined,
      specialtyId: filters.specialtyId ? Number(filters.specialtyId) : undefined,
      contractType: filters.contractType || undefined,
      status: filters.status || undefined
    };

    this.teacherService
      .getAllTeachers(filtreRequest, this.currentPage(), this.pageSize())
      .subscribe({
        next: res => {
          const pageData = res.data;
          this.teachers.set(pageData?.content ?? []);
          this.totalElements.set(pageData?.totalElements ?? 0);
          this.isLoading.set(false);
        },
        error: () => {
          this.isLoading.set(false);
          this.toastService.error('Impossible de charger la liste des formateurs.');
        }
      });
  }

  onPageChange(newPage: number) {
    this.currentPage.set(newPage);
    this.loadTeachers();
  }

  // === MODAL MANAGEMENT (CREATE & EDIT) ===
  openModal(): void {
    this.errorMessage.set(null);
    this.editingTeacherId.set(null); // Create mode
    this.selectedSpecialtyIds.set(new Set());
    this.createForm.reset({
      gender: 'MALE',
      contractType: 'CDI',
      degree: 'ENGINEERING_DEGREE',
      specialtyIds: []
    });
    this.isModalOpen.set(true);
  }

  openEditModal(teacher: TeacherResponse): void {
    this.errorMessage.set(null);
    this.editingTeacherId.set(teacher.id!); // Edit mode

    // Format date for input type="date" (YYYY-MM-DD)
    let formattedDate = '';
    if (teacher.hireDate) {
      formattedDate = new Date(teacher.hireDate).toISOString().split('T')[0];
    }

    // Safely handle Set vs Array when extracting IDs
    let specIds: number[] = [];
    if (teacher.specialties) {
      if (Array.isArray(teacher.specialties)) {
        specIds = teacher.specialties.map(s => s.id!);
      } else {
        specIds = Array.from(teacher.specialties).map(s => s.id!);
      }
    }

    this.selectedSpecialtyIds.set(new Set(specIds));
    this.createForm.patchValue({
      firstName: teacher.firstName,
      lastName: teacher.lastName,
      email: teacher.email,
      phone: teacher.phone,
      cin: teacher.cin,
      gender: teacher.gender,
      contractType: teacher.contractType,
      hireDate: formattedDate,
      degree: teacher.degree,
      specialtyIds: specIds
    });

    this.isModalOpen.set(true);
  }

  closeModal(): void {
    this.errorMessage.set(null);
    this.isModalOpen.set(false);
    this.editingTeacherId.set(null);
    this.selectedSpecialtyIds.set(new Set());
  }

  private handleBackendError(err: HttpErrorResponse): void {
    this.isSubmitting.set(false);
    const backendMessage = (err.error as { message?: string } | null)?.message;

    switch (backendMessage) {
      case 'EMAIL_ALREADY_EXISTS':
        this.errorMessage.set('Cette adresse e-mail est déjà utilisée.');
        break;
      case 'CIN_ALREADY_EXISTS':
        this.errorMessage.set('Ce numéro de CIN / Passeport existe déjà dans le système.');
        break;
      case 'PHONE_NUMBER_ALREADY_EXISTS':
        this.errorMessage.set('Ce numéro de téléphone est déjà associé à un autre formateur.');
        break;
      case 'PROFILES_TEACHER_EMAIL_REQUIRED_WHEN_ACCOUNT_EXISTS':
        this.errorMessage.set(
          "L'adresse e-mail est obligatoire car ce formateur dispose déjà d'un compte."
        );
        break;
      case 'USER_USERNAME_ALREADY_EXISTS':
        this.errorMessage.set('Un compte utilisateur utilise déjà cette adresse e-mail.');
        break;
      case 'ONE_OR_MORE_SPECIALTIES_NOT_FOUND':
        this.errorMessage.set('Une ou plusieurs spécialités sélectionnées sont introuvables.');
        break;
      default:
        this.errorMessage.set(
          'Une erreur inattendue est survenue. Veuillez vérifier les informations saisies.'
        );
        break;
    }
  }

  // Handle teacher creation and update
  submitTeacher(): void {
    if (this.createForm.invalid) return;

    this.isSubmitting.set(true);
    this.errorMessage.set(null);

    const request: TeacherRequest = this.createForm.value;
    const currentId = this.editingTeacherId();

    if (currentId) {
      // Edit mode
      this.teacherService.updateTeacher(currentId, request).subscribe({
        next: () => {
          this.isSubmitting.set(false);
          this.closeModal();
          this.loadTeachers();
        },
        error: err => this.handleBackendError(err)
      });
    } else {
      // Create mode
      this.teacherService.createTeacher(request).subscribe({
        next: () => {
          this.isSubmitting.set(false);
          this.closeModal();
          this.loadTeachers();
          this.loadActiveCount();
        },
        error: err => this.handleBackendError(err)
      });
    }
  }

  toggleSpecialty(id: number, event: Event): void {
    const isChecked = (event.target as HTMLInputElement).checked;
    const nextSet = new Set(this.selectedSpecialtyIds());
    if (isChecked) {
      nextSet.add(id);
    } else {
      nextSet.delete(id);
    }
    this.selectedSpecialtyIds.set(nextSet);
    this.createForm.patchValue({ specialtyIds: Array.from(nextSet) });
  }

  // === DETAILS MODAL MANAGEMENT ===
  openDetailsModal(id: number): void {
    this.isDetailsModalOpen.set(true);
    this.isDetailsLoading.set(true);

    this.teacherService.getTeacherById(id).subscribe({
      next: res => {
        this.selectedTeacher.set(res.data ?? null);
        this.isDetailsLoading.set(false);
      },
      error: () => {
        this.isDetailsLoading.set(false);
        this.closeDetailsModal();
        this.toastService.error('Impossible de charger les détails du formateur.');
      }
    });
  }

  closeDetailsModal(): void {
    this.isDetailsModalOpen.set(false);
    this.selectedTeacher.set(null);
  }

  // === STATUS MODAL MANAGEMENT ===
  openStatusModal(teacher: TeacherResponse): void {
    this.statusErrorMessage.set(null);
    this.targetTeacherId.set(teacher.id!);
    this.statusControl.setValue(teacher.status ?? null);
    this.isStatusModalOpen.set(true);
  }

  closeStatusModal(): void {
    this.statusErrorMessage.set(null);
    this.isStatusModalOpen.set(false);
    this.targetTeacherId.set(null);
  }

  private mapStatusError(err: HttpErrorResponse): string {
    const backendMessage = (err.error as { message?: string } | null)?.message;

    switch (backendMessage) {
      case 'PROFILES_TEACHER_EMAIL_REQUIRED_FOR_ACTIVATION':
      case 'EMAIL_REQUIRED_FOR_ACTIVATION':
        return 'Une adresse e-mail est requise pour activer ce formateur et créer son compte.';
      case 'PROFILES_TEACHER_INVALID_STATUS_TRANSITION':
        return "Cette transition de statut n'est pas autorisée pour ce formateur.";
      case 'USER_USERNAME_ALREADY_EXISTS':
        return 'Un compte utilisateur existe déjà avec cette adresse e-mail.';
      case 'USER_PERSON_ROLE_ALREADY_EXISTS':
        return 'Un compte formateur existe déjà pour cette personne.';
      case 'TEACHER_NOT_FOUND':
        return 'Formateur introuvable.';
      case 'USER_INVALID_STATUS_FOR_SUSPENSION':
        return 'Impossible de suspendre ce compte dans son état actuel.';
      case 'USER_ALREADY_SUSPENDED':
        return 'Ce compte est déjà suspendu.';
      case 'USER_ALREADY_ARCHIVED':
        return 'Ce compte est déjà archivé.';
      default:
        return 'Impossible de mettre à jour le statut du formateur.';
    }
  }

  submitStatus(): void {
    const selectedStatus = this.statusControl.value;
    if (this.statusControl.invalid || !this.targetTeacherId() || !selectedStatus) return;

    this.isSubmitting.set(true);
    this.statusErrorMessage.set(null);

    this.teacherService
      .updateTeacherStatus(this.targetTeacherId()!, selectedStatus)
      .subscribe({
        next: () => {
          this.isSubmitting.set(false);
          this.closeStatusModal();
          this.toastService.success('Statut du formateur mis à jour avec succès.');
          this.loadTeachers();
          this.loadActiveCount();
        },
        error: err => {
          this.isSubmitting.set(false);
          const message = this.mapStatusError(err);
          this.statusErrorMessage.set(message);
          this.toastService.error(message);
        }
      });
  }
}
