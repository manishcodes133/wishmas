import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as api from './api'

/** One place for query keys so mutations invalidate exactly what they change. */
export const organizationKeys = {
  all: ['organizations'] as const,
  mine: ['organizations', 'mine'] as const,
  detail: (id: string) => ['organizations', 'detail', id] as const,
  members: (id: string) => ['organizations', 'members', id] as const,
  membersPage: (id: string, page: number, size: number) => ['organizations', 'members', id, page, size] as const,
}

export function useMyOrganizations() {
  return useQuery({ queryKey: organizationKeys.mine, queryFn: api.listMyOrganizations, staleTime: 30_000 })
}

export function useOrganization(id: string | undefined) {
  return useQuery({
    queryKey: organizationKeys.detail(id ?? ''),
    queryFn: () => api.getOrganization(id!),
    enabled: !!id,
    // A 404 means "not yours or not there": retrying cannot change that.
    retry: false,
  })
}

export function useMembers(id: string | undefined, page: number, size: number) {
  return useQuery({
    queryKey: organizationKeys.membersPage(id ?? '', page, size),
    queryFn: () => api.listMembers(id!, page, size),
    enabled: !!id,
    placeholderData: keepPreviousData,
    retry: false,
  })
}

/** After any change to an organization or its members, refresh the list, the details and the members. */
function useInvalidateOrganization(id?: string) {
  const client = useQueryClient()
  return async () => {
    await Promise.all([
      client.invalidateQueries({ queryKey: organizationKeys.mine }),
      id ? client.invalidateQueries({ queryKey: organizationKeys.detail(id) }) : Promise.resolve(),
      id ? client.invalidateQueries({ queryKey: organizationKeys.members(id) }) : Promise.resolve(),
    ])
  }
}

export function useCreateOrganization() {
  const invalidate = useInvalidateOrganization()
  return useMutation({ mutationFn: api.createOrganization, onSuccess: invalidate })
}

export function useUpdateOrganization(id: string) {
  const invalidate = useInvalidateOrganization(id)
  return useMutation({ mutationFn: (input: Parameters<typeof api.updateOrganization>[1]) => api.updateOrganization(id, input), onSuccess: invalidate })
}

export function useChangeOrganizationStatus(id: string) {
  const invalidate = useInvalidateOrganization(id)
  return useMutation({ mutationFn: (status: Parameters<typeof api.changeOrganizationStatus>[1]) => api.changeOrganizationStatus(id, status), onSuccess: invalidate })
}

export function useChangeMemberRole(id: string) {
  const invalidate = useInvalidateOrganization(id)
  return useMutation({
    mutationFn: (v: { membershipId: string; role: Parameters<typeof api.changeMemberRole>[2] }) => api.changeMemberRole(id, v.membershipId, v.role),
    onSuccess: invalidate,
  })
}

export function useChangeMemberStatus(id: string) {
  const invalidate = useInvalidateOrganization(id)
  return useMutation({
    mutationFn: (v: { membershipId: string; status: Parameters<typeof api.changeMemberStatus>[2] }) =>
      api.changeMemberStatus(id, v.membershipId, v.status),
    onSuccess: invalidate,
  })
}

export function useRemoveMember(id: string) {
  const invalidate = useInvalidateOrganization(id)
  return useMutation({ mutationFn: (membershipId: string) => api.removeMember(id, membershipId), onSuccess: invalidate })
}

export function useLeaveOrganization(id: string) {
  const invalidate = useInvalidateOrganization(id)
  return useMutation({ mutationFn: () => api.leaveOrganization(id), onSuccess: invalidate })
}
