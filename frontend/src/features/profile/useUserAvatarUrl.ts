import { useQuery } from '@tanstack/react-query'
import { useEffect, useMemo } from 'react'
import { fetchUserAvatarBlob } from './api'

/** Object URL for another member's picture, or null when they have none or it cannot be shown. */
export function useUserAvatarUrl(userId: string, hasAvatar: boolean): string | null {
  const { data: blob } = useQuery({
    queryKey: ['avatar', 'user', userId],
    queryFn: () => fetchUserAvatarBlob(userId),
    enabled: hasAvatar,
    staleTime: 5 * 60_000,
    gcTime: 5 * 60_000,
    retry: false,
  })
  const href = useMemo(() => (hasAvatar && blob ? URL.createObjectURL(blob) : null), [hasAvatar, blob])
  useEffect(() => {
    if (!href) return
    return () => URL.revokeObjectURL(href)
  }, [href])
  return href
}
