import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { Room, RoomStatus, RoomType } from './room';
import { RoomControllerService } from '../../../../core/api';
import { ToastService } from '../../../../shared/services/toast.service';

describe('Room', () => {
  let component: Room;
  let fixture: ComponentFixture<Room>;
  let roomServiceMock: any;
  let toastServiceMock: any;

  beforeEach(async () => {
    roomServiceMock = {
      getRoomStatusStats: vi.fn().mockReturnValue(of({
        success: true,
        data: { activeCount: 5, draftCount: 2, maintenanceCount: 1, totalCount: 8, totalOperationalCount: 6 }
      })),
      getAllRooms: vi.fn().mockReturnValue(of({
        success: true,
        data: [
          { id: 1, code: 'R101', name: 'Salle 101', emplacement: 'Bloc A', capacity: 30, type: RoomType.CLASSROOM, status: RoomStatus.ACTIVE }
        ]
      })),
      createRoom: vi.fn().mockReturnValue(of({ success: true, message: 'ROOM_ROOM_CREATED_SUCCESSFULLY', data: 1 })),
      updateRoom: vi.fn().mockReturnValue(of({ success: true, message: 'ROOM_ROOM_UPDATED_SUCCESSFULLY', data: 1 })),
      deleteRoom: vi.fn().mockReturnValue(of({ success: true, message: 'ROOM_ROOM_DELETED_SUCCESSFULLY' })),
      activateRoom: vi.fn().mockReturnValue(of({ success: true, message: 'ROOM_ROOM_ACTIVATED_SUCCESSFULLY' })),
      putRoomInMaintenance: vi.fn().mockReturnValue(of({ success: true, message: 'ROOM_ROOM_PUT_IN_MAINTENANCE_SUCCESSFULLY' })),
      archiveRoom: vi.fn().mockReturnValue(of({ success: true, message: 'ROOM_ROOM_ARCHIVED_SUCCESSFULLY' }))
    };

    toastServiceMock = {
      success: vi.fn(),
      error: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [Room],
      providers: [
        { provide: RoomControllerService, useValue: roomServiceMock },
        { provide: ToastService, useValue: toastServiceMock }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(Room);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create and load rooms via getAllRooms', () => {
    expect(component).toBeTruthy();
    expect(roomServiceMock.getAllRooms).toHaveBeenCalled();
    expect(component.rooms().length).toBe(1);
    expect(component.rooms()[0].code).toBe('R101');
  });

  it('should validate that code is required in roomForm', () => {
    component.openModal();
    component.roomForm.patchValue({
      code: '',
      name: 'Salle Test',
      emplacement: 'Bloc B',
      capacity: 20
    });
    expect(component.roomForm.invalid).toBe(true);
    expect(component.roomForm.controls.code.errors?.['required']).toBeTruthy();

    component.roomForm.controls.code.setValue('SALLE-01');
    expect(component.roomForm.valid).toBe(true);
  });

  it('should validate capacity and string length constraints in roomForm', () => {
    component.openModal();
    const form = component.roomForm;

    // Test capacity > 2000
    form.controls.capacity.setValue(2001);
    expect(form.controls.capacity.errors?.['max']).toBeTruthy();

    // Test capacity < 1
    form.controls.capacity.setValue(0);
    expect(form.controls.capacity.errors?.['min']).toBeTruthy();

    form.controls.capacity.setValue(50);
    expect(form.controls.capacity.errors).toBeNull();

    // Test code max length (50)
    form.controls.code.setValue('A'.repeat(51));
    expect(form.controls.code.errors?.['maxlength']).toBeTruthy();

    form.controls.code.setValue('A'.repeat(50));
    expect(form.controls.code.errors).toBeNull();

    // Test name max length (100)
    form.controls.name.setValue('A'.repeat(101));
    expect(form.controls.name.errors?.['maxlength']).toBeTruthy();

    form.controls.name.setValue('A'.repeat(100));
    expect(form.controls.name.errors).toBeNull();

    // Test emplacement max length (255)
    form.controls.emplacement.setValue('A'.repeat(256));
    expect(form.controls.emplacement.errors?.['maxlength']).toBeTruthy();

    form.controls.emplacement.setValue('A'.repeat(255));
    expect(form.controls.emplacement.errors).toBeNull();
  });

  it('should call createRoom without status and display success message', () => {
    component.openModal();
    component.roomForm.setValue({
      code: 'R102',
      name: 'Salle 102',
      emplacement: 'Bloc B',
      capacity: 25,
      type: RoomType.CLASSROOM
    });

    component.handleFormSubmit();

    expect(roomServiceMock.createRoom).toHaveBeenCalledWith({
      code: 'R102',
      name: 'Salle 102',
      emplacement: 'Bloc B',
      capacity: 25,
      type: RoomType.CLASSROOM
    });
    expect(toastServiceMock.success).toHaveBeenCalledWith('La salle a été créée avec succès.');
  });

  it('should open and close delete modal', () => {
    const draftRoom = {
      id: 99,
      code: 'R-DRAFT',
      name: 'Salle Projet',
      emplacement: 'Bloc C',
      capacity: 15,
      type: RoomType.WORKSHOP,
      status: RoomStatus.DRAFT
    };

    component.openDeleteModal(draftRoom);
    expect(component.isDeleteModalOpen()).toBe(true);
    expect(component.roomToDelete()).toEqual(draftRoom);

    component.closeDeleteModal();
    expect(component.isDeleteModalOpen()).toBe(false);
    expect(component.roomToDelete()).toBeNull();
  });

  it('should call deleteRoom when delete is confirmed and show success toast', () => {
    const draftRoom = {
      id: 99,
      code: 'R-DRAFT',
      name: 'Salle Projet',
      emplacement: 'Bloc C',
      capacity: 15,
      type: RoomType.WORKSHOP,
      status: RoomStatus.DRAFT
    };

    component.openDeleteModal(draftRoom);
    component.confirmDelete();

    expect(roomServiceMock.deleteRoom).toHaveBeenCalledWith(99);
    expect(toastServiceMock.success).toHaveBeenCalledWith('La salle a été supprimée avec succès.');
    expect(component.isDeleteModalOpen()).toBe(false);
    expect(component.roomToDelete()).toBeNull();
  });

  it('should open and close activate modal', () => {
    const maintenanceRoom = {
      id: 88,
      code: 'R-MAINT',
      name: 'Salle Réparation',
      emplacement: 'Bloc D',
      capacity: 20,
      type: RoomType.CLASSROOM,
      status: RoomStatus.MAINTENANCE
    };

    component.openActivateModal(maintenanceRoom);
    expect(component.isActivateModalOpen()).toBe(true);
    expect(component.roomToActivate()).toEqual(maintenanceRoom);

    component.closeActivateModal();
    expect(component.isActivateModalOpen()).toBe(false);
    expect(component.roomToActivate()).toBeNull();
  });

  it('should call activateRoom when activation is confirmed and show success toast', () => {
    const draftRoom = {
      id: 77,
      code: 'R-DRAFT',
      name: 'Salle Brouillon',
      emplacement: 'Bloc E',
      capacity: 25,
      type: RoomType.CLASSROOM,
      status: RoomStatus.DRAFT
    };

    component.openActivateModal(draftRoom);
    component.confirmActivate();

    expect(roomServiceMock.activateRoom).toHaveBeenCalledWith(77);
    expect(toastServiceMock.success).toHaveBeenCalledWith('La salle a été activée avec succès.');
    expect(component.isActivateModalOpen()).toBe(false);
    expect(component.roomToActivate()).toBeNull();
  });

  it('should open and close maintenance modal', () => {
    const activeRoom = {
      id: 55,
      code: 'R-ACT',
      name: 'Salle Active',
      emplacement: 'Bloc A',
      capacity: 30,
      type: RoomType.CLASSROOM,
      status: RoomStatus.ACTIVE
    };

    component.openMaintenanceModal(activeRoom);
    expect(component.isMaintenanceModalOpen()).toBe(true);
    expect(component.roomToMaintenance()).toEqual(activeRoom);

    component.closeMaintenanceModal();
    expect(component.isMaintenanceModalOpen()).toBe(false);
    expect(component.roomToMaintenance()).toBeNull();
  });

  it('should call putRoomInMaintenance when maintenance is confirmed and show success toast', () => {
    const activeRoom = {
      id: 55,
      code: 'R-ACT',
      name: 'Salle Active',
      emplacement: 'Bloc A',
      capacity: 30,
      type: RoomType.CLASSROOM,
      status: RoomStatus.ACTIVE
    };

    component.openMaintenanceModal(activeRoom);
    component.confirmMaintenance();

    expect(roomServiceMock.putRoomInMaintenance).toHaveBeenCalledWith(55);
    expect(toastServiceMock.success).toHaveBeenCalledWith('La salle a été mise en maintenance avec succès.');
    expect(component.isMaintenanceModalOpen()).toBe(false);
    expect(component.roomToMaintenance()).toBeNull();
  });

  it('should open and close archive modal', () => {
    const maintenanceRoom = {
      id: 66,
      code: 'R-MAINT-2',
      name: 'Salle Maintenance',
      emplacement: 'Bloc B',
      capacity: 25,
      type: RoomType.WORKSHOP,
      status: RoomStatus.MAINTENANCE
    };

    component.openArchiveModal(maintenanceRoom);
    expect(component.isArchiveModalOpen()).toBe(true);
    expect(component.roomToArchive()).toEqual(maintenanceRoom);

    component.closeArchiveModal();
    expect(component.isArchiveModalOpen()).toBe(false);
    expect(component.roomToArchive()).toBeNull();
  });

  it('should call archiveRoom when archive is confirmed and show success toast', () => {
    const maintenanceRoom = {
      id: 66,
      code: 'R-MAINT-2',
      name: 'Salle Maintenance',
      emplacement: 'Bloc B',
      capacity: 25,
      type: RoomType.WORKSHOP,
      status: RoomStatus.MAINTENANCE
    };

    component.openArchiveModal(maintenanceRoom);
    component.confirmArchive();

    expect(roomServiceMock.archiveRoom).toHaveBeenCalledWith(66);
    expect(toastServiceMock.success).toHaveBeenCalledWith('La salle a été archivée avec succès.');
    expect(component.isArchiveModalOpen()).toBe(false);
    expect(component.roomToArchive()).toBeNull();
  });

  it('should render archived banner and hide edit button for ARCHIVED room', () => {
    const archivedRoom = {
      id: 99,
      code: 'R-ARCH-1',
      name: 'Salle Archivee',
      emplacement: 'Bloc C',
      capacity: 15,
      type: RoomType.CLASSROOM,
      status: RoomStatus.ARCHIVED
    };

    component.rooms.set([archivedRoom]);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Cet espace est archivé définitivement');
    expect(compiled.textContent).not.toContain('Espace pleinement opérationnel et disponible');

    const editBtn = compiled.querySelector('button[title="Modifier"]');
    expect(editBtn).toBeNull();
    component.openEditModal(archivedRoom);
    expect(component.isEditModalOpen()).toBe(false);
  });

  it('should translate backend error codes correctly into French toasts', () => {
    const activeRoom = {
      id: 55,
      code: 'R-ACT',
      name: 'Salle Active',
      emplacement: 'Bloc A',
      capacity: 30,
      type: RoomType.CLASSROOM,
      status: RoomStatus.ACTIVE
    };

    // Test business error on putRoomInMaintenance
    roomServiceMock.putRoomInMaintenance.mockReturnValue(
      throwError(() => ({ error: { message: 'ROOM_CANNOT_SET_MAINTENANCE_NON_ACTIVE' } }))
    );

    component.openMaintenanceModal(activeRoom);
    component.confirmMaintenance();

    expect(toastServiceMock.error).toHaveBeenCalledWith('Seule une salle active peut être mise en maintenance.');

    // Test field validation error (array of errors) handled via handleBackendError
    (component as any).handleBackendError(
      { error: { errors: [{ field: 'capacity', message: 'ROOM_CAPACITY_EXCEEDS_MAXIMUM_LIMIT' }] } },
      'Erreur'
    );
    expect(toastServiceMock.error).toHaveBeenCalledWith('La capacité ne peut pas dépasser 2000 places.');
  });

  it('should manage isLoading signal during refreshDashboard and show toast on load failure', () => {
    expect(component.isLoading()).toBe(false);

    roomServiceMock.getAllRooms.mockReturnValue(
      throwError(() => ({ error: { message: 'ROOM_NOT_FOUND' } }))
    );
    component.refreshDashboard();

    expect(component.isLoading()).toBe(false);
    expect(toastServiceMock.error).toHaveBeenCalledWith('Salle introuvable.');
  });

  it('should close open modals when handleEscape is invoked', () => {
    const testRoom = {
      id: 1,
      code: 'R101',
      name: 'Salle 1',
      emplacement: 'Bloc A',
      capacity: 30,
      type: RoomType.CLASSROOM,
      status: RoomStatus.ACTIVE
    };

    component.openModal();
    expect(component.isModalOpen()).toBe(true);
    component.handleEscape();
    expect(component.isModalOpen()).toBe(false);

    component.openEditModal(testRoom);
    expect(component.isEditModalOpen()).toBe(true);
    component.handleEscape();
    expect(component.isEditModalOpen()).toBe(false);

    component.openDeleteModal(testRoom);
    expect(component.isDeleteModalOpen()).toBe(true);
    component.handleEscape();
    expect(component.isDeleteModalOpen()).toBe(false);

    component.openActivateModal(testRoom);
    expect(component.isActivateModalOpen()).toBe(true);
    component.handleEscape();
    expect(component.isActivateModalOpen()).toBe(false);

    component.openMaintenanceModal(testRoom);
    expect(component.isMaintenanceModalOpen()).toBe(true);
    component.handleEscape();
    expect(component.isMaintenanceModalOpen()).toBe(false);

    component.openArchiveModal(testRoom);
    expect(component.isArchiveModalOpen()).toBe(true);
    component.handleEscape();
    expect(component.isArchiveModalOpen()).toBe(false);
  });
});
