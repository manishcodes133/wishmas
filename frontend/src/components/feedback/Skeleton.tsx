import type { HTMLAttributes, ReactNode } from 'react'
import { cn } from '@/lib/cn'

/** A single shimmering placeholder block. Decorative: wrap groups in <SkeletonGroup>. */
export function Skeleton({ className, shape = 'rect', ...props }: HTMLAttributes<HTMLDivElement> & { shape?: 'rect' | 'circle' | 'text' }) {
  return (
    <div
      aria-hidden="true"
      className={cn(
        'animate-shimmer bg-linear-to-r from-neutral-100 via-neutral-200/70 to-neutral-100 bg-size-[200%_100%]',
        shape === 'circle' && 'rounded-full',
        shape === 'rect' && 'rounded-control',
        shape === 'text' && 'h-3.5 rounded-md',
        className,
      )}
      {...props}
    />
  )
}

/** Announces "Loading…" once to assistive tech while its skeleton children are shown. */
export function SkeletonGroup({ label = 'Loading…', children, className }: { label?: string; children: ReactNode; className?: string }) {
  return (
    <div role="status" aria-live="polite" aria-busy="true" className={className}>
      <span className="sr-only">{label}</span>
      {children}
    </div>
  )
}

export function SkeletonText({ lines = 3, className }: { lines?: number; className?: string }) {
  return (
    <div className={cn('flex flex-col gap-2.5', className)} aria-hidden="true">
      {Array.from({ length: lines }, (_, index) => (
        <Skeleton key={index} shape="text" className={index === lines - 1 && lines > 1 ? 'w-3/5' : 'w-full'} />
      ))}
    </div>
  )
}

/** Placeholder matching the Card + CardHeader layout. */
export function SkeletonCard({ className }: { className?: string }) {
  return (
    <div className={cn('rounded-card border border-border bg-surface p-5 shadow-card sm:p-6', className)} aria-hidden="true">
      <div className="mb-5 flex items-center gap-3">
        <Skeleton shape="circle" className="size-10" />
        <div className="flex flex-1 flex-col gap-2">
          <Skeleton shape="text" className="w-2/5" />
          <Skeleton shape="text" className="h-3 w-1/4" />
        </div>
      </div>
      <SkeletonText lines={3} />
    </div>
  )
}

/** Placeholder rows for tables and lists. */
export function SkeletonList({ rows = 4, className }: { rows?: number; className?: string }) {
  return (
    <div className={cn('flex flex-col divide-y divide-border rounded-card border border-border bg-surface', className)} aria-hidden="true">
      {Array.from({ length: rows }, (_, index) => (
        <div key={index} className="flex items-center gap-3 p-4">
          <Skeleton shape="circle" className="size-8" />
          <Skeleton shape="text" className="w-1/3" />
          <Skeleton shape="text" className="ml-auto w-16" />
        </div>
      ))}
    </div>
  )
}
