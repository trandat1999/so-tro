import { Pipe, PipeTransform } from '@angular/core';
import { formatDisplayDate } from './dates';

/** {{ '2026-11-27' | displayDate }} -> 27/11/2026 */
@Pipe({ name: 'displayDate' })
export class DisplayDatePipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    return formatDisplayDate(value);
  }
}
