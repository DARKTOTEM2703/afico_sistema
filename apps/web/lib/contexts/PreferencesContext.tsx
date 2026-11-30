"use client";

import React, { createContext, useContext, useEffect, useState } from "react";

export type ThemeMode = "light" | "dark";
export type FontScale = "normal" | "lg" | "xl";

interface PreferencesState {
  theme: ThemeMode;
  highContrast: boolean;
  fontScale: FontScale;
  reducedMotion: boolean;
  toggleTheme: () => void;
  setHighContrast: (v: boolean) => void;
  setFontScale: (v: FontScale) => void;
  setReducedMotion: (v: boolean) => void;
}

const STORAGE_KEY = "afico_a11y_prefs";

const PreferencesContext = createContext<PreferencesState | null>(null);

export function PreferencesProvider({ children }: { children: React.ReactNode }) {
  const [theme, setTheme] = useState<ThemeMode>("dark");
  const [highContrast, setHighContrast] = useState(false);
  const [fontScale, setFontScale] = useState<FontScale>("normal");
  const [reducedMotion, setReducedMotion] = useState(false);
  const [hydrated, setHydrated] = useState(false);

  useEffect(() => {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw);
        if (parsed.theme === "light" || parsed.theme === "dark") setTheme(parsed.theme);
        if (typeof parsed.highContrast === "boolean") setHighContrast(parsed.highContrast);
        if (parsed.fontScale === "normal" || parsed.fontScale === "lg" || parsed.fontScale === "xl") {
          setFontScale(parsed.fontScale);
        }
        if (typeof parsed.reducedMotion === "boolean") setReducedMotion(parsed.reducedMotion);
      } else if (window.matchMedia?.("(prefers-reduced-motion: reduce)").matches) {
        setReducedMotion(true);
      }
    } catch {}
    setHydrated(true);
  }, []);

  useEffect(() => {
    if (!hydrated) return;
    const root = document.documentElement;
    root.classList.toggle("dark", theme === "dark");
    root.classList.toggle("high-contrast", highContrast);
    root.classList.toggle("reduce-motion", reducedMotion);
    root.setAttribute("data-font-scale", fontScale);
    try {
      localStorage.setItem(
        STORAGE_KEY,
        JSON.stringify({ theme, highContrast, fontScale, reducedMotion })
      );
    } catch {}
  }, [theme, highContrast, fontScale, reducedMotion, hydrated]);

  return (
    <PreferencesContext.Provider
      value={{
        theme,
        highContrast,
        fontScale,
        reducedMotion,
        toggleTheme: () => setTheme((t) => (t === "dark" ? "light" : "dark")),
        setHighContrast,
        setFontScale,
        setReducedMotion,
      }}
    >
      {children}
    </PreferencesContext.Provider>
  );
}

export function usePreferences() {
  const ctx = useContext(PreferencesContext);
  if (!ctx) throw new Error("usePreferences must be used within PreferencesProvider");
  return ctx;
}
