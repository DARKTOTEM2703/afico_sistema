"use client";

import { useState, useRef, useEffect } from "react";
import { Moon, Sun, Accessibility, Contrast, Type, Sparkles } from "lucide-react";
import { usePreferences, type FontScale } from "@/lib/contexts/PreferencesContext";

export function AccessibilityToolbar() {
  const {
    theme,
    highContrast,
    fontScale,
    reducedMotion,
    toggleTheme,
    setHighContrast,
    setFontScale,
    setReducedMotion,
  } = usePreferences();

  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const onDown = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) setOpen(false);
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") setOpen(false);
    };
    document.addEventListener("mousedown", onDown);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("mousedown", onDown);
      document.removeEventListener("keydown", onKey);
    };
  }, []);

  return (
    <div ref={ref} className="relative flex items-center gap-2">
      <button
        type="button"
        onClick={toggleTheme}
        aria-label={theme === "dark" ? "Cambiar a modo claro" : "Cambiar a modo oscuro"}
        aria-pressed={theme === "dark"}
        className="inline-flex h-9 w-9 items-center justify-center rounded-lg border border-border bg-card text-foreground transition-colors hover:bg-muted focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
      >
        {theme === "dark" ? <Sun className="h-4 w-4 text-amber-400" /> : <Moon className="h-4 w-4" />}
      </button>

      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        aria-expanded={open}
        aria-haspopup="dialog"
        aria-label="Opciones de accesibilidad"
        className="inline-flex h-9 items-center gap-1.5 rounded-lg border border-border bg-card px-2.5 text-xs font-medium text-foreground transition-colors hover:bg-muted focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
      >
        <Accessibility className="h-4 w-4 text-accent" />
        <span className="hidden sm:inline">Accesibilidad</span>
      </button>

      {open && (
        <div
          role="dialog"
          aria-label="Configuración de accesibilidad"
          className="absolute top-11 right-0 z-50 w-72 rounded-xl border border-border bg-card p-4 shadow-xl space-y-4"
        >
          <div className="flex items-center justify-between border-b border-border pb-2.5">
            <span className="text-sm font-semibold text-foreground">Accesibilidad</span>
            <span className="text-[11px] text-muted-foreground">WCAG AA</span>
          </div>

          {/* Font Scale */}
          <div className="space-y-2">
            <div className="flex items-center gap-1.5 text-xs font-medium text-muted-foreground">
              <Type className="h-3.5 w-3.5" />
              <span>Tamaño de texto</span>
            </div>
            <div className="grid grid-cols-3 gap-1.5" role="group" aria-label="Tamaño de texto">
              {(
                [
                  { id: "normal", label: "A" },
                  { id: "lg", label: "A+" },
                  { id: "xl", label: "A++" },
                ] as { id: FontScale; label: string }[]
              ).map((item) => (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setFontScale(item.id)}
                  aria-pressed={fontScale === item.id}
                  className={`rounded-md border px-2 py-1.5 text-xs font-semibold transition-colors ${
                    fontScale === item.id
                      ? "border-primary bg-primary text-primary-foreground"
                      : "border-border bg-background text-foreground hover:bg-muted"
                  }`}
                >
                  {item.label}
                </button>
              ))}
            </div>
          </div>

          {/* High Contrast */}
          <button
            type="button"
            role="switch"
            aria-checked={highContrast}
            onClick={() => setHighContrast(!highContrast)}
            className="flex w-full items-center justify-between rounded-lg border border-border p-2.5 text-left hover:bg-muted"
          >
            <div className="flex items-center gap-2">
              <Contrast className="h-4 w-4 text-accent" />
              <div>
                <p className="text-xs font-medium text-foreground">Alto contraste</p>
                <p className="text-[11px] text-muted-foreground">Bordes y texto reforzados</p>
              </div>
            </div>
            <span
              className={`h-5 w-9 rounded-full p-0.5 transition-colors ${
                highContrast ? "bg-emerald-500" : "bg-muted-foreground/30"
              }`}
            >
              <span
                className={`block h-4 w-4 rounded-full bg-white transition-transform ${
                  highContrast ? "translate-x-4" : "translate-x-0"
                }`}
              />
            </span>
          </button>

          {/* Reduced Motion */}
          <button
            type="button"
            role="switch"
            aria-checked={reducedMotion}
            onClick={() => setReducedMotion(!reducedMotion)}
            className="flex w-full items-center justify-between rounded-lg border border-border p-2.5 text-left hover:bg-muted"
          >
            <div className="flex items-center gap-2">
              <Sparkles className="h-4 w-4 text-accent" />
              <div>
                <p className="text-xs font-medium text-foreground">Reducir animaciones</p>
                <p className="text-[11px] text-muted-foreground">Evita transiciones rápidas</p>
              </div>
            </div>
            <span
              className={`h-5 w-9 rounded-full p-0.5 transition-colors ${
                reducedMotion ? "bg-emerald-500" : "bg-muted-foreground/30"
              }`}
            >
              <span
                className={`block h-4 w-4 rounded-full bg-white transition-transform ${
                  reducedMotion ? "translate-x-4" : "translate-x-0"
                }`}
              />
            </span>
          </button>
        </div>
      )}
    </div>
  );
}
