import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { TeacherRooms, RoomType } from './rooms';
import { RoomControllerService, RoomSimpleResponse } from '../../../../core/api';

describe('TeacherRooms', () => {
  let component: TeacherRooms;
  let fixture: ComponentFixture<TeacherRooms>;
  let roomServiceMock: any;

  const mockRooms: RoomSimpleResponse[] = [
    {
      id: 1,
      code: 'R101',
      name: 'Salle Informatique 1',
      emplacement: 'Bloc A, 1er étage',
      capacity: 25,
      type: RoomSimpleResponse.TypeEnum.ComputerLab
    },
    {
      id: 2,
      code: 'R102',
      name: 'Salle Cours 2',
      emplacement: 'Bloc B, RDC',
      capacity: 35,
      type: RoomSimpleResponse.TypeEnum.Classroom
    },
    {
      id: 3,
      code: 'R103',
      name: 'Atelier Mécanique',
      emplacement: 'Bloc C, RDC',
      capacity: 15,
      type: RoomSimpleResponse.TypeEnum.Workshop
    }
  ];

  beforeEach(async () => {
    roomServiceMock = {
      getActiveRoomsSimple: vi.fn().mockReturnValue(of({ success: true, data: mockRooms }))
    };

    await TestBed.configureTestingModule({
      imports: [TeacherRooms],
      providers: [
        { provide: RoomControllerService, useValue: roomServiceMock }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(TeacherRooms);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create and load active rooms from getActiveRoomsSimple', () => {
    expect(component).toBeTruthy();
    expect(roomServiceMock.getActiveRoomsSimple).toHaveBeenCalled();
    expect(component.isLoading()).toBe(false);
    expect(component.rooms().length).toBe(3);
    expect(component.totalRoomsCount()).toBe(3);
    expect(component.computerLabsCount()).toBe(1);
    expect(component.standardClassroomsCount()).toBe(1);
    expect(component.totalCapacity()).toBe(75);
  });

  it('should filter rooms according to searchQuery', () => {
    component.searchQuery.set('informatique');
    expect(component.filteredRooms().length).toBe(1);
    expect(component.filteredRooms()[0].code).toBe('R101');

    component.searchQuery.set('Bloc B');
    expect(component.filteredRooms().length).toBe(1);
    expect(component.filteredRooms()[0].name).toBe('Salle Cours 2');

    component.searchQuery.set('inexistant');
    expect(component.filteredRooms().length).toBe(0);
  });

  it('should filter rooms according to selectedType', () => {
    component.selectedType.set(RoomType.WORKSHOP);
    expect(component.filteredRooms().length).toBe(1);
    expect(component.filteredRooms()[0].code).toBe('R103');

    component.selectedType.set(RoomType.COMPUTER_LAB);
    expect(component.filteredRooms().length).toBe(1);
    expect(component.filteredRooms()[0].code).toBe('R101');
  });

  it('should display error message when getActiveRoomsSimple fails', () => {
    roomServiceMock.getActiveRoomsSimple.mockReturnValue(throwError(() => new Error('API Error')));
    component.loadRooms();

    expect(component.isLoading()).toBe(false);
    expect(component.errorMessage()).toBeTruthy();
    expect(component.rooms().length).toBe(0);
  });
});
