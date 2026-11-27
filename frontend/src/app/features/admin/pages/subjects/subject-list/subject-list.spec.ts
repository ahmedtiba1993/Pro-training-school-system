import {ComponentFixture, TestBed} from '@angular/core/testing';
import {describe, it, expect, beforeEach, afterEach, vi} from 'vitest';
import {of, throwError} from 'rxjs';
import {HttpErrorResponse} from '@angular/common/http';

import {SubjectList} from './subject-list';
import {SubjectControllerService} from '../../../../../core/api/api/subject-controller.service';
import {LevelControllerService} from '../../../../../core/api/api/level-controller.service';
import {TrainingControllerService} from '../../../../../core/api/api/training-controller.service';
import {SubjectResponse} from '../../../../../core/api/model/subject-response';
import {ToastService} from '../../../../../shared/services/toast.service';

describe('SubjectList', () => {
  let component: SubjectList;
  let fixture: ComponentFixture<SubjectList>;
  let mockSubjectService: Partial<SubjectControllerService>;
  let mockLevelService: Partial<LevelControllerService>;
  let mockTrainingService: Partial<TrainingControllerService>;
  let mockToastService: Partial<ToastService>;

  const mockSubject: SubjectResponse = {
    id: 42,
    code: 'INFO_ALGO',
    name: 'Algorithmique',
    trainingId: 10,
    trainingLabel: 'L1 Génie Logiciel',
    defaultCoefficient: 2,
    theoryHours: 2,
    practicalHours: 2,
    totalHours: 4,
    status: 'DRAFT'
  };

  beforeEach(async () => {
    mockSubjectService = {
      getAllSubjects: vi.fn().mockReturnValue(
        of({
          success: true,
          data: {
            content: [mockSubject],
            pageNumber: 0,
            pageSize: 12,
            totalElements: 1,
            totalPages: 1,
            isLast: true
          }
        })
      ),
      createSubject: vi.fn().mockReturnValue(of({success: true, data: 101})),
      updateSubject: vi.fn().mockReturnValue(of({success: true, data: 42})),
      changeSubjectStatus: vi.fn().mockReturnValue(of({success: true})),
      deleteSubject: vi.fn().mockReturnValue(of({success: true})),
      uploadSubjectPdf: vi.fn().mockReturnValue(of({success: true, data: 42}))
    };

    mockLevelService = {
      getActiveLevels: vi.fn().mockReturnValue(of({success: true, data: [{id: 1, code: 'L1'}]}))
    };

    mockTrainingService = {
      getOngoingTrainingsByLevel: vi.fn().mockReturnValue(
        of({success: true, data: [{id: 10, specialtyLabel: 'Génie Logiciel', status: 'ACTIVE'}]})
      ),
      getDraftAndActiveTrainingsByLevel: vi.fn().mockReturnValue(
        of({success: true, data: [{id: 10, specialtyLabel: 'Génie Logiciel', status: 'ACTIVE'}]})
      )
    };

    mockToastService = {
      success: vi.fn(),
      error: vi.fn(),
      info: vi.fn(),
      warning: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [SubjectList],
      providers: [
        {provide: SubjectControllerService, useValue: mockSubjectService},
        {provide: LevelControllerService, useValue: mockLevelService},
        {provide: TrainingControllerService, useValue: mockTrainingService},
        {provide: ToastService, useValue: mockToastService}
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(SubjectList);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.restoreAllMocks();
  });

  function fillRequiredBaseFieldsForCreate(): void {
    component.openCreateModal();
    component.subjectForm.controls.name.setValue('Architecture Logicielle');
    component.subjectForm.controls.code.setValue('INFO_ARCH');
    component.subjectForm.controls.levelId.setValue(1);
    component.subjectForm.controls.trainingId.setValue(10);
    component.subjectForm.controls.defaultCoefficient.setValue(2);
  }

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('devrait autoriser la création d une matière 100% théorique (theoryHours > 0, practicalHours = 0)', () => {
    fillRequiredBaseFieldsForCreate();
    component.subjectForm.controls.theoryHours.setValue(4);
    component.subjectForm.controls.practicalHours.setValue(0);
    fixture.detectChanges();

    expect(component.subjectForm.valid).toBe(true);
    expect(component.subjectForm.hasError('totalHoursInvalid')).toBe(false);

    const submitButton = fixture.nativeElement.querySelector(
      'button[type="submit"]'
    ) as HTMLButtonElement;
    expect(submitButton.disabled).toBe(false);

    component.onSubmitModal();

    expect(mockSubjectService.createSubject).toHaveBeenCalledWith(
      expect.objectContaining({
        code: 'INFO_ARCH',
        name: 'Architecture Logicielle',
        trainingId: 10,
        defaultCoefficient: 2,
        theoryHours: 4,
        practicalHours: 0
      })
    );
  });

  it('devrait autoriser la création d une matière 100% pratique (theoryHours = 0, practicalHours > 0)', () => {
    fillRequiredBaseFieldsForCreate();
    component.subjectForm.controls.theoryHours.setValue(0);
    component.subjectForm.controls.practicalHours.setValue(3);
    fixture.detectChanges();

    expect(component.subjectForm.valid).toBe(true);
    expect(component.subjectForm.hasError('totalHoursInvalid')).toBe(false);

    component.onSubmitModal();

    expect(mockSubjectService.createSubject).toHaveBeenCalledWith(
      expect.objectContaining({
        theoryHours: 0,
        practicalHours: 3
      })
    );
  });

  it('devrait autoriser la modification d une matière avec 0h de TP', () => {
    component.openEditModal(mockSubject);
    component.subjectForm.controls.theoryHours.setValue(3);
    component.subjectForm.controls.practicalHours.setValue(0);
    fixture.detectChanges();

    expect(component.subjectForm.valid).toBe(true);

    component.onSubmitModal();

    expect(mockSubjectService.updateSubject).toHaveBeenCalledWith(
      42,
      expect.objectContaining({
        name: 'Algorithmique',
        defaultCoefficient: 2,
        theoryHours: 3,
        practicalHours: 0
      })
    );
    const updatePayload = (mockSubjectService.updateSubject as ReturnType<typeof vi.fn>).mock
      .calls[0][1] as Record<string, unknown>;
    expect(updatePayload).not.toHaveProperty('code');
    expect(updatePayload).not.toHaveProperty('trainingId');
  });

  it('devrait bloquer 0h + 0h et afficher le message d erreur uniquement après interaction', () => {
    fillRequiredBaseFieldsForCreate();
    component.subjectForm.controls.theoryHours.setValue(0);
    component.subjectForm.controls.practicalHours.setValue(0);
    fixture.detectChanges();

    expect(component.subjectForm.invalid).toBe(true);
    expect(component.subjectForm.hasError('totalHoursInvalid')).toBe(true);
    expect(component.shouldShowTotalHoursError()).toBe(false);
    expect(fixture.nativeElement.querySelector('#hours-total-error')).toBeNull();

    const theoryInput = fixture.nativeElement.querySelector(
      '#subjectTheoryHours'
    ) as HTMLInputElement;
    expect(theoryInput.getAttribute('aria-invalid')).toBe('false');

    component.subjectForm.controls.theoryHours.markAsTouched();
    fixture.detectChanges();

    expect(component.shouldShowTotalHoursError()).toBe(true);
    expect(theoryInput.getAttribute('aria-invalid')).toBe('true');
    expect(theoryInput.getAttribute('aria-describedby')).toContain('hours-total-error');

    const errorEl = fixture.nativeElement.querySelector('#hours-total-error') as HTMLElement;
    expect(errorEl).not.toBeNull();
    expect(errorEl.textContent).toContain('supérieur à 0 h');

    const submitButton = fixture.nativeElement.querySelector(
      'button[type="submit"]'
    ) as HTMLButtonElement;
    expect(submitButton.disabled).toBe(true);

    component.onSubmitModal();
    expect(mockSubjectService.createSubject).not.toHaveBeenCalled();
  });

  it('devrait rejeter une valeur négative via Validators.min(0) sans erreur croisée superflue', () => {
    fillRequiredBaseFieldsForCreate();
    component.subjectForm.controls.theoryHours.setValue(-1);
    component.subjectForm.controls.practicalHours.setValue(0);
    component.subjectForm.controls.theoryHours.markAsTouched();
    fixture.detectChanges();

    expect(component.subjectForm.controls.theoryHours.hasError('min')).toBe(true);
    expect(component.subjectForm.hasError('totalHoursInvalid')).toBe(false);

    const fieldError = fixture.nativeElement.querySelector('#theory-hours-error') as HTMLElement;
    expect(fieldError).not.toBeNull();
    expect(fixture.nativeElement.querySelector('#hours-total-error')).toBeNull();
  });

  it('devrait afficher un message explicite si le backend renvoie SUBJECT_TOTAL_HOURS_MUST_BE_GREATER_THAN_ZERO', () => {
    fillRequiredBaseFieldsForCreate();
    component.subjectForm.controls.theoryHours.setValue(2);
    component.subjectForm.controls.practicalHours.setValue(0);

    mockSubjectService.createSubject = vi.fn().mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: {message: 'SUBJECT_TOTAL_HOURS_MUST_BE_GREATER_THAN_ZERO'}
          })
      )
    );

    component.onSubmitModal();

    expect(component.modalErrorMessage()).toBe(
      'Le volume horaire total (Cours + TD/TP) doit être supérieur à 0 heure.'
    );

    mockSubjectService.createSubject = vi.fn().mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 400,
            error: {
              message: 'Validation failed',
              errors: [
                {
                  field: 'totalHoursValid',
                  message: 'SUBJECT_TOTAL_HOURS_MUST_BE_GREATER_THAN_ZERO'
                }
              ]
            }
          })
      )
    );

    component.onSubmitModal();

    expect(component.modalErrorMessage()).toBe(
      'Le volume horaire total (Cours + TD/TP) doit être supérieur à 0 heure.'
    );
  });

  it('devrait charger la première page paginée et mettre à jour totalCount via totalElements', () => {
    expect(mockSubjectService.getAllSubjects).toHaveBeenCalledWith(
      {page: 0, size: 12},
      undefined,
      undefined,
      undefined
    );
    expect(component.subjects()).toEqual([mockSubject]);
    expect(component.totalCount()).toBe(1);
    expect(component.totalPages()).toBe(1);
    expect(fixture.nativeElement.querySelector('app-pagination')).not.toBeNull();
  });

  it('devrait charger la page demandée lors du changement de page', () => {
    component.onPageChange(1);

    expect(component.currentPage()).toBe(1);
    expect(mockSubjectService.getAllSubjects).toHaveBeenLastCalledWith(
      {page: 1, size: 12},
      undefined,
      undefined,
      undefined
    );
  });

  it('devrait réinitialiser la page et filtrer côté serveur par niveau et spécialité', () => {
    component.currentPage.set(2);

    component.onFilterLevelChange({target: {value: '1'}} as unknown as Event);

    expect(component.currentPage()).toBe(0);
    expect(mockSubjectService.getAllSubjects).toHaveBeenLastCalledWith(
      {page: 0, size: 12},
      undefined,
      1,
      undefined
    );

    component.currentPage.set(1);
    component.onFilterSpecialtyChange({target: {value: '10'}} as unknown as Event);

    expect(component.currentPage()).toBe(0);
    expect(mockSubjectService.getAllSubjects).toHaveBeenLastCalledWith(
      {page: 0, size: 12},
      undefined,
      1,
      10
    );
  });

  it('devrait appliquer un debounce sur la recherche et interroger le backend sur la page 0', () => {
    vi.useFakeTimers();
    component.currentPage.set(1);

    component.onSearchChange({target: {value: '  Algo  '}} as unknown as Event);
    vi.advanceTimersByTime(299);
    expect(mockSubjectService.getAllSubjects).toHaveBeenCalledTimes(1);

    vi.advanceTimersByTime(1);
    expect(component.currentPage()).toBe(0);
    expect(mockSubjectService.getAllSubjects).toHaveBeenLastCalledWith(
      {page: 0, size: 12},
      'Algo',
      undefined,
      undefined
    );
  });

  it('devrait préserver la description existante lors de la modification sans la réinitialiser à vide', () => {
    const subjectWithDescription: SubjectResponse = {
      ...mockSubject,
      description: 'Introduction aux algorithmes et structures de données'
    };

    component.openEditModal(subjectWithDescription);
    fixture.detectChanges();

    const descriptionInput = fixture.nativeElement.querySelector(
      '#subjectDescription'
    ) as HTMLTextAreaElement;
    expect(descriptionInput).not.toBeNull();
    expect(descriptionInput.value).toBe('Introduction aux algorithmes et structures de données');

    component.subjectForm.controls.theoryHours.setValue(3);
    component.onSubmitModal();

    expect(mockSubjectService.updateSubject).toHaveBeenCalledWith(
      42,
      expect.objectContaining({
        theoryHours: 3,
        description: 'Introduction aux algorithmes et structures de données'
      })
    );
  });

  it('devrait transmettre la description saisie en création et modifiée en édition', () => {
    fillRequiredBaseFieldsForCreate();
    component.subjectForm.controls.theoryHours.setValue(2);
    component.subjectForm.controls.description.setValue('  Cours fondamental  ');

    component.onSubmitModal();

    expect(mockSubjectService.createSubject).toHaveBeenCalledWith(
      expect.objectContaining({
        code: 'INFO_ARCH',
        description: 'Cours fondamental'
      })
    );

    component.openEditModal({...mockSubject, description: 'Ancienne description'});
    component.subjectForm.controls.description.setValue('  Description mise à jour  ');

    component.onSubmitModal();

    expect(mockSubjectService.updateSubject).toHaveBeenCalledWith(
      42,
      expect.objectContaining({
        description: 'Description mise à jour'
      })
    );
  });

  it('devrait afficher uniquement les actions autorisées selon le statut (DRAFT, ACTIVE, ARCHIVED)', () => {
    // DRAFT: Activate, Add PDF, Edit, Delete draft visible; Archive hidden
    expect(fixture.nativeElement.querySelector('button[title="Activer la matière"]')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('button[title="Ajouter un PDF"]')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('button[title="Modifier la matière"]')).not.toBeNull();
    const draftDeleteBtn = fixture.nativeElement.querySelector(
      'button[title="Supprimer le brouillon"]'
    ) as HTMLButtonElement | null;
    expect(draftDeleteBtn).not.toBeNull();
    expect(draftDeleteBtn?.getAttribute('type')).toBe('button');
    expect(draftDeleteBtn?.getAttribute('aria-label')).toBe(
      'Supprimer le brouillon : Algorithmique'
    );
    expect(fixture.nativeElement.querySelector('button[title="Archiver la matière"]')).toBeNull();

    // ACTIVE: Archive, Upload PDF, Edit visible; Activate and Delete hidden
    component.subjects.set([{...mockSubject, status: 'ACTIVE', pdfFilePath: 'subjects/INFO_ALGO.pdf'}]);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('button[title="Archiver la matière"]')).not.toBeNull();
    expect(
      fixture.nativeElement.querySelector('button[title="Mettre à jour le fichier PDF"]')
    ).not.toBeNull();
    expect(fixture.nativeElement.querySelector('button[title="Modifier la matière"]')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('button[title="Activer la matière"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('button[title="Supprimer le brouillon"]')).toBeNull();

    // ARCHIVED: all mutations hidden, only PDF viewing remains available
    component.subjects.set([
      {...mockSubject, status: 'ARCHIVED', pdfFilePath: 'subjects/INFO_ALGO.pdf'}
    ]);
    fixture.detectChanges();

    expect(
      fixture.nativeElement.querySelector('button[title="Consulter le programme (PDF)"]')
    ).not.toBeNull();
    expect(fixture.nativeElement.querySelector('button[title="Activer la matière"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('button[title="Archiver la matière"]')).toBeNull();
    expect(
      fixture.nativeElement.querySelector('button[title="Mettre à jour le fichier PDF"]')
    ).toBeNull();
    expect(fixture.nativeElement.querySelector('button[title="Ajouter un PDF"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('button[title="Modifier la matière"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('button[title="Supprimer le brouillon"]')).toBeNull();
  });

  it('devrait bloquer l ouverture de la modale d édition sur une matière ARCHIVED et afficher les erreurs métier de statut', () => {
    component.openEditModal({...mockSubject, status: 'ARCHIVED'});
    expect(component.isModalOpen()).toBe(false);
    expect(mockToastService.error).toHaveBeenCalledWith(
      'Une matière archivée ne peut pas être modifiée.'
    );

    mockSubjectService.changeSubjectStatus = vi.fn().mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: {message: 'SUBJECT_ARCHIVED_STATUS_IMMUTABLE'}
          })
      )
    );

    component.promptStatusChange(42, 'ACTIVE');
    component.confirmStatusChange();

    expect(mockToastService.error).toHaveBeenCalledWith(
      'Une matière archivée ne peut plus changer de statut.'
    );
  });

  it('devrait révoquer l Object URL après ouverture du PDF dans un nouvel onglet', () => {
    vi.useFakeTimers();
    const pdfBlob = new Blob(['%PDF-1.4'], {type: 'application/pdf'});
    const fakeTab = {opener: window} as unknown as Window;

    mockSubjectService.getSubjectPdf = vi.fn().mockReturnValue(of(pdfBlob));
    const createSpy = vi.spyOn(window.URL, 'createObjectURL').mockReturnValue('blob:subject-42');
    const revokeSpy = vi.spyOn(window.URL, 'revokeObjectURL').mockImplementation(() => {});
    const openSpy = vi.spyOn(window, 'open').mockReturnValue(fakeTab);

    component.downloadPdf(42);

    expect(createSpy).toHaveBeenCalledWith(pdfBlob);
    expect(openSpy).toHaveBeenCalledWith('blob:subject-42', '_blank');
    expect(fakeTab.opener).toBeNull();
    expect(revokeSpy).not.toHaveBeenCalled();

    vi.advanceTimersByTime(10_000);

    expect(revokeSpy).toHaveBeenCalledTimes(1);
    expect(revokeSpy).toHaveBeenCalledWith('blob:subject-42');
  });

  it('devrait basculer sur un téléchargement et révoquer immédiatement si window.open est bloqué', () => {
    const pdfBlob = new Blob(['%PDF-1.4'], {type: 'application/pdf'});
    mockSubjectService.getSubjectPdf = vi.fn().mockReturnValue(of(pdfBlob));

    vi.spyOn(window.URL, 'createObjectURL').mockReturnValue('blob:blocked-42');
    const revokeSpy = vi.spyOn(window.URL, 'revokeObjectURL').mockImplementation(() => {});
    vi.spyOn(window, 'open').mockReturnValue(null);

    const clickSpy = vi.fn();
    const fakeLink = {href: '', download: '', click: clickSpy} as unknown as HTMLAnchorElement;
    const origCreateElement = document.createElement.bind(document);
    vi.spyOn(document, 'createElement').mockImplementation((tagName: string) =>
      tagName === 'a' ? fakeLink : origCreateElement(tagName)
    );
    vi.spyOn(document.body, 'appendChild').mockImplementation(() => fakeLink);
    vi.spyOn(document.body, 'removeChild').mockImplementation(() => fakeLink);

    component.downloadPdf(42);

    expect(fakeLink.href).toBe('blob:blocked-42');
    expect(fakeLink.download).toBe('programme_matiere_42.pdf');
    expect(clickSpy).toHaveBeenCalledTimes(1);
    expect(revokeSpy).toHaveBeenCalledTimes(1);
    expect(revokeSpy).toHaveBeenCalledWith('blob:blocked-42');
  });

  it('devrait révoquer les Object URLs en attente lors de la destruction du composant', () => {
    vi.useFakeTimers();
    const pdfBlob = new Blob(['%PDF-1.4'], {type: 'application/pdf'});
    mockSubjectService.getSubjectPdf = vi.fn().mockReturnValue(of(pdfBlob));

    vi.spyOn(window.URL, 'createObjectURL').mockReturnValue('blob:destroy-42');
    const revokeSpy = vi.spyOn(window.URL, 'revokeObjectURL').mockImplementation(() => {});
    vi.spyOn(window, 'open').mockReturnValue({opener: window} as unknown as Window);

    component.downloadPdf(42);
    expect(revokeSpy).not.toHaveBeenCalled();

    fixture.destroy();

    expect(revokeSpy).toHaveBeenCalledTimes(1);
    expect(revokeSpy).toHaveBeenCalledWith('blob:destroy-42');

    vi.advanceTimersByTime(10_000);
    expect(revokeSpy).toHaveBeenCalledTimes(1);
  });

  it('devrait exposer les actions sur mobile et au focus clavier avec des libellés ARIA contextualisés', () => {
    // Actions bar visible on mobile and revealed on keyboard focus-within / hover
    const actionsBar = fixture.nativeElement.querySelector('.subject-card-actions') as HTMLElement;
    expect(actionsBar).not.toBeNull();
    expect(actionsBar.classList.contains('opacity-100')).toBe(true);
    expect(actionsBar.classList.contains('md:opacity-0')).toBe(true);
    expect(actionsBar.classList.contains('md:group-hover:opacity-100')).toBe(true);
    expect(actionsBar.classList.contains('md:group-focus-within:opacity-100')).toBe(true);

    // DRAFT with PDF: View PDF, Upload PDF, Activate, Edit
    component.subjects.set([{...mockSubject, status: 'DRAFT', pdfFilePath: 'subjects/INFO_ALGO.pdf'}]);
    fixture.detectChanges();

    const expectedButtons = [
      {title: 'Consulter le programme (PDF)', ariaLabel: 'Consulter le programme (PDF) : Algorithmique'},
      {title: 'Mettre à jour le fichier PDF', ariaLabel: 'Mettre à jour le fichier PDF : Algorithmique'},
      {title: 'Activer la matière', ariaLabel: 'Activer la matière : Algorithmique'},
      {title: 'Modifier la matière', ariaLabel: 'Modifier la matière : Algorithmique'}
    ];

    for (const expected of expectedButtons) {
      const btn = fixture.nativeElement.querySelector(
        `button[title="${expected.title}"]`
      ) as HTMLButtonElement | null;
      expect(btn).not.toBeNull();
      expect(btn?.getAttribute('type')).toBe('button');
      expect(btn?.getAttribute('aria-label')).toBe(expected.ariaLabel);
      expect(btn?.classList.contains('focus-visible:outline-2')).toBe(true);
      expect(btn?.querySelector('svg')?.getAttribute('aria-hidden')).toBe('true');
    }

    // ACTIVE without PDF: Upload PDF ("Ajouter un PDF") and Archive
    component.subjects.set([{...mockSubject, status: 'ACTIVE', pdfFilePath: undefined}]);
    fixture.detectChanges();

    const archiveBtn = fixture.nativeElement.querySelector(
      'button[title="Archiver la matière"]'
    ) as HTMLButtonElement | null;
    expect(archiveBtn?.getAttribute('type')).toBe('button');
    expect(archiveBtn?.getAttribute('aria-label')).toBe('Archiver la matière : Algorithmique');

    const addPdfBtn = fixture.nativeElement.querySelector(
      'button[title="Ajouter un PDF"]'
    ) as HTMLButtonElement | null;
    expect(addPdfBtn?.getAttribute('aria-label')).toBe('Ajouter un PDF : Algorithmique');

    // Modal close button accessibility
    component.openCreateModal();
    fixture.detectChanges();

    const closeBtn = fixture.nativeElement.querySelector(
      'button[aria-label="Fermer la modale"]'
    ) as HTMLButtonElement | null;
    expect(closeBtn).not.toBeNull();
    expect(closeBtn?.getAttribute('type')).toBe('button');
    expect(closeBtn?.getAttribute('title')).toBe('Fermer');
    expect(closeBtn?.querySelector('svg')?.getAttribute('aria-hidden')).toBe('true');
  });

  it('devrait appliquer les classes de confirmation sans CommonModule et gérer res.data absent', () => {
    component.promptStatusChange(42, 'ACTIVE');
    fixture.detectChanges();

    const activeHighlight = fixture.nativeElement.querySelector('strong') as HTMLElement;
    expect(activeHighlight.classList.contains('text-emerald-600')).toBe(true);
    expect(activeHighlight.classList.contains('text-amber-600')).toBe(false);

    const activeConfirmBtn = Array.from(
      fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>
    ).find(btn => btn.textContent?.includes('Confirmer'));
    expect(activeConfirmBtn?.classList.contains('bg-emerald-600')).toBe(true);

    component.promptStatusChange(42, 'ARCHIVED');
    fixture.detectChanges();

    expect(activeHighlight.classList.contains('text-amber-600')).toBe(true);
    expect(activeConfirmBtn?.classList.contains('bg-amber-500')).toBe(true);

    mockLevelService.getActiveLevels = vi.fn().mockReturnValue(of({success: true, data: undefined}));
    mockTrainingService.getOngoingTrainingsByLevel = vi
      .fn()
      .mockReturnValue(of({success: true, data: undefined}));

    component.ngOnInit();
    component.onFilterLevelChange({target: {value: '1'}} as unknown as Event);

    expect(component.levels()).toEqual([]);
    expect(component.filterTrainings()).toEqual([]);
  });

  it('devrait valider le code matière (non vide, 2-50 caractères, A-Z/0-9/_/-) et afficher les erreurs après interaction', () => {
    fillRequiredBaseFieldsForCreate();
    component.subjectForm.controls.theoryHours.setValue(2);
    component.subjectForm.controls.code.setValue('');
    fixture.detectChanges();

    const codeInput = fixture.nativeElement.querySelector('#subjectCode') as HTMLInputElement;
    expect(codeInput).not.toBeNull();
    expect(codeInput.getAttribute('aria-invalid')).toBe('false');
    expect(codeInput.getAttribute('aria-describedby')).toBe('subject-code-hint');
    expect(fixture.nativeElement.querySelector('#subject-code-error')).toBeNull();

    // Whitespace only -> required error after interaction
    component.subjectForm.controls.code.setValue('   ');
    component.subjectForm.controls.code.markAsTouched();
    fixture.detectChanges();

    expect(component.subjectForm.controls.code.hasError('required')).toBe(true);
    expect(codeInput.getAttribute('aria-invalid')).toBe('true');
    expect(codeInput.getAttribute('aria-describedby')).toBe('subject-code-hint subject-code-error');
    expect(fixture.nativeElement.querySelector('#subject-code-error')?.textContent).toContain(
      'Le code de la matière est requis.'
    );

    // Too short (< 2 characters after trim)
    component.subjectForm.controls.code.setValue(' a ');
    fixture.detectChanges();
    expect(component.subjectForm.controls.code.hasError('minlength')).toBe(true);
    expect(fixture.nativeElement.querySelector('#subject-code-error')?.textContent).toContain(
      'au moins 2 caractères'
    );

    // Too long (> 50 characters)
    component.subjectForm.controls.code.setValue('A'.repeat(51));
    fixture.detectChanges();
    expect(component.subjectForm.controls.code.hasError('maxlength')).toBe(true);
    expect(fixture.nativeElement.querySelector('#subject-code-error')?.textContent).toContain(
      'ne doit pas dépasser 50 caractères'
    );

    // Invalid characters (internal space or symbol)
    component.subjectForm.controls.code.setValue('INFO ALGO');
    fixture.detectChanges();
    expect(component.subjectForm.controls.code.hasError('pattern')).toBe(true);
    expect(fixture.nativeElement.querySelector('#subject-code-error')?.textContent).toContain(
      'A-Z, 0-9, _ ou -'
    );

    component.subjectForm.controls.code.setValue('INFO@1');
    fixture.detectChanges();
    expect(component.subjectForm.controls.code.hasError('pattern')).toBe(true);

    // Valid format at boundaries (2 and 50 characters, with hyphen and underscore)
    component.subjectForm.controls.code.setValue('ab');
    fixture.detectChanges();
    expect(component.subjectForm.controls.code.valid).toBe(true);
    expect(codeInput.getAttribute('aria-invalid')).toBe('false');
    expect(fixture.nativeElement.querySelector('#subject-code-error')).toBeNull();

    component.subjectForm.controls.code.setValue('A_B-1'.repeat(10));
    fixture.detectChanges();
    expect(component.subjectForm.controls.code.valid).toBe(true);
  });

  it('devrait normaliser le code en majuscules sans espaces au blur et lors de la soumission', () => {
    fillRequiredBaseFieldsForCreate();
    component.subjectForm.controls.theoryHours.setValue(2);
    component.subjectForm.controls.code.setValue('  info_algo-1  ');
    fixture.detectChanges();

    expect(component.subjectForm.valid).toBe(true);

    const codeInput = fixture.nativeElement.querySelector('#subjectCode') as HTMLInputElement;
    codeInput.dispatchEvent(new Event('blur'));
    fixture.detectChanges();

    expect(component.subjectForm.controls.code.value).toBe('INFO_ALGO-1');

    component.subjectForm.controls.code.setValue('  info_algo-2  ');
    component.onSubmitModal();

    expect(mockSubjectService.createSubject).toHaveBeenCalledWith(
      expect.objectContaining({
        code: 'INFO_ALGO-2'
      })
    );
  });

  it('devrait traduire les erreurs backend SUBJECT_CODE_REQUIRED, SUBJECT_CODE_INVALID_FORMAT et SUBJECT_CODE_ALREADY_EXISTS', () => {
    fillRequiredBaseFieldsForCreate();
    component.subjectForm.controls.theoryHours.setValue(2);
    fixture.detectChanges();

    mockSubjectService.createSubject = vi.fn().mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 400,
            error: {
              message: 'Validation failed',
              errors: [{field: 'code', message: 'SUBJECT_CODE_INVALID_FORMAT'}]
            }
          })
      )
    );

    component.onSubmitModal();
    fixture.detectChanges();

    expect(component.modalErrorMessage()).toBe(
      'Le code doit contenir entre 2 et 50 caractères (lettres A-Z, chiffres 0-9, _ ou -).'
    );
    expect(component.subjectForm.controls.code.hasError('serverError')).toBe(true);
    expect(fixture.nativeElement.querySelector('#subject-code-error')?.textContent).toContain(
      'Le code doit contenir entre 2 et 50 caractères'
    );

    mockSubjectService.createSubject = vi.fn().mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 400,
            error: {
              message: 'Validation failed',
              errors: [{field: 'code', message: 'SUBJECT_CODE_REQUIRED'}]
            }
          })
      )
    );

    component.subjectForm.controls.code.setValue('INFO_ARCH');
    component.onSubmitModal();
    fixture.detectChanges();

    expect(component.modalErrorMessage()).toBe('Le code de la matière est requis.');
    expect(component.subjectForm.controls.code.hasError('serverError')).toBe(true);

    mockSubjectService.createSubject = vi.fn().mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: {message: 'SUBJECT_CODE_ALREADY_EXISTS'}
          })
      )
    );

    component.subjectForm.controls.code.setValue('INFO_ARCH');
    component.onSubmitModal();
    fixture.detectChanges();

    expect(component.modalErrorMessage()).toBe(
      'Le code saisi existe déjà. Veuillez utiliser un code unique.'
    );
    expect(component.subjectForm.controls.code.hasError('notUnique')).toBe(true);
    expect(fixture.nativeElement.querySelector('#subject-code-error')?.textContent).toContain(
      'Ce code est déjà utilisé.'
    );
  });

  it('devrait traduire et afficher SUBJECT_NAME_ALREADY_EXISTS_IN_TRAINING sur le champ nom', () => {
    fillRequiredBaseFieldsForCreate();
    component.subjectForm.controls.theoryHours.setValue(2);
    fixture.detectChanges();

    mockSubjectService.createSubject = vi.fn().mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: {message: 'SUBJECT_NAME_ALREADY_EXISTS_IN_TRAINING'}
          })
      )
    );

    component.onSubmitModal();
    fixture.detectChanges();

    const nameInput = fixture.nativeElement.querySelector('#subjectName') as HTMLInputElement;
    expect(component.modalErrorMessage()).toBe(
      'Une matière avec ce nom existe déjà dans cette formation.'
    );
    expect(component.subjectForm.controls.name.hasError('notUnique')).toBe(true);
    expect(nameInput.getAttribute('aria-invalid')).toBe('true');
    expect(nameInput.getAttribute('aria-describedby')).toBe('subject-name-error');
    expect(fixture.nativeElement.querySelector('#subject-name-error')?.textContent).toContain(
      'Ce nom existe déjà dans cette formation.'
    );
  });

  it('devrait valider le nom, la description (max 5000) et les bornes horaires (0 à 1000) dans le formulaire', () => {
    fillRequiredBaseFieldsForCreate();
    component.subjectForm.controls.theoryHours.setValue(2);
    fixture.detectChanges();

    const nameControl = component.subjectForm.controls.name;
    const nameInput = fixture.nativeElement.querySelector('#subjectName') as HTMLInputElement;

    // Name: whitespace only rejected
    nameControl.setValue('   ');
    nameControl.markAsTouched();
    fixture.detectChanges();
    expect(nameControl.hasError('required')).toBe(true);
    expect(nameInput.getAttribute('aria-invalid')).toBe('true');
    expect(fixture.nativeElement.querySelector('#subject-name-error')?.textContent).toContain(
      'Le nom de la matière est requis.'
    );

    // Name: > 255 characters rejected; 255 valid
    nameControl.setValue('N'.repeat(256));
    fixture.detectChanges();
    expect(nameControl.hasError('maxlength')).toBe(true);
    expect(fixture.nativeElement.querySelector('#subject-name-error')?.textContent).toContain(
      'ne doit pas dépasser 255 caractères'
    );

    nameControl.setValue('N'.repeat(255));
    fixture.detectChanges();
    expect(nameControl.valid).toBe(true);
    expect(fixture.nativeElement.querySelector('#subject-name-error')).toBeNull();

    // Description: > 5000 characters rejected; 5000 valid
    const descriptionControl = component.subjectForm.controls.description;
    const descriptionTextarea = fixture.nativeElement.querySelector(
      '#subjectDescription'
    ) as HTMLTextAreaElement;

    descriptionControl.setValue('D'.repeat(5001));
    descriptionControl.markAsTouched();
    fixture.detectChanges();
    expect(descriptionControl.hasError('maxlength')).toBe(true);
    expect(descriptionTextarea.getAttribute('aria-invalid')).toBe('true');
    expect(descriptionTextarea.getAttribute('aria-describedby')).toBe('subject-description-error');
    expect(
      fixture.nativeElement.querySelector('#subject-description-error')?.textContent
    ).toContain('ne doit pas dépasser 5000 caractères');

    descriptionControl.setValue('D'.repeat(5000));
    fixture.detectChanges();
    expect(descriptionControl.valid).toBe(true);
    expect(descriptionTextarea.getAttribute('aria-invalid')).toBe('false');
    expect(fixture.nativeElement.querySelector('#subject-description-error')).toBeNull();

    // Theory and practical hours: required (null), min 0, max 1000
    const theoryControl = component.subjectForm.controls.theoryHours;
    const practicalControl = component.subjectForm.controls.practicalHours;

    (theoryControl as {setValue: (v: unknown) => void}).setValue(null);
    theoryControl.markAsTouched();
    fixture.detectChanges();
    expect(theoryControl.hasError('required')).toBe(true);
    expect(fixture.nativeElement.querySelector('#theory-hours-error')?.textContent).toContain(
      'Les heures de cours sont requises.'
    );

    theoryControl.setValue(1001);
    fixture.detectChanges();
    expect(theoryControl.hasError('max')).toBe(true);
    expect(fixture.nativeElement.querySelector('#theory-hours-error')?.textContent).toContain(
      'ne doivent pas dépasser 1000 h'
    );

    theoryControl.setValue(1000);
    fixture.detectChanges();
    expect(theoryControl.valid).toBe(true);

    (practicalControl as {setValue: (v: unknown) => void}).setValue(null);
    practicalControl.markAsTouched();
    fixture.detectChanges();
    expect(practicalControl.hasError('required')).toBe(true);
    expect(fixture.nativeElement.querySelector('#practical-hours-error')?.textContent).toContain(
      'Les heures de TD/TP sont requises.'
    );

    practicalControl.setValue(-1);
    fixture.detectChanges();
    expect(practicalControl.hasError('min')).toBe(true);
    expect(fixture.nativeElement.querySelector('#practical-hours-error')?.textContent).toContain(
      'doivent être'
    );

    practicalControl.setValue(1001);
    fixture.detectChanges();
    expect(practicalControl.hasError('max')).toBe(true);
    expect(fixture.nativeElement.querySelector('#practical-hours-error')?.textContent).toContain(
      'ne doivent pas dépasser 1000 h'
    );

    practicalControl.setValue(1000);
    fixture.detectChanges();
    expect(practicalControl.valid).toBe(true);
    expect(component.subjectForm.valid).toBe(true);
  });

  it('devrait valider defaultCoefficient (0.5 à 20, max 2 décimales) et traduire les erreurs API associées', () => {
    fillRequiredBaseFieldsForCreate();
    component.subjectForm.controls.theoryHours.setValue(2);
    fixture.detectChanges();

    const coefControl = component.subjectForm.controls.defaultCoefficient;
    const coefInput = fixture.nativeElement.querySelector(
      '#subjectDefaultCoefficient'
    ) as HTMLInputElement;
    expect(coefInput).not.toBeNull();
    expect(coefInput.getAttribute('aria-invalid')).toBe('false');

    // Required
    (coefControl as {setValue: (v: unknown) => void}).setValue(null);
    coefControl.markAsTouched();
    fixture.detectChanges();
    expect(coefControl.hasError('required')).toBe(true);
    expect(coefInput.getAttribute('aria-invalid')).toBe('true');
    expect(coefInput.getAttribute('aria-describedby')).toBe('default-coefficient-error');
    expect(
      fixture.nativeElement.querySelector('#default-coefficient-error')?.textContent
    ).toContain('Le coefficient par défaut est requis.');

    // < 0.5
    coefControl.setValue(0.49);
    fixture.detectChanges();
    expect(coefControl.hasError('min')).toBe(true);
    expect(
      fixture.nativeElement.querySelector('#default-coefficient-error')?.textContent
    ).toContain('0,5');

    // > 20
    coefControl.setValue(20.01);
    fixture.detectChanges();
    expect(coefControl.hasError('max')).toBe(true);
    expect(
      fixture.nativeElement.querySelector('#default-coefficient-error')?.textContent
    ).toContain('ne doit pas dépasser 20');

    // > 2 decimal places
    coefControl.setValue(1.234);
    fixture.detectChanges();
    expect(coefControl.hasError('precision')).toBe(true);
    expect(
      fixture.nativeElement.querySelector('#default-coefficient-error')?.textContent
    ).toContain('2 décimales');

    // Valid values (0.5, 1.25, 20)
    for (const validValue of [0.5, 1.25, 20]) {
      coefControl.setValue(validValue);
      fixture.detectChanges();
      expect(coefControl.valid).toBe(true);
      expect(coefInput.getAttribute('aria-invalid')).toBe('false');
      expect(fixture.nativeElement.querySelector('#default-coefficient-error')).toBeNull();
    }

    // BigDecimal backend errors
    const backendCases = [
      {
        key: 'SUBJECT_DEFAULT_COEFFICIENT_TOO_LOW',
        expected: 'Le coefficient par défaut doit être supérieur ou égal à 0,5.'
      },
      {
        key: 'SUBJECT_DEFAULT_COEFFICIENT_EXCEEDS_MAX',
        expected: 'Le coefficient par défaut ne doit pas dépasser 20.'
      },
      {
        key: 'SUBJECT_DEFAULT_COEFFICIENT_INVALID_PRECISION',
        expected: 'Le coefficient par défaut doit contenir au maximum 2 décimales.'
      }
    ];

    for (const testCase of backendCases) {
      coefControl.setValue(2);
      mockSubjectService.createSubject = vi.fn().mockReturnValue(
        throwError(
          () =>
            new HttpErrorResponse({
              status: 400,
              error: {
                message: 'Validation failed',
                errors: [{field: 'defaultCoefficient', message: testCase.key}]
              }
            })
        )
      );

      component.onSubmitModal();
      fixture.detectChanges();

      expect(component.modalErrorMessage()).toBe(testCase.expected);
      expect(coefControl.hasError('serverError')).toBe(true);
      expect(
        fixture.nativeElement.querySelector('#default-coefficient-error')?.textContent
      ).toContain(testCase.expected);
    }
  });

  it('devrait charger uniquement les formations DRAFT et ACTIVE dans la modale de création et afficher (Brouillon)', () => {
    mockTrainingService.getDraftAndActiveTrainingsByLevel = vi.fn().mockReturnValue(
      of({
        success: true,
        data: [
          {id: 10, specialtyLabel: 'Génie Logiciel', status: 'DRAFT'},
          {id: 11, specialtyLabel: 'Réseaux', status: 'ACTIVE'}
        ]
      })
    );

    component.openCreateModal();
    component.subjectForm.controls.levelId.setValue(1);
    fixture.detectChanges();

    expect(mockTrainingService.getDraftAndActiveTrainingsByLevel).toHaveBeenCalledWith(1);
    expect(mockTrainingService.getOngoingTrainingsByLevel).not.toHaveBeenCalled();
    expect(component.availableTrainings()).toEqual([
      {id: 10, specialtyLabel: 'Génie Logiciel', status: 'DRAFT'},
      {id: 11, specialtyLabel: 'Réseaux', status: 'ACTIVE'}
    ]);

    const options = Array.from(
      fixture.nativeElement.querySelectorAll(
        'select[formControlName="trainingId"] option'
      ) as NodeListOf<HTMLOptionElement>
    ).map(opt => opt.textContent?.trim());

    expect(options).toContain('Génie Logiciel (Brouillon)');
    expect(options).toContain('Réseaux');
    expect(options).not.toContain('Réseaux (Brouillon)');

    // On API error, clear the list and reset trainingId
    vi.spyOn(console, 'error').mockImplementation(() => {});
    mockTrainingService.getDraftAndActiveTrainingsByLevel = vi
      .fn()
      .mockReturnValue(throwError(() => new Error('Network error')));

    component.subjectForm.controls.levelId.setValue(2);
    fixture.detectChanges();

    expect(component.availableTrainings()).toEqual([]);
    expect(component.subjectForm.controls.trainingId.value).toBe(0);
  });

  it('devrait conserver getOngoingTrainingsByLevel (incluant SUSPENDED) pour le filtre de la liste', () => {
    mockTrainingService.getOngoingTrainingsByLevel = vi.fn().mockReturnValue(
      of({
        success: true,
        data: [
          {id: 10, specialtyLabel: 'Génie Logiciel', status: 'ACTIVE'},
          {id: 12, specialtyLabel: 'Sécurité', status: 'SUSPENDED'}
        ]
      })
    );

    component.onFilterLevelChange({target: {value: '1'}} as unknown as Event);

    expect(mockTrainingService.getOngoingTrainingsByLevel).toHaveBeenCalledWith(1);
    expect(mockTrainingService.getDraftAndActiveTrainingsByLevel).not.toHaveBeenCalled();
    expect(component.filterTrainings()).toEqual([
      {id: 10, specialtyLabel: 'Génie Logiciel', status: 'ACTIVE'},
      {id: 12, specialtyLabel: 'Sécurité', status: 'SUSPENDED'}
    ]);
  });

  it('devrait traduire SUBJECT_TRAINING_STATUS_NOT_ALLOWED en message explicite en création, édition et activation', () => {
    const expectedMessage =
      "Cette opération n'est autorisée que pour une formation en brouillon ou active.";

    fillRequiredBaseFieldsForCreate();
    component.subjectForm.controls.theoryHours.setValue(2);

    mockSubjectService.createSubject = vi.fn().mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: {message: 'SUBJECT_TRAINING_STATUS_NOT_ALLOWED'}
          })
      )
    );

    component.onSubmitModal();
    expect(component.modalErrorMessage()).toBe(expectedMessage);

    component.openEditModal(mockSubject);
    mockSubjectService.updateSubject = vi.fn().mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: {message: 'SUBJECT_TRAINING_STATUS_NOT_ALLOWED'}
          })
      )
    );

    component.onSubmitModal();
    expect(component.modalErrorMessage()).toBe(expectedMessage);

    mockSubjectService.changeSubjectStatus = vi.fn().mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: {message: 'SUBJECT_TRAINING_STATUS_NOT_ALLOWED'}
          })
      )
    );

    component.promptStatusChange(42, 'ACTIVE');
    component.confirmStatusChange();
    expect(mockToastService.error).toHaveBeenCalledWith(expectedMessage);
  });

  it('devrait confirmer et supprimer un brouillon, gérer le recul de page et traduire SUBJECT_ONLY_DRAFT_CAN_BE_DELETED', () => {
    const deleteBtn = fixture.nativeElement.querySelector(
      'button[title="Supprimer le brouillon"]'
    ) as HTMLButtonElement;
    deleteBtn.click();
    fixture.detectChanges();

    expect(component.deleteModalState()).toEqual({
      isOpen: true,
      subjectId: 42,
      subjectName: 'Algorithmique'
    });

    component.currentPage.set(1);
    component.subjects.set([mockSubject]);
    component.confirmDeleteSubject();
    fixture.detectChanges();

    expect(mockSubjectService.deleteSubject).toHaveBeenCalledWith(42);
    expect(component.currentPage()).toBe(0);
    expect(component.deleteModalState().isOpen).toBe(false);
    expect(mockSubjectService.getAllSubjects).toHaveBeenLastCalledWith(
      {page: 0, size: 12},
      undefined,
      undefined,
      undefined
    );

    mockSubjectService.deleteSubject = vi.fn().mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: {message: 'SUBJECT_ONLY_DRAFT_CAN_BE_DELETED'}
          })
      )
    );

    component.promptDeleteSubject(mockSubject);
    component.confirmDeleteSubject();

    expect(mockToastService.error).toHaveBeenCalledWith(
      'Seule une matière en brouillon peut être supprimée.'
    );
  });

  it('devrait valider le PDF côté client (taille vide / > 10 Mo / extension Windows) et traduire CORE_FILE_TOO_LARGE', () => {
    // 1. PDF > 10 MB blocked before API call
    const oversizedFile = new File(['%PDF-1.4'], 'huge.pdf', {type: 'application/pdf'});
    Object.defineProperty(oversizedFile, 'size', {value: 10 * 1024 * 1024 + 1});
    const oversizedInput = {files: [oversizedFile], value: 'huge.pdf'} as unknown as HTMLInputElement;

    component.triggerFileUpload(42);
    component.onFileSelected({target: oversizedInput} as unknown as Event);

    expect(mockSubjectService.uploadSubjectPdf).not.toHaveBeenCalled();
    expect(mockToastService.error).toHaveBeenCalledWith(
      'Le fichier PDF dépasse la taille maximale autorisée (10 Mo).'
    );
    expect(oversizedInput.value).toBe('');

    // 2. Empty PDF blocked before API call
    const emptyFile = new File([], 'empty.pdf', {type: 'application/pdf'});
    const emptyInput = {files: [emptyFile], value: 'empty.pdf'} as unknown as HTMLInputElement;

    component.triggerFileUpload(42);
    component.onFileSelected({target: emptyInput} as unknown as Event);

    expect(mockSubjectService.uploadSubjectPdf).not.toHaveBeenCalled();
    expect(mockToastService.error).toHaveBeenCalledWith('Le fichier PDF sélectionné est vide.');

    // 3. Fallback .pdf extension when file.type === '' (Windows) + 413 CORE_FILE_TOO_LARGE error
    mockSubjectService.uploadSubjectPdf = vi.fn().mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 413,
            error: {message: 'CORE_FILE_TOO_LARGE', errorCode: 'CORE_FILE_TOO_LARGE'}
          })
      )
    );
    const fallbackPdf = new File(['%PDF-1.4'], 'syllabus.pdf', {type: ''});
    const validInput = {files: [fallbackPdf], value: 'syllabus.pdf'} as unknown as HTMLInputElement;

    component.triggerFileUpload(42);
    component.onFileSelected({target: validInput} as unknown as Event);

    expect(mockSubjectService.uploadSubjectPdf).toHaveBeenCalledWith(42, fallbackPdf);
    expect(mockToastService.error).toHaveBeenCalledWith(
      'Le fichier dépasse la taille maximale autorisée (10 Mo).'
    );

    // 4. Translation via errorCode alone if message is missing
    mockSubjectService.uploadSubjectPdf = vi.fn().mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 413,
            error: {errorCode: 'CORE_FILE_TOO_LARGE'}
          })
      )
    );

    component.triggerFileUpload(42);
    component.onFileSelected({target: validInput} as unknown as Event);

    expect(mockToastService.error).toHaveBeenLastCalledWith(
      'Le fichier dépasse la taille maximale autorisée (10 Mo).'
    );
  });
});
