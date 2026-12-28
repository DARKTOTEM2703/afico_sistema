/** Roles tal como los devuelve la API. */
export type UserRole = "ADMIN" | "GERENTE" | "OPERADOR" | "COBRADOR" | "CLIENT";

export interface SessionUser {
  id: string;
  email: string;
  fullName: string;
  role: UserRole;
  requiresPasswordChange: boolean;
}

export interface AuthResponse {
  success: boolean;
  message: string;
  token: string;
  refreshToken: string;
  user: SessionUser;
}
