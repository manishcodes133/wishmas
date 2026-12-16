import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { organizationKeys } from '@/features/organizations/hooks'
import * as api from './api'
import type { InvitationListParams } from './api'

export const invitationKeys = {
  all: ['invitations'] as const,
  list: (organizationId: string) => ['invitations', 'list', organizationId] as const,
  page: (organizationId: string, params: InvitationListParams) => ['invitations', 'list', organizationId, params] as const,
  preview: (token: string) => ['invitations', 'preview', token] as const,
}

export function useInvitations(organizationId: string | undefined, params: InvitationListParams, enabled = true) {
  return useQuery({
    queryKey: invitationKeys.page(organizationId ?? '', params),
    queryFn: () => api.listInvitations(organizationId!, params),
    enabled: !!organizationId && enabled,
    placeholderData: keepPreviousData,
    retry: false,
  })
}

export function useCreateInvitations(organizationId: string) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: (input: Parameters<typeof api.createInvitations>[1]) => api.createInvitations(organizationId, input),
    onSuccess: () => client.invalidateQueries({ queryKey: invitationKeys.list(organizationId) }),
  })
}

export function useResendInvitation(organizationId: string) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: ({ invitationId, sendEmail }: { invitationId: string; sendEmail: boolean }) =>
      api.resendInvitation(organizationId, invitationId, sendEmail),
    onSuccess: () => client.invalidateQueries({ queryKey: invitationKeys.list(organizationId) }),
  })
}

export function useRevokeInvitation(organizationId: string) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: (invitationId: string) => api.revokeInvitation(organizationId, invitationId),
    onSuccess: () => client.invalidateQueries({ queryKey: invitationKeys.list(organizationId) }),
  })
}

/** The preview is never cached across visits: its state (pending/revoked/...) changes under it. */
export function useInvitationPreview(token: string | undefined) {
  return useQuery({
    queryKey: invitationKeys.preview(token ?? ''),
    queryFn: () => api.getInvitationPreview(token!),
    enabled: !!token,
    retry: false,
    gcTime: 0,
    staleTime: 0,
  })
}

export function useAcceptInvitation(token: string) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: () => api.acceptInvitation(token),
    onSuccess: async () => {
      await client.invalidateQueries({ queryKey: organizationKeys.all })
    },
  })
}

export function useDeclineInvitation(token: string) {
  return useMutation({ mutationFn: () => api.declineInvitation(token) })
}
