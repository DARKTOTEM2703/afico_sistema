"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { Plus } from "lucide-react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { Button, SearchField, Segmented } from "@/components/kit/controls";
import { LoanBadge, QueryState } from "@/components/kit/feedback";
import { Card, DataTable, PageHeader, Pagination } from "@/components/kit/layout";
import { LoanDialog } from "@/components/loans/LoanDialog";
import { FREQUENCY_LABELS, day, money } from "@/lib/format";
import { useDebounced } from "@/lib/hooks/useDebounced";
import { loanService } from "@/lib/services/loan.service";

const PAGE_SIZE = 20;
const FILTERS = [
  { value: "ACTIVE", label: "Activos" },
  { value: "LATE", label: "Con atraso" },
  { value: "PAID", label: "Liquidados" },
  { value: "ALL", label: "Todos" },
] as const;
type Filter = (typeof FILTERS)[number]["value"];

function Loans() {
  const router = useRouter();
  const clientId = useSearchParams().get("cliente") ?? undefined;
  const [filter, setFilter] = useState<Filter>(clientId ? "ALL" : "ACTIVE");
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(0);
  const [creating, setCreating] = useState(false);
  const term = useDebounced(search.trim());

  const loans = useQuery({
    queryKey: ["loans", "list", clientId, filter, term, page],
    queryFn: () =>
      loanService.list({
        clientId,
        search: term,
        overdue: filter === "LATE",
        // "Activos" son todos los que se están cobrando, también los marcados como vencidos
        status: filter === "ACTIVE" ? "OPEN" : filter === "PAID" ? filter : undefined,
        page,
        size: PAGE_SIZE,
      }),
    placeholderData: keepPreviousData,
  });

  return (
    <div className="space-y-6">
      <PageHeader title="Préstamos" subtitle="Consulta la cartera y otorga créditos.">
        <Button onClick={() => setCreating(true)}>
          <Plus className="h-4 w-4" aria-hidden="true" />
          Nuevo préstamo
        </Button>
      </PageHeader>

      <Card className="overflow-hidden">
        <div className="flex flex-col gap-3 border-b border-border p-4 lg:flex-row lg:items-center lg:justify-between">
          <Segmented
            label="Filtrar por estado"
            options={FILTERS}
            value={filter}
            onChange={(value) => {
              setFilter(value);
              setPage(0);
            }}
          />
          {clientId ? (
            <Button variant="outline" onClick={() => router.replace("/admin/prestamos")}>
              Quitar filtro de cliente
            </Button>
          ) : (
            <div className="lg:w-80">
              <SearchField
                id="loan-search"
                label="Buscar por código o cliente"
                value={search}
                onChange={(value) => {
                  setSearch(value);
                  setPage(0);
                }}
              />
            </div>
          )}
        </div>
        <QueryState
          query={loans}
          loading="Cargando préstamos…"
          isEmpty={(result) => result.items.length === 0}
          empty="No hay préstamos con estos filtros."
        >
          {(result) => (
            <>
              <DataTable
                label="Préstamos"
                rows={result.items}
                rowKey={(l) => l.id}
                columns={[
                  {
                    header: "Préstamo",
                    cell: (l) => (
                      <Link href={`/admin/prestamos/${l.id}`} className="font-medium underline underline-offset-4">
                        {l.loanCode}
                      </Link>
                    ),
                  },
                  { header: "Cliente", cell: (l) => l.clientName },
                  { header: "Cobrador", cell: (l) => l.collectorName ?? "Sin asignar" },
                  { header: "Cuota", numeric: true, cell: (l) => `${money(l.paymentAmount)} · ${FREQUENCY_LABELS[l.paymentFrequency] ?? l.paymentFrequency}` },
                  { header: "Saldo", numeric: true, cell: (l) => money(l.balance) },
                  { header: "Próximo pago", cell: (l) => (["ACTIVE", "OVERDUE", "DEFAULTED"].includes(l.status) ? day(l.nextPaymentDate) : "—") },
                  { header: "Estado", cell: (l) => <LoanBadge loan={l} /> },
                ]}
              />
              <Pagination page={page} size={PAGE_SIZE} total={result.total} onChange={setPage} />
            </>
          )}
        </QueryState>
      </Card>
      {creating && <LoanDialog onClose={() => setCreating(false)} />}
    </div>
  );
}

export default function AdminPrestamosPage() {
  return (
    <Suspense>
      <Loans />
    </Suspense>
  );
}
