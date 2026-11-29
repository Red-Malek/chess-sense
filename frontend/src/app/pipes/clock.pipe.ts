import { Pipe, PipeTransform } from '@angular/core';

/** Formats a number of seconds as mm:ss, or h:mm:ss from one hour on. */
@Pipe({ name: 'clock' })
export class ClockPipe implements PipeTransform {
  transform(totalSeconds: number | null | undefined): string {
    const seconds = Math.max(0, Math.floor(totalSeconds ?? 0));
    const hours = Math.floor(seconds / 3600);
    const minutes = String(Math.floor((seconds % 3600) / 60)).padStart(2, '0');
    const rest = String(seconds % 60).padStart(2, '0');
    return hours > 0 ? `${hours}:${minutes}:${rest}` : `${minutes}:${rest}`;
  }
}
