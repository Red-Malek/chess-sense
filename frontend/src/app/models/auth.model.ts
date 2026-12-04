export type Role = 'PLAYER' | 'ADMIN';

/** The signed-in user's profile (GET /api/auth/me). */
export interface AuthUser {
  id: number;
  username: string;
  email: string;
  role: Role;
  createdAt: string;
}

/** Response of POST /api/auth/login and /api/auth/register. */
export interface AuthResponse {
  accessToken: string;
  tokenType: 'Bearer';
  expiresAt: string;
  user: AuthUser;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  username: string;
  email: string;
  password: string;
}
