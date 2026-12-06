import { Pipe, PipeTransform } from '@angular/core';

@Pipe({
  name: 'initials',
  standalone: true
})
export class InitialsPipe implements PipeTransform {
  transform(firstName?: string | null, lastName?: string | null): string {
    const f = firstName?.trim() ? firstName.trim().charAt(0).toUpperCase() : '';
    const l = lastName?.trim() ? lastName.trim().charAt(0).toUpperCase() : '';
    return `${f}${l}` || '??';
  }
}
