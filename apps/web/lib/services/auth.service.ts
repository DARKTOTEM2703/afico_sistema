import { endSession, session, withSessionLock } from "@/lib/session";
import type { SessionUser } from "@/lib/types/auth.types";
import apiService from "./api.service";

function login(email: string, password: string): Promise<SessionUser> {
  return withSessionLock(async () => {
    const { user } = await apiService.post<{ user: SessionUser }>("/auth/login", { email: email.trim(), password });
    if (user.role === "CLIENT") {
      throw new Error("Los clientes entran con su enlace personal. Pídelo a tu cobrador o a la oficina.");
    }
    session.save(user);
    return user;
  });
}

export const authService = {
  login,

  logout: endSession,

  /** Cambiar la contraseña cierra todas las sesiones, así que se abre una nueva con la clave recién creada. */
  async changePassword(email: string, currentPassword: string, newPassword: string): Promise<SessionUser> {
    await apiService.post("/auth/change-password-authenticated", { currentPassword, newPassword });
    return login(email, newPassword);
  },

  /** Pide el enlace para crear otra contraseña. La respuesta es igual exista o no la cuenta. */
  forgotPassword: (email: string) => apiService.public.post<void>("/auth/forgot-password", { email: email.trim() }),

  /** Activación de cuenta o nueva contraseña desde el enlace del correo. */
  activate: (token: string, newPassword: string) =>
    apiService.public.post<void>("/auth/change-password", { token, newPassword }),
};

export default authService;
