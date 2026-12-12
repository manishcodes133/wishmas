import { Gift, User } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { cn } from '@/lib/cn'
import { initials } from '@/utils/initials'

export type AvatarSize = 'xs' | 'sm' | 'md' | 'lg' | 'xl'

const sizes: Record<AvatarSize, string> = {
  xs: 'size-6 text-caption [&_svg]:size-3',
  sm: 'size-8 text-caption [&_svg]:size-4',
  md: 'size-10 text-label [&_svg]:size-5',
  lg: 'size-12 text-subheading [&_svg]:size-6',
  xl: 'size-16 text-heading [&_svg]:size-8',
}

// Deterministic, on-brand background so the same person always gets the same colour.
const palette = ['bg-green-100 text-green-800', 'bg-red-100 text-red-800', 'bg-gold-100 text-gold-700', 'bg-blue-50 text-blue-700']

function colourFor(name: string): string {
  let hash = 0
  for (const char of name) hash = (hash * 31 + char.charCodeAt(0)) | 0
  return palette[Math.abs(hash) % palette.length] ?? palette[0]!
}

export interface AvatarProps {
  /** Person's name: used for alt text, initials and colour. Omit for an unknown/guest user. */
  name?: string
  src?: string | null
  size?: AvatarSize
  /**
   * Anonymous Secret Santa: shows a gift icon and NEVER the real name/photo. Use in chat and any
   * place a giver's identity must stay hidden.
   */
  anonymous?: boolean
  /** Small status indicator, e.g. online. */
  status?: 'online' | 'offline'
  className?: string
}

export function Avatar({ name, src, size = 'md', anonymous, status, className }: AvatarProps) {
  const [failed, setFailed] = useState(false)
  const label = anonymous ? 'Secret Santa' : (name ?? 'Unknown user')
  let content: ReactNode
  let colour = 'bg-surface-muted text-ink-muted'

  if (anonymous) {
    content = <Gift aria-hidden="true" />
    colour = 'bg-accent text-white ring-2 ring-gold-300'
  } else if (src && !failed) {
    content = <img src={src} alt="" className="size-full object-cover" onError={() => setFailed(true)} />
  } else if (name && initials(name)) {
    content = <span aria-hidden="true">{initials(name)}</span>
    colour = colourFor(name)
  } else {
    content = <User aria-hidden="true" />
  }

  return (
    <span className={cn('relative inline-flex shrink-0', className)}>
      <span
        role="img"
        aria-label={label}
        className={cn('inline-flex items-center justify-center overflow-hidden rounded-full font-semibold', sizes[size], colour)}
      >
        {content}
      </span>
      {status && (
        <span
          className={cn(
            'absolute bottom-0 right-0 block size-2.5 rounded-full ring-2 ring-surface',
            status === 'online' ? 'bg-green-500' : 'bg-neutral-300',
          )}
        >
          <span className="sr-only">{status}</span>
        </span>
      )}
    </span>
  )
}

export function AvatarGroup({
  people,
  max = 4,
  size = 'sm',
}: {
  people: Array<{ name: string; src?: string | null }>
  max?: number
  size?: AvatarSize
}) {
  const shown = people.slice(0, max)
  const extra = people.length - shown.length
  return (
    <div className="flex -space-x-2">
      {shown.map((person) => (
        <Avatar key={person.name} name={person.name} src={person.src} size={size} className="rounded-full ring-2 ring-surface" />
      ))}
      {extra > 0 && (
        <span
          className={cn(
            'inline-flex items-center justify-center rounded-full bg-surface-muted font-semibold text-ink-muted ring-2 ring-surface',
            sizes[size],
          )}
          aria-label={`${extra} more`}
        >
          +{extra}
        </span>
      )}
    </div>
  )
}
