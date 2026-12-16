import { VenetianMask } from 'lucide-react'
import { Avatar, type AvatarSize } from '@/components/ui/Avatar'
import { cn } from '@/lib/cn'
import { useUserAvatarUrl } from '@/features/profile/useUserAvatarUrl'
import type { WallAuthor } from './types'

/** A named author's picture, or a neutral mask for anonymous content (never a name or photo). */
export function AuthorAvatar({ author, size = 'md' }: { author: WallAuthor | null; size?: AvatarSize }) {
  if (!author) {
    return (
      <span
        role="img"
        aria-label="Anonymous"
        className={cn(
          'inline-flex shrink-0 items-center justify-center rounded-full bg-surface-muted text-ink-muted',
          size === 'sm' ? 'size-8 [&_svg]:size-4' : 'size-10 [&_svg]:size-5',
        )}
      >
        <VenetianMask aria-hidden="true" />
      </span>
    )
  }
  return <NamedAvatar author={author} size={size} />
}

function NamedAvatar({ author, size }: { author: WallAuthor; size: AvatarSize }) {
  const src = useUserAvatarUrl(author.userId, author.hasAvatar)
  return <Avatar name={author.displayName} src={src} size={size} />
}
