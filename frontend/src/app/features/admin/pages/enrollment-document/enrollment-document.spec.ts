import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { of, throwError } from 'rxjs';
import { vi, describe, it, expect, beforeEach } from 'vitest';
import { EnrollmentDocumentComponent } from './enrollment-document';
import {
  EnrollmentDocumentControllerService,
  LevelControllerService,
  EnrollmentDocumentRequest,
  EnrollmentDocumentResponse,
  LevelResponse
} from '../../../../core/api';
import { ToastService } from '../../../../shared/services/toast.service';

describe('EnrollmentDocumentComponent', () => {
  let component: EnrollmentDocumentComponent;
  let fixture: ComponentFixture<EnrollmentDocumentComponent>;
  let documentServiceMock: any;
  let levelServiceMock: any;
  let toastServiceMock: any;

  const mockLevels: LevelResponse[] = [
    { id: 1, code: 'L1', label: 'Niveau 1' },
    { id: 2, code: 'L2', label: 'Niveau 2' }
  ];

  const mockDocuments: EnrollmentDocumentResponse[] = [
    {
      id: 10,
      code: 'CIN',
      label: 'Carte d\'identité',
      labelAr: 'بطاقة التعريف',
      quantity: 1,
      nature: EnrollmentDocumentResponse.NatureEnum.Original,
      condition: EnrollmentDocumentResponse.ConditionEnum.AllRegistrations,
      mandatory: true,
      isActive: true,
      levels: [mockLevels[0]]
    }
  ];

  beforeEach(async () => {
    documentServiceMock = {
      getAllDocuments: vi.fn().mockReturnValue(of({ data: mockDocuments })),
      createDocument: vi.fn().mockReturnValue(of({ data: 100 })),
      updateDocument: vi.fn().mockReturnValue(of({ data: 10 })),
      updateDocumentStatus: vi.fn().mockReturnValue(of({ success: true, data: 10 })),
      exportArabicForm: vi.fn().mockReturnValue(of(new Blob()))
    };

    levelServiceMock = {
      getAllLevels: vi.fn().mockReturnValue(of({ data: mockLevels })),
      getActiveLevels: vi.fn().mockReturnValue(of({ data: mockLevels }))
    };

    toastServiceMock = {
      success: vi.fn(),
      error: vi.fn(),
      info: vi.fn(),
      warning: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [EnrollmentDocumentComponent],
      providers: [
        { provide: EnrollmentDocumentControllerService, useValue: documentServiceMock },
        { provide: LevelControllerService, useValue: levelServiceMock },
        { provide: ToastService, useValue: toastServiceMock }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(EnrollmentDocumentComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('devrait créer le composant et charger les documents et niveaux initiaux', () => {
    expect(component).toBeTruthy();
    expect(component.documents().length).toBe(1);
    expect(component.levels().length).toBe(2);
    expect(component.activeDocuments()).toBe(1);
  });

  describe('Création de document et gestion des réponses backend', () => {
    beforeEach(() => {
      component.openModal();
      component.documentForm.setValue({
        code: 'PASSPORT',
        label: 'Passeport biométrique',
        labelAr: 'جواز السفر',
        quantity: 1,
        nature: 'ORIGINAL',
        condition: 'FOREIGN_STUDENT',
        levelIds: [1],
        mandatory: true
      });
    });

    it('devrait soumettre et notifier le succès en cas de réponse valide', () => {
      documentServiceMock.createDocument.mockReturnValue(
        of({ success: true, message: 'DOCUMENTS_ENROLLMENT_DOCUMENT_CREATED_SUCCESSFULLY', data: 101 })
      );

      component.onSubmit();

      expect(documentServiceMock.createDocument).toHaveBeenCalled();
      expect(toastServiceMock.success).toHaveBeenCalledWith('Document ajouté avec succès');
      expect(component.isModalOpen()).toBe(false);
    });

    it('devrait traduire HTTP 409 avec DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_ALREADY_EXISTS', () => {
      const errorResponse = new HttpErrorResponse({
        status: 409,
        statusText: 'Conflict',
        error: {
          success: false,
          message: 'DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_ALREADY_EXISTS'
        }
      });

      documentServiceMock.createDocument.mockReturnValue(throwError(() => errorResponse));

      component.onSubmit();

      expect(toastServiceMock.error).toHaveBeenCalledWith('Un document avec ce libellé existe déjà.');
      expect(component.isSubmitting()).toBe(false);
    });

    it('devrait traduire HTTP 409 avec DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_AR_ALREADY_EXISTS', () => {
      const errorResponse = new HttpErrorResponse({
        status: 409,
        statusText: 'Conflict',
        error: {
          success: false,
          message: 'DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_AR_ALREADY_EXISTS'
        }
      });

      documentServiceMock.createDocument.mockReturnValue(throwError(() => errorResponse));

      component.onSubmit();

      expect(toastServiceMock.error).toHaveBeenCalledWith(
        'Un document avec ce libellé en arabe existe déjà.'
      );
      expect(component.isSubmitting()).toBe(false);
    });

    it('devrait supporter le code historique DOCUMENT_LABEL_ALREADY_EXISTS', () => {
      const errorResponse = new HttpErrorResponse({
        status: 409,
        statusText: 'Conflict',
        error: {
          success: false,
          message: 'DOCUMENT_LABEL_ALREADY_EXISTS'
        }
      });

      documentServiceMock.createDocument.mockReturnValue(throwError(() => errorResponse));

      component.onSubmit();

      expect(toastServiceMock.error).toHaveBeenCalledWith('Un document avec ce libellé existe déjà.');
    });

    it('devrait traduire HTTP 409 avec DOCUMENTS_ENROLLMENT_DOCUMENT_CODE_ALREADY_EXISTS', () => {
      const errorResponse = new HttpErrorResponse({
        status: 409,
        statusText: 'Conflict',
        error: {
          success: false,
          message: 'DOCUMENTS_ENROLLMENT_DOCUMENT_CODE_ALREADY_EXISTS'
        }
      });

      documentServiceMock.createDocument.mockReturnValue(throwError(() => errorResponse));

      component.onSubmit();

      expect(toastServiceMock.error).toHaveBeenCalledWith('Un document avec ce code existe déjà.');
    });

    it('devrait afficher un message de conflit générique pour un 409 sans code connu', () => {
      const errorResponse = new HttpErrorResponse({
        status: 409,
        statusText: 'Conflict',
        error: {}
      });

      documentServiceMock.createDocument.mockReturnValue(throwError(() => errorResponse));

      component.onSubmit();

      expect(toastServiceMock.error).toHaveBeenCalledWith('Un conflit est survenu : ce document existe déjà.');
    });

    it('devrait utiliser le fallback en cas d erreur serveur inconnue', () => {
      const errorResponse = new HttpErrorResponse({
        status: 500,
        statusText: 'Internal Server Error',
        error: {}
      });

      documentServiceMock.createDocument.mockReturnValue(throwError(() => errorResponse));

      component.onSubmit();

      expect(toastServiceMock.error).toHaveBeenCalledWith("Erreur lors de l'enregistrement");
    });

    it('devrait invalider le formulaire si levelIds contient null ou undefined', () => {
      component.documentForm.patchValue({ levelIds: [null] as any });
      expect(component.documentForm.get('levelIds')?.invalid).toBe(true);
      expect(component.documentForm.get('levelIds')?.hasError('invalidElement')).toBe(true);

      component.documentForm.patchValue({ levelIds: [1, null] as any });
      expect(component.documentForm.get('levelIds')?.invalid).toBe(true);
      expect(component.documentForm.get('levelIds')?.hasError('invalidElement')).toBe(true);

      component.documentForm.patchValue({ levelIds: [1, undefined] as any });
      expect(component.documentForm.get('levelIds')?.invalid).toBe(true);
      expect(component.documentForm.get('levelIds')?.hasError('invalidElement')).toBe(true);

      component.onSubmit();
      expect(documentServiceMock.createDocument).not.toHaveBeenCalled();
    });

    it('devrait traduire HTTP 400 avec DOCUMENTS_LEVEL_ID_REQUIRED et marquer le contrôle levelIds en erreur', () => {
      const errorResponse = new HttpErrorResponse({
        status: 400,
        statusText: 'Bad Request',
        error: {
          success: false,
          message: 'Validation failed',
          errorCode: 'VALIDATION_ERROR',
          errors: [{ field: 'levelIds[]', message: 'DOCUMENTS_LEVEL_ID_REQUIRED' }]
        }
      });

      documentServiceMock.createDocument.mockReturnValue(throwError(() => errorResponse));

      component.onSubmit();

      expect(toastServiceMock.error).toHaveBeenCalledWith('Chaque niveau sélectionné doit être valide.');
      expect(component.documentForm.get('levelIds')?.hasError('serverError')).toBe(true);
      expect(component.documentForm.get('levelIds')?.getError('serverError')).toBe(
        'Chaque niveau sélectionné doit être valide.'
      );
      expect(component.isSubmitting()).toBe(false);
    });
  });

  describe('Mise à jour de document et sélection des niveaux', () => {
    beforeEach(() => {
      component.openModal(mockDocuments[0]);
    });

    it('devrait filtrer les niveaux sans identifiant valide à l ouverture en mode édition', () => {
      component.openModal({
        ...mockDocuments[0],
        levels: [{ id: 1, code: 'L1', label: 'Niveau 1' }, { code: 'L_INVALID' }]
      });

      expect(component.documentForm.get('levelIds')?.value).toEqual([1]);
    });

    it('devrait exclure les niveaux désactivés (absents de levels actif) à l ouverture et dans le tableau', () => {
      const docWithInactiveLevel: EnrollmentDocumentResponse = {
        ...mockDocuments[0],
        levels: [
          { id: 1, code: 'L1', label: 'Niveau 1' },
          { id: 99, code: 'L_ARCHIVED', label: 'Niveau Archivé' }
        ]
      };

      expect(component.getActiveLevelsForDocument(docWithInactiveLevel)).toEqual([
        { id: 1, code: 'L1', label: 'Niveau 1' }
      ]);

      component.openModal(docWithInactiveLevel);

      expect(component.documentForm.get('levelIds')?.value).toEqual([1]);
    });

    it('devrait traduire HTTP 409 avec DOCUMENTS_LEVEL_NOT_ACTIVE', () => {
      const errorResponse = new HttpErrorResponse({
        status: 409,
        statusText: 'Conflict',
        error: {
          success: false,
          message: 'DOCUMENTS_LEVEL_NOT_ACTIVE'
        }
      });

      documentServiceMock.updateDocument.mockReturnValue(throwError(() => errorResponse));

      component.onSubmit();

      expect(toastServiceMock.error).toHaveBeenCalledWith(
        'Un ou plusieurs niveaux sélectionnés sont désactivés.'
      );
    });

    it('devrait ignorer null ou undefined dans onLevelChange et éviter les doublons', () => {
      const checkedEvent = { target: { checked: true } } as unknown as Event;

      component.onLevelChange(checkedEvent, null);
      component.onLevelChange(checkedEvent, undefined);
      expect(component.documentForm.get('levelIds')?.value).toEqual([1]);

      component.onLevelChange(checkedEvent, 1);
      expect(component.documentForm.get('levelIds')?.value).toEqual([1]);

      component.onLevelChange(checkedEvent, 2);
      expect(component.documentForm.get('levelIds')?.value).toEqual([1, 2]);
    });

    it('devrait traduire HTTP 404 avec DOCUMENTS_ENROLLMENT_DOCUMENT_NOT_FOUND', () => {
      const errorResponse = new HttpErrorResponse({
        status: 404,
        statusText: 'Not Found',
        error: {
          success: false,
          message: 'DOCUMENTS_ENROLLMENT_DOCUMENT_NOT_FOUND'
        }
      });

      documentServiceMock.updateDocument.mockReturnValue(throwError(() => errorResponse));

      component.onSubmit();

      expect(toastServiceMock.error).toHaveBeenCalledWith('Le document demandé est introuvable.');
    });

    it('devrait traduire HTTP 409 avec DOCUMENTS_ENROLLMENT_DOCUMENT_CODE_IMMUTABLE', () => {
      const errorResponse = new HttpErrorResponse({
        status: 409,
        statusText: 'Conflict',
        error: {
          success: false,
          message: 'DOCUMENTS_ENROLLMENT_DOCUMENT_CODE_IMMUTABLE'
        }
      });

      documentServiceMock.updateDocument.mockReturnValue(throwError(() => errorResponse));

      component.onSubmit();

      expect(toastServiceMock.error).toHaveBeenCalledWith(
        'Le code du document ne peut pas être modifié.'
      );
    });

    it('devrait notifier le succès lors de la mise à jour en conservant code dans le payload', () => {
      documentServiceMock.updateDocument.mockReturnValue(
        of({ success: true, message: 'DOCUMENTS_ENROLLMENT_DOCUMENT_UPDATED_SUCCESSFULLY', data: 10 })
      );

      component.onSubmit();

      expect(documentServiceMock.updateDocument).toHaveBeenCalledWith(10, {
        code: 'CIN',
        label: "Carte d'identité",
        labelAr: 'بطاقة التعريف',
        quantity: 1,
        nature: EnrollmentDocumentResponse.NatureEnum.Original,
        condition: EnrollmentDocumentResponse.ConditionEnum.AllRegistrations,
        levelIds: [1],
        mandatory: true
      });
      expect(toastServiceMock.success).toHaveBeenCalledWith('Document mis à jour avec succès');
      expect(component.isModalOpen()).toBe(false);
    });
  });

  describe('Bascule du statut (Toggle Switch)', () => {
    it('devrait désactiver un document actif et notifier le succès', () => {
      const doc = { ...mockDocuments[0], isActive: true };

      component.toggleDocumentStatus(doc);

      expect(documentServiceMock.updateDocumentStatus).toHaveBeenCalledWith(10, false);
      expect(toastServiceMock.success).toHaveBeenCalledWith('Document désactivé avec succès');
      expect(component.documents().find(d => d.id === 10)?.isActive).toBe(false);
      expect(component.activeDocuments()).toBe(0);
    });

    it('devrait activer un document inactif et notifier le succès', () => {
      component.documents.set([{ ...mockDocuments[0], isActive: false }]);
      const doc = component.documents()[0];

      component.toggleDocumentStatus(doc);

      expect(documentServiceMock.updateDocumentStatus).toHaveBeenCalledWith(10, true);
      expect(toastServiceMock.success).toHaveBeenCalledWith('Document activé avec succès');
      expect(component.documents().find(d => d.id === 10)?.isActive).toBe(true);
      expect(component.activeDocuments()).toBe(1);
    });

    it('devrait gérer les erreurs lors du basculement de statut', () => {
      const errorResponse = new HttpErrorResponse({
        status: 500,
        statusText: 'Server Error',
        error: {}
      });
      documentServiceMock.updateDocumentStatus.mockReturnValue(throwError(() => errorResponse));

      component.toggleDocumentStatus(mockDocuments[0]);

      expect(toastServiceMock.error).toHaveBeenCalledWith('Erreur lors du changement de statut');
      expect(component.isToggling(10)).toBe(false);
    });
  });

  describe('Export PDF Arabe', () => {
    it('devrait basculer l\'état du menu déroulant d\'export', () => {
      expect(component.isExportDropdownOpen()).toBe(false);
      component.toggleExportDropdown();
      expect(component.isExportDropdownOpen()).toBe(true);
      component.toggleExportDropdown();
      expect(component.isExportDropdownOpen()).toBe(false);
    });

    it('devrait télécharger le PDF global avec un nom horodaté et afficher un toast de succès', () => {
      const clickSpy = vi.fn();
      let createdLink: any = null;
      const createElementSpy = vi.spyOn(document, 'createElement').mockImplementation((tagName: string) => {
        if (tagName === 'a') {
          createdLink = {
            href: '',
            download: '',
            click: clickSpy
          };
          return createdLink;
        }
        return document.createElement(tagName);
      });
      const appendChildSpy = vi.spyOn(document.body, 'appendChild').mockImplementation(() => null as any);
      const removeChildSpy = vi.spyOn(document.body, 'removeChild').mockImplementation(() => null as any);
      vi.spyOn(window.URL, 'createObjectURL').mockReturnValue('blob:mock-url');
      vi.spyOn(window.URL, 'revokeObjectURL').mockImplementation(() => {});

      component.exportArabicPdf();

      expect(documentServiceMock.exportArabicForm).toHaveBeenCalledWith(undefined, 'body', false, {
        httpHeaderAccept: 'application/pdf'
      });
      expect(createdLink).toBeTruthy();
      expect(createdLink.download).toMatch(/^fiche_inscription_tous_niveaux_\d{4}-\d{2}-\d{2}_\d{2}-\d{2}-\d{2}\.pdf$/);
      expect(clickSpy).toHaveBeenCalled();
      expect(toastServiceMock.success).toHaveBeenCalledWith('Fichier PDF téléchargé avec succès');
      expect(component.isExporting()).toBe(false);

      createElementSpy.mockRestore();
      appendChildSpy.mockRestore();
      removeChildSpy.mockRestore();
    });

    it('devrait télécharger le PDF filtré pour un niveau spécifique', () => {
      const clickSpy = vi.fn();
      let createdLink: any = null;
      const createElementSpy = vi.spyOn(document, 'createElement').mockImplementation((tagName: string) => {
        if (tagName === 'a') {
          createdLink = {
            href: '',
            download: '',
            click: clickSpy
          };
          return createdLink;
        }
        return document.createElement(tagName);
      });
      const appendChildSpy = vi.spyOn(document.body, 'appendChild').mockImplementation(() => null as any);
      const removeChildSpy = vi.spyOn(document.body, 'removeChild').mockImplementation(() => null as any);
      vi.spyOn(window.URL, 'createObjectURL').mockReturnValue('blob:mock-url');
      vi.spyOn(window.URL, 'revokeObjectURL').mockImplementation(() => {});

      const targetLevel: LevelResponse = { id: 1, code: 'BTP', label: 'Brevet Technicien Pro' };
      component.exportArabicPdf(targetLevel);

      expect(documentServiceMock.exportArabicForm).toHaveBeenCalledWith(1, 'body', false, {
        httpHeaderAccept: 'application/pdf'
      });
      expect(createdLink).toBeTruthy();
      expect(createdLink.download).toMatch(/^fiche_inscription_BTP_\d{4}-\d{2}-\d{2}_\d{2}-\d{2}-\d{2}\.pdf$/);
      expect(clickSpy).toHaveBeenCalled();
      expect(toastServiceMock.success).toHaveBeenCalledWith('Fichier PDF téléchargé avec succès');
      expect(component.isExporting()).toBe(false);

      createElementSpy.mockRestore();
      appendChildSpy.mockRestore();
      removeChildSpy.mockRestore();
    });

    it("devrait afficher un toast de repli lors d'une erreur générique de téléchargement", () => {
      documentServiceMock.exportArabicForm.mockReturnValue(throwError(() => new Error('Server error')));

      component.exportArabicPdf();

      expect(toastServiceMock.error).toHaveBeenCalledWith('Erreur lors du téléchargement du fichier PDF');
      expect(component.isExporting()).toBe(false);
    });

    it("devrait décoder un Blob d'erreur JSON (application/json) et afficher le message traduit", async () => {
      const errorBlob = new Blob(
        [JSON.stringify({ message: 'DOCUMENTS_LEVEL_NOT_FOUND' })],
        { type: 'application/json' }
      );
      documentServiceMock.exportArabicForm.mockReturnValue(
        throwError(() => new HttpErrorResponse({ status: 404, error: errorBlob }))
      );

      component.exportArabicPdf();

      await vi.waitFor(() => {
        expect(toastServiceMock.error).toHaveBeenCalledWith(
          'Un ou plusieurs niveaux sélectionnés sont introuvables.'
        );
      });
      expect(component.isExporting()).toBe(false);
    });

    it("devrait décoder un Blob d'erreur JSON sans type MIME explicite via errorCode", async () => {
      const errorBlob = new Blob(
        [JSON.stringify({ errorCode: 'DOCUMENTS_LEVEL_NOT_FOUND' })],
        { type: '' }
      );
      documentServiceMock.exportArabicForm.mockReturnValue(
        throwError(() => new HttpErrorResponse({ status: 404, error: errorBlob }))
      );

      component.exportArabicPdf();

      await vi.waitFor(() => {
        expect(toastServiceMock.error).toHaveBeenCalledWith(
          'Un ou plusieurs niveaux sélectionnés sont introuvables.'
        );
      });
      expect(component.isExporting()).toBe(false);
    });

    it("devrait afficher le message de repli si le Blob d'erreur contient du HTML non JSON", async () => {
      const errorBlob = new Blob(['<html><body>502 Bad Gateway</body></html>'], { type: 'text/html' });
      documentServiceMock.exportArabicForm.mockReturnValue(
        throwError(() => new HttpErrorResponse({ status: 502, error: errorBlob }))
      );

      component.exportArabicPdf();

      await vi.waitFor(() => {
        expect(toastServiceMock.error).toHaveBeenCalledWith('Erreur lors du téléchargement du fichier PDF');
      });
      expect(component.isExporting()).toBe(false);
    });

    it("devrait afficher le message de repli immédiatement pour un Blob d'erreur binaire non textuel", () => {
      const errorBlob = new Blob(['%PDF-corrupted'], { type: 'application/pdf' });
      documentServiceMock.exportArabicForm.mockReturnValue(
        throwError(() => new HttpErrorResponse({ status: 500, error: errorBlob }))
      );

      component.exportArabicPdf();

      expect(toastServiceMock.error).toHaveBeenCalledWith('Erreur lors du téléchargement du fichier PDF');
      expect(component.isExporting()).toBe(false);
    });
  });

  describe('Synchronisation des Enums OpenAPI (NatureEnum & ConditionEnum)', () => {
    it('devrait exposer toutes les valeurs OpenAPI et leurs libellés associés', () => {
      const expectedNatures = Object.values(EnrollmentDocumentRequest.NatureEnum);
      const expectedConditions = Object.values(EnrollmentDocumentRequest.ConditionEnum);

      expect(component.natureOptions).toEqual(expectedNatures);
      expect(component.conditionOptions).toEqual(expectedConditions);
      expect(component.natureOptions).not.toContain('COPY');
      expect(component.natureOptions).not.toContain('PHYSICAL');
      expect(component.conditionOptions).not.toContain('ADULT_ONLY');

      for (const nature of expectedNatures) {
        expect(component.natureLabels[nature]).toBeTruthy();
      }
      for (const condition of expectedConditions) {
        expect(component.conditionLabels[condition]).toBeTruthy();
      }
    });

    it('devrait afficher les libellés traduits (et non les clés brutes) dans le tableau pour SIMPLE_COPY, PHYSICAL_FORMAT et ADULT_STUDENT', () => {
      component.documents.set([
        {
          id: 21,
          code: 'ATTEST_SCOL',
          label: 'Attestation scolaire',
          labelAr: 'شهادة مدرسية',
          quantity: 1,
          nature: EnrollmentDocumentResponse.NatureEnum.SimpleCopy,
          condition: EnrollmentDocumentResponse.ConditionEnum.AdultStudent,
          mandatory: true,
          isActive: true,
          levels: [mockLevels[0]]
        },
        {
          id: 22,
          code: 'PHOTOS',
          label: 'Photos d identité',
          labelAr: 'صور شمسية',
          quantity: 4,
          nature: EnrollmentDocumentResponse.NatureEnum.PhysicalFormat,
          condition: EnrollmentDocumentResponse.ConditionEnum.ForeignStudent,
          mandatory: true,
          isActive: true,
          levels: [mockLevels[0]]
        }
      ]);
      fixture.detectChanges();

      const tableText = (fixture.nativeElement as HTMLElement).querySelector('table')?.textContent ?? '';
      expect(tableText).toContain('Copie simple');
      expect(tableText).toContain('Majeurs uniquement');
      expect(tableText).toContain('Format physique');
      expect(tableText).not.toContain('SIMPLE_COPY');
      expect(tableText).not.toContain('PHYSICAL_FORMAT');
      expect(tableText).not.toContain('ADULT_STUDENT');
    });

    it('devrait pré-sélectionner SIMPLE_COPY et ADULT_STUDENT dans les <select> à l ouverture en édition et les envoyer au backend', () => {
      const docToEdit: EnrollmentDocumentResponse = {
        id: 30,
        code: 'EXT_NAISS',
        label: 'Extrait de naissance',
        labelAr: 'مضمون ولادة',
        quantity: 2,
        nature: EnrollmentDocumentResponse.NatureEnum.SimpleCopy,
        condition: EnrollmentDocumentResponse.ConditionEnum.AdultStudent,
        mandatory: false,
        isActive: true,
        levels: [mockLevels[0]]
      };

      component.openModal(docToEdit);
      fixture.detectChanges();

      const root = fixture.nativeElement as HTMLElement;
      const natureSelect = root.querySelector('select[formControlName="nature"]') as HTMLSelectElement;
      const conditionSelect = root.querySelector('select[formControlName="condition"]') as HTMLSelectElement;

      expect(natureSelect).toBeTruthy();
      expect(conditionSelect).toBeTruthy();
      expect(natureSelect.value).toBe(EnrollmentDocumentRequest.NatureEnum.SimpleCopy);
      expect(conditionSelect.value).toBe(EnrollmentDocumentRequest.ConditionEnum.AdultStudent);

      component.onSubmit();

      expect(documentServiceMock.updateDocument).toHaveBeenCalledWith(30, {
        code: 'EXT_NAISS',
        label: 'Extrait de naissance',
        labelAr: 'مضمون ولادة',
        quantity: 2,
        nature: EnrollmentDocumentRequest.NatureEnum.SimpleCopy,
        condition: EnrollmentDocumentRequest.ConditionEnum.AdultStudent,
        levelIds: [1],
        mandatory: false
      });
    });

    it('devrait envoyer PHYSICAL_FORMAT et ADULT_STUDENT à la création et traduire ERR_JSON_PARSE', () => {
      component.openModal();
      component.documentForm.setValue({
        code: 'PHOTO_ID',
        label: 'Photos d identité',
        labelAr: 'صور شمسية',
        quantity: 2,
        nature: EnrollmentDocumentRequest.NatureEnum.PhysicalFormat,
        condition: EnrollmentDocumentRequest.ConditionEnum.AdultStudent,
        levelIds: [1],
        mandatory: true
      });

      component.onSubmit();

      expect(documentServiceMock.createDocument).toHaveBeenCalledWith({
        code: 'PHOTO_ID',
        label: 'Photos d identité',
        labelAr: 'صور شمسية',
        quantity: 2,
        nature: EnrollmentDocumentRequest.NatureEnum.PhysicalFormat,
        condition: EnrollmentDocumentRequest.ConditionEnum.AdultStudent,
        levelIds: [1],
        mandatory: true
      });

      const jsonError = new HttpErrorResponse({
        status: 400,
        statusText: 'Bad Request',
        error: {
          success: false,
          message: 'Malformed JSON request',
          errorCode: 'ERR_JSON_PARSE'
        }
      });
      documentServiceMock.createDocument.mockReturnValue(throwError(() => jsonError));

      component.onSubmit();

      expect(toastServiceMock.error).toHaveBeenCalledWith(
        'Les données envoyées sont invalides ou mal formées.'
      );
    });
  });

  describe('Validation alignée sur le Backend et erreurs UI', () => {
    beforeEach(() => {
      component.openModal();
      fixture.detectChanges();
    });

    it('devrait valider code avec maxLength(50), pattern et rejet des chaînes blanches', () => {
      const codeCtrl = component.documentForm.get('code')!;

      codeCtrl.setValue('   ');
      expect(codeCtrl.hasError('required')).toBe(true);

      codeCtrl.setValue('ACT-NAIS');
      expect(codeCtrl.hasError('pattern')).toBe(true);

      codeCtrl.setValue('ÉCOLE_1');
      expect(codeCtrl.hasError('pattern')).toBe(true);

      codeCtrl.setValue('___');
      expect(codeCtrl.hasError('pattern')).toBe(true);

      codeCtrl.setValue('_ABC');
      expect(codeCtrl.hasError('pattern')).toBe(true);

      codeCtrl.setValue(' _abc');
      expect(codeCtrl.hasError('pattern')).toBe(true);

      codeCtrl.setValue('act_nais 2');
      expect(codeCtrl.valid).toBe(true);

      codeCtrl.setValue(' extrait naissance ');
      expect(codeCtrl.valid).toBe(true);

      codeCtrl.setValue('A'.repeat(51));
      expect(codeCtrl.hasError('maxlength')).toBe(true);
    });

    it('devrait valider label et labelAr avec maxLength(255) et rejet des chaînes blanches', () => {
      const labelCtrl = component.documentForm.get('label')!;
      const labelArCtrl = component.documentForm.get('labelAr')!;

      labelCtrl.setValue('   ');
      expect(labelCtrl.hasError('required')).toBe(true);
      labelCtrl.setValue('A'.repeat(256));
      expect(labelCtrl.hasError('maxlength')).toBe(true);
      labelCtrl.setValue('A'.repeat(255));
      expect(labelCtrl.valid).toBe(true);

      labelArCtrl.setValue('   ');
      expect(labelArCtrl.hasError('required')).toBe(true);
      labelArCtrl.setValue('ب'.repeat(256));
      expect(labelArCtrl.hasError('maxlength')).toBe(true);
      labelArCtrl.setValue('ب'.repeat(255));
      expect(labelArCtrl.valid).toBe(true);
    });

    it('devrait afficher les messages d erreur sous quantity (< 1 ou vide) et synchroniser aria-invalid', () => {
      const root = fixture.nativeElement as HTMLElement;
      const quantityInput = root.querySelector('#doc-quantity') as HTMLInputElement;
      const quantityCtrl = component.documentForm.get('quantity')!;

      expect(quantityInput.getAttribute('aria-invalid')).toBe('false');
      expect(quantityInput.getAttribute('aria-describedby')).toBeNull();
      expect(root.querySelector('#doc-quantity-error')).toBeNull();

      quantityCtrl.setValue(0);
      quantityCtrl.markAsTouched();
      fixture.detectChanges();

      expect(quantityInput.getAttribute('aria-invalid')).toBe('true');
      expect(quantityInput.getAttribute('aria-describedby')).toBe('doc-quantity-error');
      expect(root.querySelector('#doc-quantity-error')?.textContent?.trim()).toBe(
        "La quantité doit être d'au moins 1."
      );

      quantityCtrl.setValue(null as any);
      fixture.detectChanges();

      expect(root.querySelector('#doc-quantity-error')?.textContent?.trim()).toBe(
        'La quantité est requise.'
      );

      quantityCtrl.setValue(21);
      fixture.detectChanges();

      expect(quantityInput.getAttribute('aria-invalid')).toBe('true');
      expect(root.querySelector('#doc-quantity-error')?.textContent?.trim()).toBe(
        'La quantité ne doit pas dépasser 20.'
      );

      quantityCtrl.setValue(20);
      fixture.detectChanges();

      expect(quantityCtrl.valid).toBe(true);
      expect(quantityInput.getAttribute('aria-invalid')).toBe('false');
      expect(root.querySelector('#doc-quantity-error')).toBeNull();
    });

    it('devrait traduire HTTP 400 avec DOCUMENTS_QUANTITY_MAX_EXCEEDED', () => {
      component.documentForm.setValue({
        code: 'PASSPORT',
        label: 'Passeport biométrique',
        labelAr: 'جواز السفر',
        quantity: 20,
        nature: EnrollmentDocumentRequest.NatureEnum.Original,
        condition: EnrollmentDocumentRequest.ConditionEnum.ForeignStudent,
        levelIds: [1],
        mandatory: true
      });

      const errorResponse = new HttpErrorResponse({
        status: 400,
        statusText: 'Bad Request',
        error: {
          success: false,
          message: 'Validation failed',
          errorCode: 'VALIDATION_ERROR',
          errors: [{ field: 'quantity', message: 'DOCUMENTS_QUANTITY_MAX_EXCEEDED' }]
        }
      });

      documentServiceMock.createDocument.mockReturnValue(throwError(() => errorResponse));

      component.onSubmit();

      expect(toastServiceMock.error).toHaveBeenCalledWith('La quantité ne doit pas dépasser 20.');
      expect(component.documentForm.get('quantity')?.getError('serverError')).toBe(
        'La quantité ne doit pas dépasser 20.'
      );
    });

    it('devrait désactiver le bouton Enregistrer tant que le formulaire est invalide et pendant la soumission', () => {
      const root = fixture.nativeElement as HTMLElement;
      const submitBtn = root.querySelector('button[type="submit"]') as HTMLButtonElement;

      expect(submitBtn.disabled).toBe(true);

      component.documentForm.setValue({
        code: 'PASSPORT',
        label: 'Passeport biométrique',
        labelAr: 'جواز السفر',
        quantity: 1,
        nature: EnrollmentDocumentRequest.NatureEnum.Original,
        condition: EnrollmentDocumentRequest.ConditionEnum.ForeignStudent,
        levelIds: [1],
        mandatory: true
      });
      fixture.detectChanges();

      expect(submitBtn.disabled).toBe(false);

      component.isSubmitting.set(true);
      fixture.detectChanges();

      expect(submitBtn.disabled).toBe(true);
      component.isSubmitting.set(false);
    });

    it('devrait garder le bouton Mettre à jour actif avec des données valides en édition et le bloquer si un champ devient invalide', () => {
      component.openModal(mockDocuments[0]);
      fixture.detectChanges();

      const root = fixture.nativeElement as HTMLElement;
      const submitBtn = root.querySelector('button[type="submit"]') as HTMLButtonElement;

      expect(submitBtn.disabled).toBe(false);

      component.documentForm.patchValue({ label: '' });
      fixture.detectChanges();

      expect(submitBtn.disabled).toBe(true);
    });

    it('devrait afficher les erreurs précises sous code et label lors de la tentative de soumission', () => {
      const root = fixture.nativeElement as HTMLElement;
      const submitBtn = root.querySelector('button[type="submit"]') as HTMLButtonElement;

      expect(submitBtn.disabled).toBe(true);

      component.documentForm.patchValue({
        code: 'ACT-NAIS',
        label: 'L'.repeat(256),
        quantity: 0
      });

      component.onSubmit();
      fixture.detectChanges();

      expect(documentServiceMock.createDocument).not.toHaveBeenCalled();
      expect(toastServiceMock.error).toHaveBeenCalledWith(
        'Veuillez remplir correctement tous les champs obligatoires'
      );
      expect(root.querySelector('#doc-code-error')?.textContent?.trim()).toBe(
        'Le code doit commencer par une lettre ou un chiffre et ne contenir que des lettres, chiffres, espaces ou underscores.'
      );
      expect(root.querySelector('#doc-label-error')?.textContent?.trim()).toBe(
        'Le nom du document ne doit pas dépasser 255 caractères.'
      );
      expect(root.querySelector('#doc-quantity-error')?.textContent?.trim()).toBe(
        "La quantité doit être d'au moins 1."
      );
    });
  });

  describe('Accessibilité (a11y)', () => {
    it('devrait définir type="button", aria-label et aria-hidden sur les boutons et icônes décoratives', () => {
      const root = fixture.nativeElement as HTMLElement;
      const buttons = Array.from(root.querySelectorAll('button'));

      expect(buttons.length).toBeGreaterThan(0);
      for (const btn of buttons) {
        expect(btn.getAttribute('type')).toBe('button');
      }

      const exportBtn = root.querySelector('button[aria-controls="export-arabic-menu"]') as HTMLButtonElement;
      expect(exportBtn).toBeTruthy();
      expect(exportBtn.getAttribute('aria-expanded')).toBe('false');

      component.toggleExportDropdown();
      fixture.detectChanges();
      expect(exportBtn.getAttribute('aria-expanded')).toBe('true');

      const switchBtn = root.querySelector('button[role="switch"]') as HTMLButtonElement;
      expect(switchBtn.getAttribute('aria-label')).toBe("Statut du document Carte d'identité");

      const editBtn = root.querySelector('tbody button[aria-label^="Modifier le document"]') as HTMLButtonElement;
      expect(editBtn).toBeTruthy();
      expect(editBtn.getAttribute('aria-label')).toBe("Modifier le document Carte d'identité");

      const svgs = Array.from(root.querySelectorAll('svg'));
      expect(svgs.length).toBeGreaterThan(0);
      for (const svg of svgs) {
        expect(svg.getAttribute('aria-hidden')).toBe('true');
      }
    });

    it('devrait configurer role="dialog", aria-modal, inert sur main et fermer via Échap', () => {
      const root = fixture.nativeElement as HTMLElement;
      const mainEl = root.querySelector('main') as HTMLElement;

      expect(mainEl.hasAttribute('inert')).toBe(false);
      expect(root.querySelector('[role="dialog"]')).toBeNull();

      component.openModal();
      fixture.detectChanges();

      expect(mainEl.hasAttribute('inert')).toBe(true);
      const dialog = root.querySelector('[role="dialog"]') as HTMLElement;
      expect(dialog).toBeTruthy();
      expect(dialog.getAttribute('aria-modal')).toBe('true');
      expect(dialog.getAttribute('aria-labelledby')).toBe('doc-modal-title');

      const title = root.querySelector('#doc-modal-title') as HTMLElement;
      expect(title.tagName).toBe('H2');

      const closeBtn = dialog.querySelector('button[aria-label="Fermer la fenêtre"]') as HTMLButtonElement;
      expect(closeBtn).toBeTruthy();
      expect(closeBtn.getAttribute('type')).toBe('button');

      document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
      fixture.detectChanges();

      expect(component.isModalOpen()).toBe(false);
      expect(mainEl.hasAttribute('inert')).toBe(false);
    });

    it('devrait déplacer le focus dans la modale à l ouverture et le restituer à la fermeture', async () => {
      const root = fixture.nativeElement as HTMLElement;
      const addButton = Array.from(root.querySelectorAll('button')).find(b =>
        b.textContent?.includes('Ajouter un Document')
      ) as HTMLButtonElement;

      addButton.focus();
      expect(document.activeElement).toBe(addButton);

      addButton.click();
      fixture.detectChanges();
      await Promise.resolve();

      expect(document.activeElement).toBe(root.querySelector('#doc-code'));

      component.closeModal();
      fixture.detectChanges();
      await Promise.resolve();

      expect(document.activeElement).toBe(addButton);
    });

    it('devrait lier tous les labels du formulaire via for/id ainsi que le groupe de niveaux avec fieldset/legend', () => {
      component.openModal();
      fixture.detectChanges();

      const root = fixture.nativeElement as HTMLElement;
      const expectedControlIds = [
        'doc-code',
        'doc-label',
        'doc-label-ar',
        'doc-quantity',
        'doc-nature',
        'doc-condition',
        'mandatory-toggle',
        'doc-level-1',
        'doc-level-2'
      ];

      for (const controlId of expectedControlIds) {
        const control = root.querySelector(`#${controlId}`);
        const label = root.querySelector(`label[for="${controlId}"]`) as HTMLLabelElement | null;
        expect(control).toBeTruthy();
        expect(label).toBeTruthy();
      }

      const fieldset = root.querySelector('fieldset') as HTMLFieldSetElement;
      const legend = fieldset.querySelector('legend');
      expect(fieldset).toBeTruthy();
      expect(legend?.textContent?.trim()).toContain('Niveaux concernés');

      component.onSubmit();
      fixture.detectChanges();

      expect(fieldset.getAttribute('aria-invalid')).toBe('true');
      expect(fieldset.getAttribute('aria-describedby')).toBe('doc-levels-error');
      expect(root.querySelector('#doc-levels-error')?.textContent?.trim()).toBe(
        'Sélectionnez au moins un niveau.'
      );
    });
  });
});
