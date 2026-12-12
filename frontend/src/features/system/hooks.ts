import { useQuery } from '@tanstack/react-query'
import { fetchHealth, fetchSystemInfo } from './api'

export const systemKeys = {
  all: ['system'] as const,
  info: () => [...systemKeys.all, 'info'] as const,
  health: () => [...systemKeys.all, 'health'] as const,
}

export function useSystemInfo() {
  return useQuery({ queryKey: systemKeys.info(), queryFn: fetchSystemInfo })
}

export function useHealth() {
  return useQuery({ queryKey: systemKeys.health(), queryFn: fetchHealth, refetchInterval: 30_000 })
}
