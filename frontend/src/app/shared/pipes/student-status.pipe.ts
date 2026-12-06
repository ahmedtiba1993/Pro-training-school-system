import { Pipe, PipeTransform } from '@angular/core';

import { StudentListResponse } from '../../core/api/model/student-list-response';
import { StudentResponse } from '../../core/api/model/student-response';

export interface StudentStatusConfig {
  label: string;
  classes: string;
  icon: 'check' | 'clock' | 'alert' | 'x' | 'award' | 'help';
}

const STUDENT_STATUS_CONFIGS: Record<StudentResponse.StatusEnum, StudentStatusConfig> = {
  ACTIVE: {
    label: 'Actif',
    classes: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    icon: 'check'
  },
  PROSPECT: {
    label: 'Pré-inscrit',
    classes: 'bg-blue-50 text-blue-700 border-blue-200',
    icon: 'clock'
  },
  SUSPENDED: {
    label: 'Suspendu',
    classes: 'bg-rose-50 text-rose-700 border-rose-200',
    icon: 'alert'
  },
  DROPPED_OUT: {
    label: 'Abandon',
    classes: 'bg-orange-50 text-orange-700 border-orange-200',
    icon: 'x'
  },
  ALUMNI: {
    label: 'Diplômé',
    classes: 'bg-purple-50 text-purple-700 border-purple-200',
    icon: 'award'
  }
};

@Pipe({
  name: 'studentStatus',
  standalone: true
})
export class StudentStatusPipe implements PipeTransform {
  transform(
    status: StudentResponse.StatusEnum | StudentListResponse.StatusEnum | string | undefined | null
  ): StudentStatusConfig {
    if (!status) {
      return {
        label: 'Inconnu',
        classes: 'bg-slate-50 text-slate-700 border-slate-200',
        icon: 'help'
      };
    }

    return (
      STUDENT_STATUS_CONFIGS[status as StudentResponse.StatusEnum] ?? {
        label: status,
        classes: 'bg-slate-50 text-slate-700 border-slate-200',
        icon: 'help'
      }
    );
  }
}
