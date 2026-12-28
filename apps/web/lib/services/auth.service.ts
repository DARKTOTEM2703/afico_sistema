import { session } from "@/lib/session";
import type { AuthResponse, SessionUser } from "@/lib/types/auth.types";
import apiService from "./api.service";

async function login(email: string, password: string): Promise<SessionUser> {
  const auth = await apiService.public.post<AuthResponse>("/auth/login", { email: email.trim(), password });
  if (auth.user.role === "CLIENT") {
    throw new Error("Los clientes entran con su enlace personal. Pídelo a tu cobrador o a la oficina.");
  }
  session.save(auth);
  return auth.user;
}

export const authService = {
  login,

  async logout(): Promise<void> {
    const refreshToken = session.refreshToken();
    session.clear();
    if (refreshToken) {
      // La sesión local ya se cerró; si falla la red, el token caduca solo en el servidor
      await apiService.public.post("/auth/logout", { refreshToken }).catch(() => undefined);
    }
  },

  /** Cambiar la contraseña cierra todas las sesiones, así que se abre una nueva con la clave recién creada. */
  async changePassword(email: string, currentPassword: string, newPassword: string): Promise<SessionUser> {
    await apiService.post("/auth/change-password-authenticated", { currentPassword, newPassword });
    return login(email, newPassword);
  },

  /** Activación de cuenta desde el enlace del correo. */
  activate: (token: string, newPassword: string) =>
    apiService.public.post<void>("/auth/change-password", { token, newPassword }),
};

export default authService;
