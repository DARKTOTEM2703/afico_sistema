import type { CollectorOption, CollectorPosition, CreatedUser, StaffUser } from "@/lib/types/api.types";
import type { UserRole } from "@/lib/types/auth.types";
import apiService from "./api.service";

export interface NewUser {
  fullName: string;
  email: string;
  phoneNumber?: string;
  /** Temporal. Sin ella, la persona recibe un correo para crear la suya. */
  password?: string;
  role: UserRole;
}

export const staffService = {
  users: () => apiService.get<StaffUser[]>("/users"),
  createUser: (user: NewUser) => apiService.post<CreatedUser>("/users", user),
  sendAccessLink: (id: string) => apiService.post<void>(`/users/${id}/access-link`),
  setRole: (id: string, role: UserRole) => apiService.put<void>(`/users/${id}/role`, { role }),
  setStatus: (id: string, status: StaffUser["status"]) => apiService.put<void>(`/users/${id}/status`, { status }),
  setPassword: (id: string, newPassword: string) => apiService.put<void>(`/users/${id}/password`, { newPassword }),

  activeCollectors: async () => {
    const rows = await apiService.get<{ data: CollectorOption }[]>("/collectors/active");
    return rows.map((row) => row.data);
  },
  positions: () => apiService.get<CollectorPosition[]>("/gps/collectors"),
  reportPosition: (latitude: number, longitude: number, accuracy?: number) =>
    apiService.post<void>("/gps/location", { latitude, longitude, accuracy }),
};
