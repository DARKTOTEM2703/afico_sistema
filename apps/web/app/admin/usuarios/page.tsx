"use client";

import { useQuery } from "@tanstack/react-query";
import { UserPlus } from "lucide-react";
import { useState } from "react";
import { Button } from "@/components/kit/controls";
import { Badge, QueryState } from "@/components/kit/feedback";
import { Card, DataTable, PageHeader } from "@/components/kit/layout";
import { CreateUserDialog, EditUserDialog } from "@/components/users/UserDialogs";
import { dateTime } from "@/lib/format";
import { useAuth } from "@/lib/hooks/useAuth";
import { ROLE_LABELS } from "@/lib/roles";
import { staffService } from "@/lib/services/staff.service";
import type { StaffUser } from "@/lib/types/api.types";

const STATUS = {
  ACTIVE: ["good", "Activo"],
  INACTIVE: ["neutral", "Inactivo"],
  SUSPENDED: ["bad", "Suspendido"],
  DELETED: ["neutral", "Eliminado"],
} as const;

export default function AdminUsuariosPage() {
  const { user: me } = useAuth();
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState<StaffUser | null>(null);
  const users = useQuery({ queryKey: ["users"], queryFn: staffService.users });

  return (
    <div className="space-y-6">
      <PageHeader title="Usuarios" subtitle="Personal de oficina y cobradores.">
        <Button onClick={() => setCreating(true)}>
          <UserPlus className="h-4 w-4" aria-hidden="true" />
          Nuevo usuario
        </Button>
      </PageHeader>
      <Card className="overflow-hidden">
        <QueryState query={users} loading="Cargando usuarios…" isEmpty={(rows) => rows.length === 0} empty="No hay usuarios.">
          {(rows) => (
            <DataTable
              label="Usuarios"
              rows={rows}
              rowKey={(u) => u.id}
              columns={[
                {
                  header: "Nombre",
                  cell: (u) => (
                    <span>
                      <span className="block font-medium">{u.fullName}</span>
                      <span className="text-xs break-all text-muted-foreground">{u.email}</span>
                    </span>
                  ),
                },
                { header: "Rol", cell: (u) => ROLE_LABELS[u.role] },
                { header: "Estado", cell: (u) => <Badge tone={STATUS[u.status][0]}>{STATUS[u.status][1]}</Badge> },
                { header: "Último acceso", cell: (u) => dateTime(u.lastLogin) },
                {
                  header: "Acciones",
                  cell: (u) =>
                    u.id === me?.id ? (
                      <span className="text-xs text-muted-foreground">Tu cuenta</span>
                    ) : (
                      <Button variant="outline" aria-label={`Editar a ${u.fullName}`} onClick={() => setEditing(u)}>Editar</Button>
                    ),
                },
              ]}
            />
          )}
        </QueryState>
      </Card>
      {creating && <CreateUserDialog onClose={() => setCreating(false)} />}
      {editing && <EditUserDialog user={editing} onClose={() => setEditing(null)} />}
    </div>
  );
}
