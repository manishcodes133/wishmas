import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { STORAGE_KEY, ThemeContext, type Theme } from './themeContext'

function readInitial(): Theme {
  if (typeof document === 'undefined') return 'light'
  return document.documentElement.classList.contains('dark') ? 'dark' : 'light'
}

function applyToDocument(theme: Theme) {
  const root = document.documentElement
  root.classList.toggle('dark', theme === 'dark')
  root.style.colorScheme = theme
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', theme === 'dark' ? '#09110c' : '#f8faf5')
}

/**
 * Day / night mode. The initial class is set by an inline script in index.html (no flash); this
 * provider keeps React, the <html> class and localStorage in step, follows the OS setting until the
 * user chooses explicitly, and animates the switch with the View Transitions API when available.
 * Only the words "light" or "dark" are stored — nothing sensitive.
 */
export function ThemeProvider({ children }: { children: ReactNode }) {
  const [theme, setThemeState] = useState<Theme>(readInitial)

  const setTheme = useCallback((next: Theme, origin?: { x: number; y: number }) => {
    try {
      localStorage.setItem(STORAGE_KEY, next)
    } catch {
      /* private mode: the choice just won't persist */
    }
    const commit = () => {
      applyToDocument(next)
      setThemeState(next)
    }
    const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
    const start = (document as Document & { startViewTransition?: (cb: () => void) => { ready: Promise<void> } }).startViewTransition
    if (!start || reduce || !origin) {
      commit()
      return
    }
    const x = origin.x
    const y = origin.y
    const radius = Math.hypot(Math.max(x, innerWidth - x), Math.max(y, innerHeight - y))
    const transition = start.call(document, commit)
    transition.ready
      .then(() =>
        document.documentElement.animate(
          { clipPath: [`circle(0px at ${x}px ${y}px)`, `circle(${radius}px at ${x}px ${y}px)`] },
          { duration: 650, easing: 'cubic-bezier(0.22, 1, 0.36, 1)', pseudoElement: '::view-transition-new(root)' },
        ),
      )
      .catch(() => {})
  }, [])

  const toggleTheme = useCallback((origin?: { x: number; y: number }) => setTheme(theme === 'dark' ? 'light' : 'dark', origin), [setTheme, theme])

  // Follow the OS setting until the user has chosen.
  useEffect(() => {
    const query = window.matchMedia?.('(prefers-color-scheme: dark)')
    if (!query) return
    const onChange = (event: MediaQueryListEvent) => {
      try {
        if (localStorage.getItem(STORAGE_KEY)) return
      } catch {
        /* ignore */
      }
      const next: Theme = event.matches ? 'dark' : 'light'
      applyToDocument(next)
      setThemeState(next)
    }
    query.addEventListener('change', onChange)
    return () => query.removeEventListener('change', onChange)
  }, [])

  const value = useMemo(() => ({ theme, setTheme, toggleTheme }), [theme, setTheme, toggleTheme])
  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>
}
