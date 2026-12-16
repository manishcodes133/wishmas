import { Menu } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useLocation } from 'react-router'
import { Logo } from '@/components/brand/Logo'
import { RibbonDivider } from '@/components/festive/Ornaments'
import { AnimatedOutlet } from '@/components/layout/AnimatedOutlet'
import { ScrollProgress } from '@/components/motion/ScrollProgress'
import { Drawer } from '@/components/overlay/Drawer'
import { ThemeToggle } from '@/components/theme/ThemeToggle'
import { Button, ButtonLink } from '@/components/ui/Button'
import { useAuth } from '@/features/auth/authContext'
import { cn } from '@/lib/cn'

const sectionLinks = [
  { label: 'How it works', href: '/#how-it-works' },
  { label: 'Features', href: '/#features' },
  { label: 'Privacy', href: '/#privacy' },
]

const CURRENT_YEAR = new Date().getFullYear()

function useScrolled(threshold = 8): boolean {
  const [scrolled, setScrolled] = useState(false)
  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > threshold)
    onScroll()
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => window.removeEventListener('scroll', onScroll)
  }, [threshold])
  return scrolled
}

/** Marketing / unauthenticated shell: transparent-to-solid header, mobile drawer, footer. */
export function PublicLayout() {
  const { pathname, hash } = useLocation()
  const routeKey = pathname + hash
  // Open only for the route it was opened on: navigating (incl. #anchors) closes it.
  const [menuOpenedAt, setMenuOpenedAt] = useState<string | null>(null)
  const menuOpen = menuOpenedAt === routeKey
  const setMenuOpen = (open: boolean) => setMenuOpenedAt(open ? routeKey : null)
  const scrolled = useScrolled()
  const { status } = useAuth()
  const signedIn = status === 'authenticated'

  return (
    <div className="flex min-h-dvh flex-col">
      <a
        href="#main"
        className="sr-only z-50 rounded-control bg-surface px-4 py-2 shadow-raised focus:not-sr-only focus:fixed focus:left-4 focus:top-4"
      >
        Skip to content
      </a>

      <header
        className={cn(
          'sticky top-0 z-30 transition-[background-color,box-shadow,border-color] duration-200',
          scrolled ? 'border-b border-border bg-surface/90 shadow-card backdrop-blur' : 'border-b border-transparent bg-background/70 backdrop-blur-sm',
        )}
      >
        <div className="container-page flex h-16 items-center gap-6">
          <Logo />
          <nav aria-label="Primary" className="hidden md:block">
            <ul className="flex items-center gap-1">
              {sectionLinks.map((link) => (
                <li key={link.href}>
                  <a
                    href={link.href}
                    className="rounded-control px-3 py-2 text-label text-neutral-700 transition-colors hover:bg-surface-muted hover:text-ink focus-visible:outline-2 focus-visible:outline-focus"
                  >
                    {link.label}
                  </a>
                </li>
              ))}
            </ul>
          </nav>
          <div className="ml-auto flex items-center gap-2">
            <ThemeToggle />
          </div>
          <div className="hidden items-center gap-2 sm:flex">
            {signedIn ? (
              <ButtonLink to="/app" size="sm">
                Open Wishmas
              </ButtonLink>
            ) : (
              <>
                <ButtonLink to="/login" variant="ghost" size="sm">
                  Sign in
                </ButtonLink>
                <ButtonLink to="/signup?intent=create-event" size="sm">
                  Create an event
                </ButtonLink>
              </>
            )}
          </div>
          <Button
            variant="ghost"
            size="icon"
            className="md:hidden"
            onClick={() => setMenuOpen(true)}
            aria-label="Open menu"
            aria-expanded={menuOpen}
          >
            <Menu className="size-5" aria-hidden="true" />
          </Button>
        </div>
        <ScrollProgress />
      </header>

      <Drawer open={menuOpen} onClose={() => setMenuOpen(false)} title="Menu" side="right">
        <nav aria-label="Mobile" className="flex flex-col gap-1 p-4">
          {sectionLinks.map((link) => (
            <a
              key={link.href}
              href={link.href}
              onClick={() => setMenuOpen(false)}
              className="flex min-h-12 items-center rounded-control px-3 text-body text-ink hover:bg-surface-muted"
            >
              {link.label}
            </a>
          ))}
          <div className="mt-4 flex flex-col gap-2 border-t border-border pt-4">
            {signedIn ? (
              <ButtonLink to="/app" fullWidth size="lg">
                Open Wishmas
              </ButtonLink>
            ) : (
              <>
                <ButtonLink to="/signup?intent=create-event" fullWidth size="lg">
                  Create an event
                </ButtonLink>
                <ButtonLink to="/join" variant="outline" fullWidth size="lg">
                  Join an event
                </ButtonLink>
                <ButtonLink to="/login" variant="ghost" fullWidth size="lg">
                  Sign in
                </ButtonLink>
              </>
            )}
          </div>
        </nav>
      </Drawer>

      <main id="main" tabIndex={-1} className="flex-1 outline-none">
        <AnimatedOutlet />
      </main>

      <footer className="mt-16 bg-surface-inverse text-ink-inverse">
        <RibbonDivider className="rounded-none" />
        <div className="container-page grid gap-10 py-12 sm:grid-cols-2 lg:grid-cols-4">
          <div className="lg:col-span-2">
            <Logo inverse />
            <p className="mt-3 max-w-sm text-body-sm text-green-200">
              Secret Santa and anonymous gifting for teams, schools and friends — organized, private and joyful.
            </p>
          </div>
          <div>
            <h2 className="eyebrow text-gold-300">Product</h2>
            <ul className="mt-3 flex flex-col gap-2 text-body-sm">
              {sectionLinks.map((link) => (
                <li key={link.href}>
                  <a href={link.href} className="text-green-100 hover:text-white hover:underline">
                    {link.label}
                  </a>
                </li>
              ))}
            </ul>
          </div>
          <div>
            <h2 className="eyebrow text-gold-300">Get started</h2>
            <ul className="mt-3 flex flex-col gap-2 text-body-sm">
              <li>
                <Link to="/signup?intent=create-event" className="text-green-100 hover:text-white hover:underline">
                  Create an event
                </Link>
              </li>
              <li>
                <Link to="/join" className="text-green-100 hover:text-white hover:underline">
                  Join an event
                </Link>
              </li>
              <li>
                <Link to="/login" className="text-green-100 hover:text-white hover:underline">
                  Sign in
                </Link>
              </li>
            </ul>
          </div>
        </div>
        <div className="border-t border-green-800">
          <div className="container-page flex flex-col gap-2 py-5 text-caption text-green-300 sm:flex-row sm:justify-between">
            <p>© {CURRENT_YEAR} Wishmas</p>
            <p>Made for the season of giving.</p>
          </div>
        </div>
      </footer>
    </div>
  )
}
