import { Pipe, PipeTransform } from '@angular/core';
import { DatePipe, registerLocaleData } from '@angular/common';
import fr from '@angular/common/locales/fr';
registerLocaleData(fr, 'fr-CI');

/** Les LocalDateTime de l’API sont des heures murales Africa/Abidjan (UTC+0). */
@Pipe({name: 'ivoireDate', standalone: true})
export class IvoireDatePipe implements PipeTransform {
  private readonly formatter = new DatePipe('fr-CI');
  transform(value: string | number | Date | null | undefined, format = 'mediumDate'): string | null {
    if (value == null || value === '') return null;
    const instant = typeof value === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(value)
      ? `${value}T00:00:00Z`
      : typeof value === 'string' && /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(?::\d{2}(?:\.\d+)?)?$/.test(value)
        ? `${value}Z` : value;
    return this.formatter.transform(instant, format, '+0000');
  }
}
