import { Component, inject, OnInit, signal } from '@angular/core';
import { DatePipe, NgClass } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { StudentControllerService } from '../../../../../../core/api/api/student-controller.service';
import { StudentResponse } from '../../../../../../core/api/model/student-response';
import { InitialsPipe } from '../../../../../../shared/pipes/initials.pipe';
import { StudentStatusPipe } from '../../../../../../shared/pipes/student-status.pipe';
import {
  MentionLabelPipe,
  ParentLinkConfigPipe,
  ParentsSituationPipe,
  StudentResidencePipe
} from '../../../../../../shared/pipes/student-profile-labels.pipes';

@Component({
  selector: 'app-student-detail',
  standalone: true,
  imports: [
    DatePipe,
    NgClass,
    RouterLink,
    InitialsPipe,
    StudentStatusPipe,
    ParentLinkConfigPipe,
    MentionLabelPipe,
    StudentResidencePipe,
    ParentsSituationPipe
  ],
  templateUrl: './student-detail.html',
  styleUrl: './student-detail.css'
})
export class StudentDetail implements OnInit {
  private route = inject(ActivatedRoute);
  private studentService = inject(StudentControllerService);

  // Signals
  student = signal<StudentResponse | null>(null);
  isLoading = signal<boolean>(true);

  ngOnInit(): void {
    // Get ID from URL
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.fetchStudentDetails(Number(id));
    }
  }

  fetchStudentDetails(id: number): void {
    this.isLoading.set(true);

    this.studentService.getStudentById(id).subscribe({
      next: response => {
        if (response.data) {
          this.student.set(response.data);
        }
        this.isLoading.set(false);
      },
      error: err => {
        console.error('Error retrieving student details', err);
        this.isLoading.set(false);
      }
    });
  }
}
