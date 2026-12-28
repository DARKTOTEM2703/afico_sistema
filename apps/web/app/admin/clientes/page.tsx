"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { UserPlus } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { ClientDialog } from "@/components/clients/ClientDialog";
import { PortalLinkDialog } from "@/components/clients/PortalLinkDialog";
import { Button, SearchField, buttonClass } from "@/components/kit/controls";
import { Badge, QueryState } from "@/components/kit/feedback";
import { Card, DataTable, PageHeader, Pagination } from "@/components/kit/layout";
import { useDebounced } from "@/lib/hooks/useDebounced";
import { clientService } from "@/lib/services/client.service";
import type { Client } from "@/lib/types/api.types";

const PAGE_SIZE = 20;
const STATUS = {
  ACTIVE: ["good", "Activo"],
  INACTIVE: ["neutral", "Inactivo"],
  SUSPENDED: ["bad", "Suspendido"],
} as const;

type OpenDialog = { kind: "create" } | { kind: "edit" | "portal"; client: Client } | null;

export default function AdminClientesPage() {
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(0);
  const [dialog, setDialog] = useState<OpenDialog>(null);
  const term = useDebounced(search.trim());
  const clients = useQuery({
    queryKey: ["clients", term, page],
    queryFn: () => clientService.list(term, page, PAGE_SIZE),
    placeholderData: keepPreviousData,
  });
  const close = () => setDialog(null);

  return (
    <div className="space-y-6">
      <PageHeader title="Clientes" subtitle="Datos de contacto, domicilio y acceso al portal.">
        <Button onClick={() => setDialog({ kind: "create" })}>
          <UserPlus className="h-4 w-4" aria-hidden="true" />
          Nuevo cliente
        </Button>
      </PageHeader>

      <Card className="overflow-hidden">
        <div className="border-b border-border p-4">
          <SearchField
            id="client-search"
            label="Buscar por nombre, código o teléfono"
            value={search}
            onChange={(value) => {
              setSearch(value);
              setPage(0);
            }}
          />
        </div>
        <QueryState
          query={clients}
          loading="Cargando clientes…"
          isEmpty={(result) => result.items.length === 0}
          empty={term ? "Ningún cliente coincide con la búsqueda." : "Aún no hay clientes. Crea el primero."}
        >
          {(result) => (
            <>
              <DataTable
                label="Clientes"
                rows={result.items}
                rowKey={(c) => c.id}
                columns={[
                  {
                    header: "Cliente",
                    cell: (c) => (
                      <span>
                        <span className="block font-medium">{c.fullName}</span>
                        <span className="text-xs text-muted-foreground">{c.clientCode}</span>
                      </span>
                    ),
                  },
                  { header: "Teléfono", cell: (c) => <a className="whitespace-nowrap underline underline-offset-4" href={`tel:${c.phone}`}>{c.phone}</a> },
                  { header: "Dirección", cell: (c) => [c.address, c.city].filter(Boolean).join(", ") },
                  { header: "Estado", cell: (c) => <Badge tone={STATUS[c.status][0]}>{STATUS[c.status][1]}</Badge> },
                  {
                    header: "Acciones",
                    cell: (c) => (
                      <div className="flex flex-wrap justify-end gap-2 xl:flex-nowrap xl:justify-start">
                        <Button variant="outline" aria-label={`Editar a ${c.fullName}`} onClick={() => setDialog({ kind: "edit", client: c })}>Editar</Button>
                        <Button variant="outline" aria-label={`Portal de ${c.fullName}`} onClick={() => setDialog({ kind: "portal", client: c })}>Portal</Button>
                        <Link href={`/admin/prestamos?cliente=${c.id}`} aria-label={`Préstamos de ${c.fullName}`} className={buttonClass("outline")}>Préstamos</Link>
                      </div>
                    ),
                  },
                ]}
              />
              <Pagination page={page} size={PAGE_SIZE} total={result.total} onChange={setPage} />
            </>
          )}
        </QueryState>
      </Card>

      {dialog?.kind === "create" && <ClientDialog onClose={close} />}
      {dialog?.kind === "edit" && <ClientDialog client={dialog.client} onClose={close} />}
      {dialog?.kind === "portal" && <PortalLinkDialog client={dialog.client} onClose={close} />}
    </div>
  );
}
