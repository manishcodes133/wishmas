import { useEffect, useRef } from 'react'
import { cn } from '@/lib/cn'

interface Flake {
  x: number
  y: number
  r: number
  vy: number
  drift: number
  phase: number
}

/**
 * Gentle canvas snowfall that flakes away from the pointer. Decorative only: skipped for
 * reduced-motion users, paused while the tab or the canvas is off-screen, and sized to its parent.
 */
export function Snowfall({ className, density = 0.00005 }: { className?: string; density?: number }) {
  const ref = useRef<HTMLCanvasElement>(null)

  useEffect(() => {
    const canvas = ref.current
    if (!canvas || window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) return
    let ctx: CanvasRenderingContext2D | null = null
    try {
      ctx = canvas.getContext('2d')
    } catch {
      return
    }
    if (!ctx) return
    const context = ctx

    let width = 0
    let height = 0
    let flakes: Flake[] = []
    let raf = 0
    let visible = true
    const pointer = { x: -1000, y: -1000 }

    const spawn = (initial: boolean): Flake => ({
      x: Math.random() * width,
      y: initial ? Math.random() * height : -10,
      r: 0.8 + Math.random() * 2.4,
      vy: 0.25 + Math.random() * 0.7,
      drift: (Math.random() - 0.5) * 0.4,
      phase: Math.random() * Math.PI * 2,
    })

    const resize = () => {
      const parent = canvas.parentElement
      if (!parent) return
      const dpr = Math.min(window.devicePixelRatio || 1, 2)
      width = parent.clientWidth
      height = parent.clientHeight
      canvas.width = width * dpr
      canvas.height = height * dpr
      context.setTransform(dpr, 0, 0, dpr, 0, 0)
      const count = Math.round(width * height * density)
      flakes = Array.from({ length: count }, () => spawn(true))
    }

    const dark = () => document.documentElement.classList.contains('dark')

    const frame = (time: number) => {
      raf = requestAnimationFrame(frame)
      if (!visible || document.hidden) return
      context.clearRect(0, 0, width, height)
      const color = dark() ? '255,255,255' : '20,83,45'
      for (const f of flakes) {
        f.y += f.vy
        f.x += f.drift + Math.sin(time / 1400 + f.phase) * 0.35
        const dx = f.x - pointer.x
        const dy = f.y - pointer.y
        const dist = Math.hypot(dx, dy)
        if (dist < 90) {
          const push = (90 - dist) / 90
          f.x += (dx / (dist || 1)) * push * 3
          f.y += (dy / (dist || 1)) * push * 1.5
        }
        if (f.y > height + 10 || f.x < -20 || f.x > width + 20) Object.assign(f, spawn(false))
        context.beginPath()
        context.fillStyle = `rgba(${color},${dark() ? 0.35 + f.r * 0.15 : 0.12 + f.r * 0.06})`
        context.arc(f.x, f.y, f.r, 0, Math.PI * 2)
        context.fill()
      }
    }

    const onMove = (event: PointerEvent) => {
      const rect = canvas.getBoundingClientRect()
      pointer.x = event.clientX - rect.left
      pointer.y = event.clientY - rect.top
    }
    const onLeave = () => {
      pointer.x = pointer.y = -1000
    }

    resize()
    const observer = new ResizeObserver(resize)
    if (canvas.parentElement) observer.observe(canvas.parentElement)
    const intersection = new IntersectionObserver(([entry]) => {
      visible = !!entry?.isIntersecting
    })
    intersection.observe(canvas)
    window.addEventListener('pointermove', onMove, { passive: true })
    document.addEventListener('pointerleave', onLeave)
    raf = requestAnimationFrame(frame)

    return () => {
      cancelAnimationFrame(raf)
      observer.disconnect()
      intersection.disconnect()
      window.removeEventListener('pointermove', onMove)
      document.removeEventListener('pointerleave', onLeave)
    }
  }, [density])

  return <canvas ref={ref} aria-hidden="true" className={cn('pointer-events-none absolute inset-0 size-full', className)} />
}
