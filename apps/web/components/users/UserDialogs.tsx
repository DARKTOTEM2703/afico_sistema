"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";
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

function useSave<T, R>(mutationFn: (input: T) => Promise<R>, onSaved: (result: R) => void) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn,
    onSuccess: async (result) => {
      await queryClient.invalidateQueries({ queryKey: ["users"] });
      await queryClient.invalidateQueries({ queryKey: ["collectors"] });
      onSaved(result);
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
  const [access, setAccess] = useState("link");
  const [notInvited, setNotInvited] = useState<string | null>(null);
  const save = useSave(staffService.createUser, (user) =>
    user.invitationSent === false ? setNotInvited(user.fullName) : onClose()
  );
  const errors = fieldErrors(save.error);
  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    save.mutate({
      fullName: text(data, "fullName") ?? "",
      email: text(data, "email") ?? "",
      phoneNumber: text(data, "phoneNumber"),
      role: text(data, "role") as UserRole,
      password: access === "password" ? String(data.get("password")) : undefined,
    });
  };
  if (notInvited) {
    return (
      <Dialog title="Usuario creado sin invitación" onClose={onClose}>
        <div className="space-y-4">
          <Alert tone="warning">
            La cuenta de {notInvited} ya existe, pero el correo no salió. Edítala para enviar otro enlace o asignar una contraseña temporal.
          </Alert>
          <div className="flex justify-end">
            <Button onClick={onClose} autoFocus>Entendido</Button>
          </div>
        </div>
      </Dialog>
    );
  }
  return (
    <Dialog title="Nuevo usuario" onClose={onClose}>
      <form onSubmit={handleSubmit} className="space-y-4">
        {save.isError && <Alert>{save.error.message}</Alert>}
        <TextField id="fullName" label="Nombre completo" required maxLength={100} autoFocus autoComplete="off" error={errors.fullName} />
        <div className="grid gap-4 sm:grid-cols-2">
          <TextField id="email" label="Correo" type="email" required autoComplete="off" error={errors.email} />
          <TextField id="phoneNumber" label="Teléfono" type="tel" maxLength={20} autoComplete="off" error={errors.phoneNumber} />
          <SelectField id="role" label="Rol" required defaultValue="COBRADOR">{roleOptions}</SelectField>
          <SelectField id="access" label="Acceso" required value={access} onChange={(event) => setAccess(event.target.value)}>
            <option value="link">Enviar enlace por correo</option>
            <option value="password">Asignar contraseña temporal</option>
          </SelectField>
          {access === "password" && (
            <TextField id="password" label="Contraseña temporal" required error={errors.password} {...temporaryPassword} />
          )}
        </div>
        <p className="text-xs text-muted-foreground">
          {access === "password"
            ? "Al entrar por primera vez, la persona tendrá que elegir su propia contraseña."
            : "Recibirá un enlace para crear su contraseña. Vence en 24 horas."}
        </p>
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
  const link = useMutation({ mutationFn: () => staffService.sendAccessLink(user.id) });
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
        {user.status === "ACTIVE" && (
          <div className="space-y-2">
            <Button variant="outline" busy={link.isPending} onClick={() => link.mutate()}>Enviar enlace para crear contraseña</Button>
            {link.isSuccess && <Alert tone="success">Enlace enviado a {user.email}. Vence en 24 horas.</Alert>}
            {link.isError && <Alert>{link.error.message}</Alert>}
          </div>
        )}
        <Actions busy={save.isPending} label="Guardar cambios" onClose={onClose} />
      </form>
    </Dialog>
  );
}
