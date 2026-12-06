import { Pipe, PipeTransform } from '@angular/core';

import { TeacherResponse } from '../../core/api/model/teacher-response';

export interface TeacherStatusConfig {
  label: string;
  classes: string;
  icon: string;
}

const TEACHER_STATUS_CONFIGS: Record<TeacherResponse.StatusEnum, TeacherStatusConfig> = {
  ACTIVE: {
    label: 'Actif',
    classes: 'bg-emerald-50 text-emerald-700 border-emerald-100',
    icon: 'M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z'
  },
  ONBOARDING: {
    label: 'En intégration',
    classes: 'bg-blue-50 text-blue-700 border-blue-100',
    icon: 'M13 16h-1v-4h-1m1-4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z'
  },
  ON_LEAVE: {
    label: 'En congé',
    classes: 'bg-amber-50 text-amber-700 border-amber-100',
    icon: 'M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z'
  },
  SUSPENDED: {
    label: 'Suspendu',
    classes: 'bg-rose-50 text-rose-700 border-rose-100',
    icon: 'M18.364 18.364A9 9 0 005.636 5.636m12.728 12.728A9 9 0 015.636 5.636m12.728 12.728L5.636 5.636'
  },
  DEPARTED: {
    label: 'Parti',
    classes: 'bg-slate-100 text-slate-700 border-slate-200',
    icon: 'M17 16l4-4m0 0l-4-4m4 4H7m6 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h4a3 3 0 013 3v1'
  }
};

const TEACHER_CONTRACT_LABELS: Record<TeacherResponse.ContractTypeEnum, string> = {
  CDI: 'CDI',
  CDD: 'CDD',
  FREELANCE: 'Freelance / Vacataire',
  GUEST: 'Invité'
};

const TEACHER_DEGREE_LABELS: Record<TeacherResponse.DegreeEnum, string> = {
  BACHELOR: 'Licence (Bac+3)',
  FOUR_YEAR_BACHELOR: 'Maîtrise (Bac+4)',
  MASTER: 'Master (Bac+5)',
  ENGINEERING_DEGREE: "Diplôme d'Ingénieur",
  DOCTORATE: 'Doctorat'
};

@Pipe({
  name: 'teacherStatus',
  standalone: true
})
export class TeacherStatusPipe implements PipeTransform {
  transform(status: TeacherResponse.StatusEnum | string | undefined | null): TeacherStatusConfig {
    if (!status) {
      return {
        label: 'Inconnu',
        classes: 'bg-slate-100 text-slate-700 border-slate-200',
        icon: ''
      };
    }

    return (
      TEACHER_STATUS_CONFIGS[status as TeacherResponse.StatusEnum] ?? {
        label: status,
        classes: 'bg-slate-100 text-slate-700 border-slate-200',
        icon: ''
      }
    );
  }
}

@Pipe({
  name: 'teacherContract',
  standalone: true
})
export class TeacherContractPipe implements PipeTransform {
  transform(contract: TeacherResponse.ContractTypeEnum | string | undefined | null): string {
    if (!contract) return 'Non renseigné';
    return TEACHER_CONTRACT_LABELS[contract as TeacherResponse.ContractTypeEnum] ?? contract;
  }
}

@Pipe({
  name: 'teacherDegree',
  standalone: true
})
export class TeacherDegreePipe implements PipeTransform {
  transform(degree: TeacherResponse.DegreeEnum | string | undefined | null): string {
    if (!degree) return 'Non renseigné';
    return TEACHER_DEGREE_LABELS[degree as TeacherResponse.DegreeEnum] ?? degree;
  }
}
