import { Pipe, PipeTransform } from '@angular/core';
import { formatVnd } from './vnd';

/** {{ 1500000 | vnd }} -> 1.500.000đ */
@Pipe({ name: 'vnd' })
export class VndPipe implements PipeTransform {
  transform(value: number | string | null | undefined): string {
    return formatVnd(value);
  }
}
