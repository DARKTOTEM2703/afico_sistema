"use client";

import { useQuery } from "@tanstack/react-query";
import { SelectField } from "@/components/kit/controls";
import { staffService } from "@/lib/services/staff.service";

export function CollectorSelect({ id, value }: { id: string; value?: string | null }) {
  const collectors = useQuery({ queryKey: ["collectors"], queryFn: staffService.activeCollectors });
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
      {collectors.data?.map((collector) => (
        <option key={collector.id} value={collector.id}>
          {collector.fullName}
        </option>
      ))}
    </SelectField>
  );
}
