import { Loader2, Search } from "lucide-react";
import type { ComponentProps, ReactNode } from "react";

const VARIANTS = {
  primary: "bg-primary text-primary-foreground hover:opacity-90",
  outline: "border border-border bg-card text-foreground hover:bg-muted",
  danger: "bg-destructive text-destructive-foreground hover:opacity-90",
};

/** También sirve para dar aspecto de botón a un enlace. */
export const buttonClass = (variant: keyof typeof VARIANTS = "primary", className = "") =>
  `inline-flex min-h-10 items-center justify-center gap-2 rounded-lg px-4 py-2 text-sm font-semibold transition-colors disabled:cursor-not-allowed disabled:opacity-60 ${VARIANTS[variant]} ${className}`;

export function Button({
  variant,
  busy = false,
  className,
  children,
  disabled,
  type = "button",
  ...props
}: ComponentProps<"button"> & { variant?: keyof typeof VARIANTS; busy?: boolean }) {
  return (
    <button type={type} disabled={disabled || busy} className={buttonClass(variant, className)} {...props}>
      {busy && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
      {children}
    </button>
  );
}

/** text-base en móvil: iOS acerca la pantalla si la letra del campo mide menos de 16 px. */
export const inputClass =
  "block min-h-11 w-full rounded-lg border border-input bg-background px-3.5 py-2 text-base text-foreground placeholder:text-muted-foreground user-invalid:border-destructive aria-invalid:border-destructive sm:text-sm";

interface FieldProps {
  id: string;
  label: string;
  hint?: string;
  error?: string;
  className?: string;
  /** Los filtros no son datos por capturar: no llevan la marca "(opcional)". */
  filter?: boolean;
}

function Wrapper({ id, label, hint, error, className = "", filter, required, children }: FieldProps & { required?: boolean; children: ReactNode }) {
  return (
    <div className={`space-y-1.5 ${className}`}>
      <label htmlFor={id} className="block text-sm font-medium text-foreground">
        {label}
        {!required && !filter && <span className="font-normal text-muted-foreground"> (opcional)</span>}
      </label>
      {hint && (
        <p id={`${id}-hint`} className="text-xs text-muted-foreground">
          {hint}
        </p>
      )}
      {children}
      {error && (
        <p id={`${id}-error`} className="text-sm text-destructive">
          Error: {error}
        </p>
      )}
    </div>
  );
}

const described = ({ id, hint, error }: FieldProps) => ({
  id,
  name: id,
  "aria-invalid": error ? true : undefined,
  "aria-describedby": [hint && `${id}-hint`, error && `${id}-error`].filter(Boolean).join(" ") || undefined,
});

export function TextField({ id, label, hint, error, className, filter, ...input }: FieldProps & Omit<ComponentProps<"input">, "id">) {
  return (
    <Wrapper {...{ id, label, hint, error, className, filter }} required={input.required}>
      <input
        {...described({ id, label, hint, error })}
        className={inputClass}
        // La rueda del ratón cambiaría el importe sin avisar
        onWheel={input.type === "number" ? (event) => event.currentTarget.blur() : undefined}
        {...input}
      />
    </Wrapper>
  );
}

export function SelectField({
  id,
  label,
  hint,
  error,
  className,
  children,
  ...select
}: FieldProps & Omit<ComponentProps<"select">, "id">) {
  return (
    <Wrapper {...{ id, label, hint, error, className }} required={select.required}>
      <select {...described({ id, label, hint, error })} className={inputClass} {...select}>
        {children}
      </select>
    </Wrapper>
  );
}

export function SearchField({ id, label, value, onChange }: { id: string; label: string; value: string; onChange: (value: string) => void }) {
  return (
    <search className="relative block max-w-sm">
      <label htmlFor={id} className="sr-only">
        {label}
      </label>
      <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-muted-foreground" aria-hidden="true" />
      <input
        id={id}
        type="search"
        value={value}
        autoComplete="off"
        spellCheck={false}
        onChange={(event) => onChange(event.target.value)}
        placeholder={label}
        className={`${inputClass} pl-9`}
      />
    </search>
  );
}

export function Segmented<T extends string>({
  label,
  options,
  value,
  onChange,
}: {
  label: string;
  options: readonly { value: T; label: string }[];
  value: T;
  onChange: (value: T) => void;
}) {
  return (
    <div role="group" aria-label={label} className="inline-flex flex-wrap rounded-lg border border-border bg-card p-1">
      {options.map((option) => (
        <button
          key={option.value}
          type="button"
          aria-pressed={value === option.value}
          onClick={() => onChange(option.value)}
          className={`min-h-9 rounded-md px-3 py-1.5 text-xs font-medium transition-colors ${
            value === option.value ? "bg-primary text-primary-foreground" : "text-muted-foreground hover:text-foreground"
          }`}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}
