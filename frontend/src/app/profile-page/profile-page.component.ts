import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthStateService } from '../auth/auth-state.service';
import { authErrorMessage } from '../auth/auth-errors';
import { matchFields } from '../auth/match-fields.validator';
import { AuthUser } from '../models/auth.model';

@Component({
  selector: 'app-profile-page',
  imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './profile-page.component.html',
})
export class ProfilePageComponent {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  protected readonly auth = inject(AuthStateService);

  protected readonly profileForm = new FormGroup({
    username: new FormControl(this.auth.user()?.username ?? '', {
      nonNullable: true,
      validators: [
        Validators.required,
        Validators.minLength(3),
        Validators.maxLength(30),
        Validators.pattern(/^[A-Za-z0-9_.-]+$/),
      ],
    }),
  });

  protected readonly passwordForm = new FormGroup(
    {
      currentPassword: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
      newPassword: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.minLength(8), Validators.maxLength(72)],
      }),
      confirm: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    },
    { validators: matchFields('newPassword', 'confirm') },
  );

  protected readonly profileMessage = signal<string | null>(null);
  protected readonly profileError = signal<string | null>(null);
  protected readonly passwordMessage = signal<string | null>(null);
  protected readonly passwordError = signal<string | null>(null);

  constructor() {
    // the stored copy may be stale: show what the server has now
    this.auth.refreshProfile().subscribe({
      next: (user) => this.profileForm.controls.username.setValue(user.username),
      error: () => this.profileError.set('Could not load your profile.'),
    });
  }

  protected saveProfile(): void {
    if (this.profileForm.invalid) {
      this.profileForm.markAllAsTouched();
      return;
    }
    this.profileMessage.set(null);
    this.profileError.set(null);
    this.http.put<AuthUser>('/api/auth/me', this.profileForm.getRawValue()).subscribe({
      next: (user) => {
        this.auth.updateUser(user);
        this.profileMessage.set('Profile saved.');
      },
      error: (err: unknown) => this.profileError.set(authErrorMessage(err, 'Could not save your profile.')),
    });
  }

  protected changePassword(): void {
    if (this.passwordForm.invalid) {
      this.passwordForm.markAllAsTouched();
      return;
    }
    const { currentPassword, newPassword } = this.passwordForm.getRawValue();
    this.passwordMessage.set(null);
    this.passwordError.set(null);
    this.http.put<void>('/api/auth/me/password', { currentPassword, newPassword }).subscribe({
      next: () => {
        this.passwordForm.reset();
        this.passwordMessage.set('Password changed.');
      },
      error: (err: unknown) =>
        this.passwordError.set(authErrorMessage(err, 'Could not change your password.')),
    });
  }

  protected signOut(): void {
    this.auth.signOut();
    void this.router.navigateByUrl('/');
  }
}
