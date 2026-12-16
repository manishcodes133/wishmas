import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as api from './api'
import type { AuditFilter, ModerationSource, ModerationView } from './types'

export const adminKeys = {
  all: ['admin'] as const,
  overview: ['admin', 'overview'] as const,
  users: (p: api.ListParams) => ['admin', 'users', p] as const,
  organizations: (p: api.ListParams) => ['admin', 'organizations', p] as const,
  events: (p: api.ListParams) => ['admin', 'events', p] as const,
  queue: (view: ModerationView, source: ModerationSource | undefined, page: number) => ['admin', 'moderation', view, source, page] as const,
  case: (source: ModerationSource, id: string) => ['admin', 'moderation', 'case', source, id] as const,
  analytics: (days: number) => ['admin', 'analytics', days] as const,
  audit: (f: AuditFilter) => ['admin', 'audit', f] as const,
  auditActions: ['admin', 'audit', 'actions'] as const,
}

export function useAdminOverview() {
  return useQuery({ queryKey: adminKeys.overview, queryFn: api.getOverview, retry: false })
}

export function useAdminUsers(p: api.ListParams) {
  return useQuery({ queryKey: adminKeys.users(p), queryFn: () => api.getUsers(p), retry: false, placeholderData: keepPreviousData })
}

export function useAdminOrganizations(p: api.ListParams) {
  return useQuery({ queryKey: adminKeys.organizations(p), queryFn: () => api.getOrganizations(p), retry: false, placeholderData: keepPreviousData })
}

export function useAdminEvents(p: api.ListParams) {
  return useQuery({ queryKey: adminKeys.events(p), queryFn: () => api.getEvents(p), retry: false, placeholderData: keepPreviousData })
}

export function useModerationQueue(view: ModerationView, source: ModerationSource | undefined, page: number) {
  return useQuery({
    queryKey: adminKeys.queue(view, source, page),
    queryFn: () => api.getQueue(view, source, page),
    retry: false,
    placeholderData: keepPreviousData,
  })
}

export function useModerationCase(source: ModerationSource, id: string | null) {
  return useQuery({ queryKey: adminKeys.case(source, id ?? ''), queryFn: () => api.getCase(source, id!), enabled: !!id, retry: false })
}

export function usePlatformAnalytics(days: number) {
  return useQuery({ queryKey: adminKeys.analytics(days), queryFn: () => api.getPlatformAnalytics(days), retry: false })
}

export function useAudit(f: AuditFilter) {
  return useQuery({ queryKey: adminKeys.audit(f), queryFn: () => api.getAudit(f), retry: false, placeholderData: keepPreviousData })
}

export function useAuditActions() {
  return useQuery({ queryKey: adminKeys.auditActions, queryFn: api.getAuditActions, retry: false, staleTime: Infinity })
}

/** Any admin change: refresh every admin list, the overview and the audit log. */
export function useAdminMutation<TVars, TData>(fn: (vars: TVars) => Promise<TData>) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: fn,
    onSuccess: () => void client.invalidateQueries({ queryKey: adminKeys.all }),
  })
}
