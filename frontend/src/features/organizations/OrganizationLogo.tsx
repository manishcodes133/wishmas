import { useState } from 'react'
import { cn } from '@/lib/cn'
import { typeIcons } from './labels'
import type { OrganizationType } from './types'

const sizes = { sm: 'size-10 [&_svg]:size-5', md: 'size-14 [&_svg]:size-7', lg: 'size-20 [&_svg]:size-9' }

/**
 * Organization logo with a type icon fallback. The logo URL is supplied by organization admins, so
 * it is loaded without sending a referrer and falls back gracefully if it fails to load.
 */
export function OrganizationLogo({
  name,
  type,
  src,
  size = 'md',
  className,
}: {
  name: string
  type: OrganizationType
  src?: string | null
  size?: keyof typeof sizes
  className?: string
}) {
  const [failedSrc, setFailedSrc] = useState<string | null>(null)
  const Icon = typeIcons[type]
  const showImage = !!src && failedSrc !== src
  return (
    <span
      role="img"
      aria-label={`${name} logo`}
      className={cn(
        'inline-flex shrink-0 items-center justify-center overflow-hidden rounded-card border border-border bg-secondary-soft text-primary',
        sizes[size],
        className,
      )}
    >
      {showImage ? (
        <img
          src={src}
          alt=""
          referrerPolicy="no-referrer"
          loading="lazy"
          className="size-full object-cover"
          onError={() => setFailedSrc(src)}
        />
      ) : (
        <Icon aria-hidden="true" />
      )}
    </span>
  )
}
