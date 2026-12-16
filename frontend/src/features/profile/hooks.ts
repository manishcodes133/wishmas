import { useQuery } from '@tanstack/react-query'
import * as api from './api'

export const profileKey = ['profile', 'me'] as const

export function useMyProfile() {
  return useQuery({ queryKey: profileKey, queryFn: api.fetchMyProfile })
}
