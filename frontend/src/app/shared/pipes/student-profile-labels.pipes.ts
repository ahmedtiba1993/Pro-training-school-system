import { Pipe, PipeTransform } from '@angular/core';

import { StudentParentResponse } from '../../core/api/model/student-parent-response';
import { StudentResponse } from '../../core/api/model/student-response';

export interface ParentLinkConfig {
  label: string;
  theme: string;
  iconTheme: string;
}

const PARENT_LINK_CONFIGS: Record<StudentParentResponse.LinkEnum, ParentLinkConfig> = {
  FATHER: {
    label: 'Père',
    theme: 'bg-indigo-50/50 border-indigo-100',
    iconTheme: 'bg-white text-indigo-600 border-indigo-200'
  },
  MOTHER: {
    label: 'Mère',
    theme: 'bg-fuchsia-50/30 border-fuchsia-100',
    iconTheme: 'bg-fuchsia-50 text-fuchsia-600 border-fuchsia-100'
  },
  OTHER: {
    label: 'Autre tuteur',
    theme: 'bg-slate-50 border-slate-200',
    iconTheme: 'bg-white text-slate-600 border-slate-200'
  }
};

const MENTION_LABELS: Record<string, string> = {
  TRES_BIEN: 'Très Bien',
  BIEN: 'Bien',
  ASSEZ_BIEN: 'Assez Bien',
  PASSABLE: 'Passable'
};

const RESIDENCE_LABELS: Record<StudentResponse.ResidenceEnum, string> = {
  WITH_BOTH_PARENTS: 'Avec les deux parents',
  WITH_FATHER_ONLY: 'Avec le père uniquement',
  WITH_MOTHER_ONLY: 'Avec la mère uniquement',
  WITH_RELATIVES: 'Avec des proches'
};

const PARENTS_SITUATION_LABELS: Record<StudentResponse.ParentsSituationEnum, string> = {
  LIVING_TOGETHER: 'Vivent ensemble',
  SEPARATED: 'Séparés / Divorcés',
  FATHER_DECEASED: 'Père décédé',
  MOTHER_DECEASED: 'Mère décédée',
  BOTH_DECEASED: 'Les deux décédés'
};

@Pipe({
  name: 'parentLinkConfig',
  standalone: true
})
export class ParentLinkConfigPipe implements PipeTransform {
  transform(link: StudentParentResponse.LinkEnum | string | undefined | null): ParentLinkConfig {
    if (!link) {
      return {
        label: 'Autre',
        theme: 'bg-slate-50 border-slate-200',
        iconTheme: 'bg-white text-slate-600 border-slate-200'
      };
    }

    return (
      PARENT_LINK_CONFIGS[link as StudentParentResponse.LinkEnum] ?? {
        label: link,
        theme: 'bg-slate-50 border-slate-200',
        iconTheme: 'bg-white text-slate-600 border-slate-200'
      }
    );
  }
}

@Pipe({
  name: 'mentionLabel',
  standalone: true
})
export class MentionLabelPipe implements PipeTransform {
  transform(mention: string | undefined | null): string {
    if (!mention) return '-';
    return MENTION_LABELS[mention] ?? mention;
  }
}

@Pipe({
  name: 'studentResidence',
  standalone: true
})
export class StudentResidencePipe implements PipeTransform {
  transform(residence: StudentResponse.ResidenceEnum | string | undefined | null): string {
    if (!residence) return 'Non précisé';
    return RESIDENCE_LABELS[residence as StudentResponse.ResidenceEnum] ?? residence;
  }
}

@Pipe({
  name: 'parentsSituation',
  standalone: true
})
export class ParentsSituationPipe implements PipeTransform {
  transform(situation: StudentResponse.ParentsSituationEnum | string | undefined | null): string {
    if (!situation) return 'Non précisée';
    return PARENTS_SITUATION_LABELS[situation as StudentResponse.ParentsSituationEnum] ?? situation;
  }
}
