"use client";

import { useEffect, useState } from "react";
import apiService from "@/lib/services/api.service";
import { Search, Link2, Check } from "lucide-react";

interface ClientItem {
  id: string | number;
  clientCode?: string;
  fullName: string;
  phone?: string;
  email?: string;
  address?: string;
  status?: string;
  magicLinkToken?: string | null;
}

export default function AdminClientesPage() {
  const [clients, setClients] = useState<ClientItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState("");
  const [copiedId, setCopiedId] = useState<string | number | null>(null);

  useEffect(() => {
    apiService
      .get<ClientItem[]>("/clients")
      .then((rows) => setClients(Array.isArray(rows) ? rows : []))
      .catch(() => setClients([]))
      .finally(() => setLoading(false));
  }, []);

  const filtered = clients.filter((c) => {
    const q = search.trim().toLowerCase();
    if (!q) return true;
    return (
      c.fullName.toLowerCase().includes(q) ||
      (c.clientCode || "").toLowerCase().includes(q) ||
      (c.phone || "").toLowerCase().includes(q)
    );
  });

  const copyPortalLink = async (client: ClientItem) => {
    if (!client.magicLinkToken) return;
    const url = `${window.location.origin}/portal?token=${client.magicLinkToken}`;
    await navigator.clipboard.writeText(url);
    setCopiedId(client.id);
    setTimeout(() => setCopiedId(null), 2000);
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight text-foreground md:text-3xl">
          Clientes
        </h1>
        <p className="mt-1 text-sm text-muted-foreground">
          Directorio de clientes y enlaces de acceso al portal.
        </p>
      </div>

      <div className="overflow-hidden rounded-xl border border-border bg-card shadow-xs">
        <div className="border-b border-border p-4">
          <label htmlFor="client-search" className="sr-only">
            Buscar cliente
          </label>
          <div className="relative max-w-sm">
            <Search className="pointer-events-none absolute top-2.5 left-3 h-4 w-4 text-muted-foreground" />
            <input
              id="client-search"
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Buscar nombre, código o teléfono..."
              className="w-full rounded-lg border border-input bg-background py-2 pr-3 pl-9 text-sm text-foreground placeholder:text-muted-foreground"
            />
          </div>
        </div>

        {loading ? (
          <div role="status" className="p-10 text-center text-sm text-muted-foreground">
            Cargando clientes...
          </div>
        ) : filtered.length === 0 ? (
          <div className="p-10 text-center text-sm text-muted-foreground">
            No se encontraron clientes.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-border bg-muted/50 text-xs font-medium text-muted-foreground">
                <tr>
                  <th className="px-5 py-3">Nombre</th>
                  <th className="px-5 py-3">Teléfono</th>
                  <th className="px-5 py-3">Dirección</th>
                  <th className="px-5 py-3">Estado</th>
                  <th className="px-5 py-3 text-right">Portal cliente</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {filtered.map((c) => (
                  <tr key={c.id} className="hover:bg-muted/40">
                    <td className="px-5 py-3.5 font-medium text-foreground">{c.fullName}</td>
                    <td className="px-5 py-3.5 text-muted-foreground tabular-nums">
                      {c.phone || "-"}
                    </td>
                    <td className="px-5 py-3.5 text-muted-foreground">{c.address || "-"}</td>
                    <td className="px-5 py-3.5">
                      <span className="rounded-full bg-emerald-500/15 px-2.5 py-0.5 text-xs font-medium text-emerald-500">
                        {c.status || "ACTIVE"}
                      </span>
                    </td>
                    <td className="px-5 py-3.5 text-right">
                      {c.magicLinkToken ? (
                        <button
                          type="button"
                          onClick={() => copyPortalLink(c)}
                          className="inline-flex items-center gap-1.5 rounded-lg border border-border px-3 py-1.5 text-xs font-medium text-foreground hover:bg-muted"
                        >
                          {copiedId === c.id ? (
                            <>
                              <Check className="h-3.5 w-3.5 text-emerald-500" />
                              <span>Copiado</span>
                            </>
                          ) : (
                            <>
                              <Link2 className="h-3.5 w-3.5 text-accent" />
                              <span>Copiar enlace</span>
                            </>
                          )}
                        </button>
                      ) : (
                        <span className="text-xs text-muted-foreground">Sin token</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
