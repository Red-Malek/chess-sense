import { FormControl, FormGroup } from '@angular/forms';
import { matchFields } from './match-fields.validator';

describe('matchFields', () => {
  const group = (a: string, b: string) =>
    new FormGroup(
      { password: new FormControl(a), confirm: new FormControl(b) },
      { validators: matchFields('password', 'confirm') },
    );

  it('accepts equal values', () => {
    expect(group('secret-pass', 'secret-pass').valid).toBe(true);
  });

  it('reports different values', () => {
    expect(group('secret-pass', 'other').hasError('fieldsMismatch')).toBe(true);
  });

  it('says nothing while one field is empty', () => {
    expect(group('secret-pass', '').hasError('fieldsMismatch')).toBe(false);
  });
});
