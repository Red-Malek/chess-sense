import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/** Group validator: the two named controls must hold the same value (e.g. password confirmation). */
export function matchFields(field: string, confirmation: string): ValidatorFn {
  return (group: AbstractControl): ValidationErrors | null => {
    const a = group.get(field)?.value;
    const b = group.get(confirmation)?.value;
    return a && b && a !== b ? { fieldsMismatch: true } : null;
  };
}
