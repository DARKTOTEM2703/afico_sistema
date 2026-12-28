"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import type { FormEvent } from "react";
import { Button, SelectField, TextField } from "@/components/kit/controls";
import { Alert } from "@/components/kit/feedback";
import { Dialog } from "@/components/kit/layout";
import { fieldErrors, text } from "@/lib/forms";
import { ROLE_LABELS, STAFF_ROLES } from "@/lib/roles";
import { staffService } from "@/lib/services/staff.service";
import type { StaffUser } from "@/lib/types/api.types";
import type { UserRole } from "@/lib/types/auth.types";

const roleOptions = STAFF_ROLES.map((role) => (
  <option key={role} value={role}>
    {ROLE_LABELS[role]}
  </option>
));

function useSave<T>(mutationFn: (input: T) => Promise<unknown>, onClose: () => void) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["users"] });
      await queryClient.invalidateQueries({ queryKey: ["collectors"] });
      onClose();
    },
  });
}

const Actions = ({ busy, label, onClose }: { busy: boolean; label: string; onClose: () => void }) => (
  <div className="flex justify-end gap-2 pt-2">
    <Button variant="outline" onClick={onClose}>Cancelar</Button>
    <Button type="submit" busy={busy}>{label}</Button>
  </div>
);

const temporaryPassword = { type: "password", autoComplete: "new-password", minLength: 8, maxLength: 72 };

export function CreateUserDialog({ onClose }: { onClose: () => void }) {
  const save = useSave(staffService.createUser, onClose);
  const errors = fieldErrors(save.error);
  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    save.mutate({
      fullName: text(data, "fullName") ?? "",
      email: text(data, "email") ?? "",
      phoneNumber: text(data, "phoneNumber"),
      role: text(data, "role") as UserRole,
      password: String(data.get("password")),
    });
  };
  return (
    <Dialog title="Nuevo usuario" onClose={onClose}>
      <form onSubmit={handleSubmit} className="space-y-4">
        {save.isError && <Alert>{save.error.message}</Alert>}
        <TextField id="fullName" label="Nombre completo" required autoFocus autoComplete="off" error={errors.fullName} />
        <div className="grid gap-4 sm:grid-cols-2">
          <TextField id="email" label="Correo" type="email" required autoComplete="off" error={errors.email} />
          <TextField id="phoneNumber" label="Teléfono" type="tel" autoComplete="off" error={errors.phoneNumber} />
          <SelectField id="role" label="Rol" required defaultValue="COBRADOR">{roleOptions}</SelectField>
          <TextField id="password" label="Contraseña temporal" required error={errors.password} {...temporaryPassword} />
        </div>
        <p className="text-xs text-muted-foreground">Al entrar por primera vez, la persona tendrá que elegir su propia contraseña.</p>
        <Actions busy={save.isPending} label="Crear usuario" onClose={onClose} />
      </form>
    </Dialog>
  );
}

interface Changes {
  role: UserRole;
  status: StaffUser["status"];
  password?: string;
}

export function EditUserDialog({ user, onClose }: { user: StaffUser; onClose: () => void }) {
  const save = useSave(async ({ role, status, password }: Changes) => {
    if (role !== user.role) await staffService.setRole(user.id, role);
    if (status !== user.status) await staffService.setStatus(user.id, status);
    if (password) await staffService.setPassword(user.id, password);
  }, onClose);
  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    save.mutate({
      role: text(data, "role") as UserRole,
      status: text(data, "status") as StaffUser["status"],
      password: String(data.get("password")) || undefined,
    });
  };
  return (
    <Dialog title={user.fullName} onClose={onClose}>
      <form onSubmit={handleSubmit} className="space-y-4">
        {save.isError && <Alert>{save.error.message}</Alert>}
        <div className="grid gap-4 sm:grid-cols-2">
          <SelectField id="role" label="Rol" required defaultValue={user.role}>{roleOptions}</SelectField>
          <SelectField id="status" label="Estado" required defaultValue={user.status}>
            <option value="ACTIVE">Activo</option>
            <option value="INACTIVE">Inactivo</option>
            <option value="SUSPENDED">Suspendido</option>
          </SelectField>
        </div>
        <TextField id="password" label="Nueva contraseña temporal" hint="Déjala vacía para no cambiarla." {...temporaryPassword} />
        <p className="text-xs text-muted-foreground">Cualquiera de estos cambios cierra las sesiones abiertas de la persona.</p>
        <Actions busy={save.isPending} label="Guardar cambios" onClose={onClose} />
      </form>
    </Dialog>
  );
}
