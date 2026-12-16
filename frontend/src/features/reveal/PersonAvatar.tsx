import { Avatar, type AvatarSize } from '@/components/ui/Avatar'
import { useUserAvatarUrl } from '@/features/profile/useUserAvatarUrl'

export function PersonAvatar({ userId, name, hasAvatar, size = 'md' }: { userId: string; name: string; hasAvatar: boolean; size?: AvatarSize }) {
  const src = useUserAvatarUrl(userId, hasAvatar)
  return <Avatar name={name} src={src} size={size} />
}
