"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { LocateFixed } from "lucide-react";
import { useState, type FormEvent } from "react";
import { Button, SelectField, TextField } from "@/components/kit/controls";
import { Alert } from "@/components/kit/feedback";
import { Dialog } from "@/components/kit/layout";
import { fieldErrors, number, text } from "@/lib/forms";
import { currentPosition } from "@/lib/geolocation";
import { clientService } from "@/lib/services/client.service";
import type { Client, ClientInput } from "@/lib/types/api.types";

function readForm(data: FormData): ClientInput {
  return {
    fullName: text(data, "fullName") ?? "",
    phone: (text(data, "phone") ?? "").replace(/[\s()-]/g, ""),
    address: text(data, "address") ?? "",
    email: text(data, "email"),
    city: text(data, "city"),
    state: text(data, "state"),
    latitude: number(data, "latitude"),
    longitude: number(data, "longitude"),
    identificationNumber: text(data, "identificationNumber"),
    notes: text(data, "notes"),
    status: text(data, "status") as Client["status"] | undefined,
  };
}

export function ClientDialog({ client, onClose }: { client?: Client; onClose: () => void }) {
  const queryClient = useQueryClient();
  const [position, setPosition] = useState({ latitude: client?.latitude, longitude: client?.longitude });
  const [locating, setLocating] = useState(false);
  const [locationError, setLocationError] = useState(false);

  const save = useMutation({
    mutationFn: (input: ClientInput) => (client ? clientService.update(client.id, input) : clientService.create(input)),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["clients"] });
      onClose();
    },
  });
  const errors = fieldErrors(save.error);

  const locate = async () => {
    setLocating(true);
    const found = await currentPosition();
    setLocating(false);
    setLocationError(!found);
    if (found) setPosition({ latitude: Number(found.latitude.toFixed(6)), longitude: Number(found.longitude.toFixed(6)) });
  };

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    save.mutate(readForm(new FormData(event.currentTarget)));
  };

  const coordinate = (axis: "latitude" | "longitude", label: string, limit: number) => (
    <TextField
      id={axis}
      label={label}
      type="number"
      step="any"
      min={-limit}
      max={limit}
      value={position[axis] ?? ""}
      onChange={(event) =>
        setPosition((p) => ({ ...p, [axis]: event.target.value === "" ? undefined : Number(event.target.value) }))
      }
      error={errors[axis]}
    />
  );

  return (
    <Dialog title={client ? `Editar a ${client.fullName}` : "Nuevo cliente"} onClose={onClose}>
      <form onSubmit={handleSubmit} className="space-y-4">
        {save.isError && <Alert>{save.error.message}</Alert>}
        <TextField id="fullName" label="Nombre completo" required maxLength={255} autoComplete="off" autoFocus defaultValue={client?.fullName} error={errors.fullName} />
        <div className="grid gap-4 sm:grid-cols-2">
          <TextField id="phone" label="Teléfono" hint="10 dígitos." type="tel" required autoComplete="off" pattern="\+?[\d\s\(\)\-]{10,20}" title="10 dígitos" defaultValue={client?.phone} error={errors.phone} />
          <TextField id="email" label="Correo" hint="Para avisos." type="email" autoComplete="off" defaultValue={client?.email} error={errors.email} />
        </div>
        <TextField id="address" label="Dirección" required maxLength={500} autoComplete="off" defaultValue={client?.address} error={errors.address} />
        <div className="grid gap-4 sm:grid-cols-2">
          <TextField id="city" label="Ciudad" maxLength={100} autoComplete="off" defaultValue={client?.city} />
          <TextField id="state" label="Entidad" maxLength={100} autoComplete="off" defaultValue={client?.state} />
        </div>

        <fieldset className="space-y-3 rounded-lg border border-border p-4">
          <legend className="px-1 text-sm font-medium">Ubicación del domicilio</legend>
          <p className="text-xs text-muted-foreground">
            Permite trazar la ruta y comprobar que el cobro se hizo a menos de 100 metros.
          </p>
          <div className="grid gap-4 sm:grid-cols-2">
            {coordinate("latitude", "Latitud", 90)}
            {coordinate("longitude", "Longitud", 180)}
          </div>
          <Button variant="outline" onClick={locate} busy={locating}>
            {!locating && <LocateFixed className="h-4 w-4" aria-hidden="true" />}
            Usar mi ubicación actual
          </Button>
          {locationError && <p role="alert" className="text-sm text-destructive">Error: no se pudo obtener la ubicación. Revisa el permiso del navegador.</p>}
        </fieldset>

        <div className="grid gap-4 sm:grid-cols-2">
          <TextField id="identificationNumber" label="Número de identificación" maxLength={50} autoComplete="off" defaultValue={client?.identificationNumber} />
          {client && (
            <SelectField id="status" label="Estado" required defaultValue={client.status}>
              <option value="ACTIVE">Activo</option>
              <option value="INACTIVE">Inactivo</option>
              <option value="SUSPENDED">Suspendido</option>
            </SelectField>
          )}
        </div>
        <TextField id="notes" label="Notas" maxLength={1000} autoComplete="off" defaultValue={client?.notes} />

        <div className="flex justify-end gap-2 pt-2">
          <Button variant="outline" onClick={onClose}>Cancelar</Button>
          <Button type="submit" busy={save.isPending}>{client ? "Guardar cambios" : "Crear cliente"}</Button>
        </div>
      </form>
    </Dialog>
  );
}
