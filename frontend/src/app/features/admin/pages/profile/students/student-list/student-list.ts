import {Component, inject, OnInit, signal} from '@angular/core';
import {DatePipe, NgClass} from '@angular/common';
import {RouterLink} from '@angular/router';

import {StudentControllerService} from '../../../../../../core/api/api/student-controller.service';
import {StudentListResponse} from '../../../../../../core/api/model/student-list-response';
import {PaginationComponent} from '../../../../../../shared/components/pagination/pagination';
import {InitialsPipe} from '../../../../../../shared/pipes/initials.pipe';
import {StudentStatusPipe} from '../../../../../../shared/pipes/student-status.pipe';

@Component({
  selector: 'app-student-list',
  standalone: true,
  imports: [DatePipe, NgClass, PaginationComponent, RouterLink, InitialsPipe, StudentStatusPipe],
  templateUrl: './student-list.html',
  styleUrl: './student-list.css'
})
export class StudentList implements OnInit {
  private studentService = inject(StudentControllerService);

  // --- STATE (SIGNALS) ---
  students = signal<StudentListResponse[]>([]);
  isLoading = signal<boolean>(false);
  activeStudentsCount = signal<number>(0);

  // --- FILTERS ---
  searchKeyword = signal<string>('');
  selectedStatus = signal<StudentListResponse.StatusEnum | ''>('');

  // --- PAGINATION ---
  currentPage = signal<number>(0);
  pageSize = signal<number>(6);
  totalElements = signal<number>(0);

  ngOnInit(): void {
    this.fetchStudents();
    this.fetchActiveStudentsCount();
  }

  // --- FILTER INPUT HANDLING ---

  updateKeyword(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.searchKeyword.set(input.value);
  }

  updateStatus(event: Event): void {
    const select = event.target as HTMLSelectElement;
    const validStatuses = Object.values(StudentListResponse.StatusEnum) as string[];
    const value = validStatuses.includes(select.value)
      ? (select.value as StudentListResponse.StatusEnum)
      : '';
    this.selectedStatus.set(value);
  }

  applyFilters(): void {
    this.currentPage.set(0);
    this.fetchStudents();
  }

  resetFilters(): void {
    this.searchKeyword.set('');
    this.selectedStatus.set('');
    this.currentPage.set(0);
    this.fetchStudents();
  }

  fetchStudents(): void {
    this.isLoading.set(true);

    const keywordParam =
      this.searchKeyword().trim() !== '' ? this.searchKeyword().trim() : undefined;
    const statusParam = this.selectedStatus() || undefined;

    this.studentService
      .getStudentsPaginated(this.currentPage(), this.pageSize(), keywordParam, statusParam)
      .subscribe({
        next: response => {
          const pageData = response.data;
          if (pageData) {
            this.students.set(pageData.content || []);
            this.totalElements.set(response?.data?.totalElements || 0);
          }
          this.isLoading.set(false);
        },
        error: err => {
          console.error('Error fetching students', err);
          this.isLoading.set(false);
        }
      });
  }

  fetchActiveStudentsCount(): void {
    this.studentService.countActiveStudents().subscribe({
      next: response => {
        if (response.data !== undefined) {
          this.activeStudentsCount.set(response.data);
        }
      },
      error: err => {
        console.error('Error fetching statistics', err);
      }
    });
  }

  onPageChange(newPage: number) {
    this.currentPage.set(newPage);
    this.fetchStudents();
  }
}
