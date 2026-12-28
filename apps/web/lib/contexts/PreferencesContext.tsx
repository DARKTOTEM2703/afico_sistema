"use client";

import { createContext, useContext, useEffect, useMemo, useSyncExternalStore } from "react";

export type ThemeMode = "light" | "dark";
export type FontScale = "normal" | "lg" | "xl";

interface Preferences {
  theme: ThemeMode;
  highContrast: boolean;
  fontScale: FontScale;
  reducedMotion: boolean;
}

interface PreferencesState extends Preferences {
  toggleTheme: () => void;
  setHighContrast: (v: boolean) => void;
  setFontScale: (v: FontScale) => void;
  setReducedMotion: (v: boolean) => void;
}

const STORAGE_KEY = "afico_a11y_prefs";
const CHANGED = "afico:preferences";
const DEFAULTS: Preferences = { theme: "dark", highContrast: false, fontScale: "normal", reducedMotion: false };

const PreferencesContext = createContext<PreferencesState | null>(null);

function read(raw: string | null | undefined): Preferences {
  try {
    if (raw) return { ...DEFAULTS, ...JSON.parse(raw) };
  } catch {
    // Preferencias dañadas: se usan las de fábrica
  }
  const reducedMotion = raw === null && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  return { ...DEFAULTS, reducedMotion };
}

function subscribe(listener: () => void) {
  window.addEventListener("storage", listener);
  window.addEventListener(CHANGED, listener);
  return () => {
    window.removeEventListener("storage", listener);
    window.removeEventListener(CHANGED, listener);
  };
}

export function PreferencesProvider({ children }: { children: React.ReactNode }) {
  const raw = useSyncExternalStore<string | null | undefined>(
    subscribe,
    () => localStorage.getItem(STORAGE_KEY),
    () => undefined
  );
  const preferences = useMemo(() => read(raw), [raw]);

  useEffect(() => {
    if (raw === undefined) return;
    const root = document.documentElement;
    root.classList.toggle("dark", preferences.theme === "dark");
    root.classList.toggle("high-contrast", preferences.highContrast);
    root.classList.toggle("reduce-motion", preferences.reducedMotion);
    root.setAttribute("data-font-scale", preferences.fontScale);
  }, [preferences, raw]);

  const value = useMemo<PreferencesState>(() => {
    const update = (change: Partial<Preferences>) => {
      localStorage.setItem(STORAGE_KEY, JSON.stringify({ ...preferences, ...change }));
      window.dispatchEvent(new Event(CHANGED));
    };
    return {
      ...preferences,
      toggleTheme: () => update({ theme: preferences.theme === "dark" ? "light" : "dark" }),
      setHighContrast: (highContrast) => update({ highContrast }),
      setFontScale: (fontScale) => update({ fontScale }),
      setReducedMotion: (reducedMotion) => update({ reducedMotion }),
    };
  }, [preferences]);

  return <PreferencesContext.Provider value={value}>{children}</PreferencesContext.Provider>;
}

export function usePreferences() {
  const ctx = useContext(PreferencesContext);
  if (!ctx) throw new Error("usePreferences must be used within PreferencesProvider");
  return ctx;
}
