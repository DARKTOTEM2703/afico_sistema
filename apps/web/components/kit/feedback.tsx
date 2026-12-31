import type { UseQueryResult } from "@tanstack/react-query";
import { AlertCircle, CheckCircle2, RefreshCw } from "lucide-react";
import type { ReactNode } from "react";
import type { LoanStatus, PaymentStatus } from "@/lib/types/api.types";
import { Button } from "./controls";

const TONES = {
  good: "bg-emerald-500/15 text-emerald-800 dark:text-emerald-300",
  warning: "bg-amber-500/20 text-amber-900 dark:text-amber-300",
  alert: "bg-orange-500/20 text-orange-900 dark:text-orange-300",
  bad: "bg-rose-500/15 text-rose-800 dark:text-rose-300",
  neutral: "bg-muted text-foreground",
};
export type Tone = keyof typeof TONES;

export function Badge({ tone = "neutral", children }: { tone?: Tone; children: ReactNode }) {
  return (
    <span className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-medium whitespace-nowrap ${TONES[tone]}`}>
      {children}
    </span>
  );
}

export const DELINQUENCY: Record<PaymentStatus, [Tone, string]> = {
  AL_CORRIENTE: ["good", "Al corriente"],
  ATRASADO: ["warning", "Atraso reciente"],
  MUY_ATRASADO: ["alert", "Requiere seguimiento"],
  PROLONGADO: ["bad", "Morosidad prolongada"],
};

/** Semáforo de cobranza (RN-02). El texto acompaña siempre al color. */
export function DelinquencyBadge({ status, days = 0 }: { status: PaymentStatus; days?: number }) {
  const [tone, label] = DELINQUENCY[status];
  return (
    <Badge tone={tone}>
      {label}
      {days > 0 && ` · ${days} ${days === 1 ? "día" : "días"}`}
    </Badge>
  );
}

const CLOSED: Partial<Record<LoanStatus, [Tone, string]>> = {
  PAID: ["neutral", "Liquidado"],
  ROLLED_OVER: ["neutral", "Refinanciado"],
  CANCELLED: ["neutral", "Cancelado"],
  PENDING: ["neutral", "Pendiente"],
};

export function LoanBadge({ loan }: { loan: { status: LoanStatus; paymentStatus: PaymentStatus; daysOverdue: number } }) {
  const closed = CLOSED[loan.status];
  if (closed) return <Badge tone={closed[0]}>{closed[1]}</Badge>;
  return <DelinquencyBadge status={loan.paymentStatus} days={loan.daysOverdue} />;
}

export function Alert({ tone = "error", children }: { tone?: "error" | "success" | "warning"; children: ReactNode }) {
  const styles = {
    error: "border-destructive/40 bg-destructive/10 text-destructive",
    success: "border-emerald-500/40 bg-emerald-500/10 text-emerald-800 dark:text-emerald-300",
    warning: "border-amber-500/40 bg-amber-500/10 text-amber-900 dark:text-amber-300",
  }[tone];
  const Icon = tone === "success" ? CheckCircle2 : AlertCircle;
  return (
    <div role={tone === "error" ? "alert" : "status"} className={`flex items-start gap-2 rounded-lg border px-4 py-3 text-sm ${styles}`}>
      <Icon className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
      <div className="min-w-0">{children}</div>
    </div>
  );
}

const Notice = ({ children, role }: { children: ReactNode; role?: string }) => (
  <div role={role} className="p-10 text-center text-sm text-muted-foreground">
    {children}
  </div>
);

/** Cargando, error con reintento, vacío o datos: una falla nunca se muestra como si no hubiera información. */
export function QueryState<T>({
  query,
  loading,
  empty,
  isEmpty,
  children,
}: {
  query: UseQueryResult<T>;
  loading: string;
  empty?: ReactNode;
  isEmpty?: (data: T) => boolean;
  children: (data: T) => ReactNode;
}) {
  if (query.data !== undefined) {
    return (
      <>
        {query.isError && (
          <div className="p-4">
            <Alert tone="warning">No se pudo actualizar; ves la última información disponible.</Alert>
          </div>
        )}
        {isEmpty?.(query.data) ? <Notice>{empty}</Notice> : children(query.data)}
      </>
    );
  }
  if (query.isError) {
    return (
      <div role="alert" className="flex flex-col items-center gap-4 p-10 text-center text-sm">
        <p className="text-destructive">{query.error.message}</p>
        <Button variant="outline" onClick={() => query.refetch()} busy={query.isFetching}>
          <RefreshCw className="h-4 w-4" aria-hidden="true" />
          Reintentar
        </Button>
      </div>
    );
  }
  return <Notice role="status">{loading}</Notice>;
}
