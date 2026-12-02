import { useCallback, useEffect, useRef, useState } from 'react';

const STORAGE_KEY = 'theme';

function readStored() {
  try {
    const v = window.localStorage.getItem(STORAGE_KEY);
    return v === 'light' || v === 'dark' ? v : null;
  } catch {
    return null;
  }
}

function systemPrefersDark() {
  try {
    return typeof window.matchMedia === 'function'
      && window.matchMedia('(prefers-color-scheme: dark)').matches;
  } catch {
    return false;
  }
}

function withoutTransitions() {
  const style = document.createElement('style');
  style.dataset.themeSwitch = '';
  style.textContent = '*,*::before,*::after{transition:none!important}';
  document.head.appendChild(style);
  document.body.getBoundingClientRect();
  const remove = () => style.remove();
  if (typeof window.requestAnimationFrame === 'function') window.requestAnimationFrame(() => window.requestAnimationFrame(remove));
  else setTimeout(remove, 0);
}

function applyTheme(theme, animate = true) {
  if (animate) withoutTransitions();
  const root = document.documentElement;
  root.classList.toggle('dark', theme === 'dark');
  root.style.colorScheme = theme;
  const color = theme === 'dark' ? '#16130F' : '#FBF7EF';
  document.querySelectorAll('meta[name="theme-color"]').forEach(m => m.setAttribute('content', color));
}

export default function useTheme() {
  const mounted = useRef(false);
  const [theme, setTheme] = useState(() => readStored() ?? (systemPrefersDark() ? 'dark' : 'light'));

  useEffect(() => {
    applyTheme(theme, mounted.current);
    mounted.current = true;
  }, [theme]);

  const toggle = useCallback(() => {
    setTheme(prev => {
      const next = prev === 'dark' ? 'light' : 'dark';
      try { window.localStorage.setItem(STORAGE_KEY, next); } catch { }
      return next;
    });
  }, []);

  return { theme, toggle };
}
