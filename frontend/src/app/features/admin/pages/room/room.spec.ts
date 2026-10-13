import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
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
      getRoomStatusStats: vi.fn().mockReturnValue(of({ success: true, data: { activeCount: 5, maintenanceCount: 1, totalOperationalCount: 6 } })),
      getAllRooms: vi.fn().mockReturnValue(of({
        success: true,
        data: {
          content: [
            { id: 1, code: 'R101', name: 'Salle 101', emplacement: 'Bloc A', capacity: 30, type: RoomType.CLASSROOM, status: RoomStatus.ACTIVE }
          ],
          totalElements: 1,
          pageNumber: 0,
          pageSize: 1000
        }
      })),
      createRoom: vi.fn().mockReturnValue(of({ success: true, message: 'ROOM_ROOM_CREATED_SUCCESSFULLY', data: 1 })),
      updateRoom: vi.fn().mockReturnValue(of({ success: true, message: 'ROOM_ROOM_UPDATED_SUCCESSFULLY', data: 1 })),
      changeRoomStatus: vi.fn().mockReturnValue(of({ success: true, message: 'ROOM_ROOM_STATUS_CHANGED_SUCCESSFULLY' }))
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

  it('should create and load rooms via getAllRooms with pageable', () => {
    expect(component).toBeTruthy();
    expect(roomServiceMock.getAllRooms).toHaveBeenCalledWith({ page: 0, size: 1000 });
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

  it('should call createRoom with code and display success message', () => {
    component.openModal();
    component.roomForm.setValue({
      code: 'R102',
      name: 'Salle 102',
      emplacement: 'Bloc B',
      capacity: 25,
      type: RoomType.CLASSROOM,
      status: RoomStatus.ACTIVE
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
});
