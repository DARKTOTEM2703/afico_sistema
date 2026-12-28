"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Check, Copy } from "lucide-react";
import { useState } from "react";
import { Button, TextField } from "@/components/kit/controls";
import { Alert } from "@/components/kit/feedback";
import { Dialog } from "@/components/kit/layout";
import { dateTime } from "@/lib/format";
import { clientService } from "@/lib/services/client.service";
import type { Client } from "@/lib/types/api.types";

export function PortalLinkDialog({ client, onClose }: { client: Client; onClose: () => void }) {
  const queryClient = useQueryClient();
  const refresh = () => queryClient.invalidateQueries({ queryKey: ["clients"] });
  const [copied, setCopied] = useState(false);

  const create = useMutation({ mutationFn: () => clientService.createPortalLink(client.id), onSuccess: refresh });
  const revoke = useMutation({
    mutationFn: () => clientService.revokePortalLink(client.id),
    onSuccess: async () => {
      await refresh();
      onClose();
    },
  });
  const error = create.error ?? revoke.error;
  const active = client.portalLinkExpiresAt && !create.data;

  const copy = async (url: string) => {
    try {
      await navigator.clipboard.writeText(url);
      setCopied(true);
    } catch {
      document.querySelector<HTMLInputElement>("#portal-url")?.select();
    }
  };

  return (
    <Dialog title={`Portal de ${client.fullName}`} onClose={onClose}>
      <div className="space-y-4 text-sm">
        {error && <Alert>{error.message}</Alert>}
        <p className="text-muted-foreground">
          Con este enlace el cliente consulta su saldo, sus pagos y su código QR sin contraseña. Quien lo tenga puede
          verlos, así que envíalo solo a esa persona.
        </p>
        {active && (
          <Alert tone="warning">
            Ya hay un enlace vigente hasta el {dateTime(client.portalLinkExpiresAt)}. Si creas otro, el anterior dejará de
            funcionar.
          </Alert>
        )}
        {create.data && (
          <>
            <Alert tone="success">Enlace listo. Cópialo ahora: por seguridad no se vuelve a mostrar.</Alert>
            <TextField id="portal-url" label="Enlace" required readOnly value={create.data.url} hint={`Vence el ${dateTime(create.data.expiresAt)}.`} />
          </>
        )}
        <div className="flex flex-wrap justify-end gap-2 pt-2">
          {client.portalLinkExpiresAt && (
            <Button variant="outline" onClick={() => revoke.mutate()} busy={revoke.isPending}>
              Desactivar enlace
            </Button>
          )}
          {create.data ? (
            <Button onClick={() => copy(create.data.url)}>
              {copied ? <Check className="h-4 w-4" aria-hidden="true" /> : <Copy className="h-4 w-4" aria-hidden="true" />}
              <span aria-live="polite">{copied ? "Copiado" : "Copiar enlace"}</span>
            </Button>
          ) : (
            <Button onClick={() => create.mutate()} busy={create.isPending}>
              {active ? "Crear uno nuevo" : "Crear enlace"}
            </Button>
          )}
        </div>
      </div>
    </Dialog>
  );
}
