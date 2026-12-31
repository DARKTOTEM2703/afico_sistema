"use client";

import { useQuery } from "@tanstack/react-query";
import { SelectField } from "@/components/kit/controls";
import { staffService } from "@/lib/services/staff.service";

export function CollectorSelect({ id, value, name }: { id: string; value?: string | null; name?: string | null }) {
  const collectors = useQuery({ queryKey: ["collectors"], queryFn: staffService.activeCollectors });
  // Un cobrador dado de baja no está en la lista, pero el préstamo sigue siendo suyo hasta reasignarlo
  const inactive = !!value && !!collectors.data && !collectors.data.some((c) => c.id === value);
  return (
    <SelectField
      // El valor inicial solo aplica al montar: se vuelve a montar cuando llegan las opciones
      key={collectors.data ? "listo" : "cargando"}
      id={id}
      label="Cobrador"
      defaultValue={value ?? ""}
      error={collectors.isError ? collectors.error.message : undefined}
    >
      <option value="">Sin asignar</option>
      {inactive && <option value={value}>{name ?? "Cobrador"} (inactivo, reasignar)</option>}
      {collectors.data?.map((collector) => (
        <option key={collector.id} value={collector.id}>
          {collector.fullName}
        </option>
      ))}
    </SelectField>
  );
}
