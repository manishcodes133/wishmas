import { apiClient } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { Member, MembershipRole, MembershipStatus, Organization, OrganizationInput, OrganizationStatus, OrganizationSummary } from './types'

const base = '/api/v1/organizations'

export async function listMyOrganizations(): Promise<OrganizationSummary[]> {
  const { data } = await apiClient.get<OrganizationSummary[]>(base)
  return data
}

export async function getOrganization(id: string): Promise<Organization> {
  const { data } = await apiClient.get<Organization>(`${base}/${id}`)
  return data
}

export async function createOrganization(input: OrganizationInput): Promise<Organization> {
  const { data } = await apiClient.post<Organization>(base, input)
  return data
}

export async function updateOrganization(id: string, input: OrganizationInput): Promise<Organization> {
  const { data } = await apiClient.put<Organization>(`${base}/${id}`, input)
  return data
}

export async function changeOrganizationStatus(id: string, status: Extract<OrganizationStatus, 'ACTIVE' | 'ARCHIVED'>): Promise<Organization> {
  const { data } = await apiClient.put<Organization>(`${base}/${id}/status`, { status })
  return data
}

export async function listMembers(id: string, page: number, size: number): Promise<PageResponse<Member>> {
  const { data } = await apiClient.get<PageResponse<Member>>(`${base}/${id}/members`, { params: { page, size } })
  return data
}

export async function changeMemberRole(id: string, membershipId: string, role: Exclude<MembershipRole, 'OWNER'>): Promise<void> {
  await apiClient.put(`${base}/${id}/members/${membershipId}/role`, { role })
}

export async function changeMemberStatus(id: string, membershipId: string, status: Extract<MembershipStatus, 'ACTIVE' | 'SUSPENDED'>): Promise<void> {
  await apiClient.put(`${base}/${id}/members/${membershipId}/status`, { status })
}

export async function removeMember(id: string, membershipId: string): Promise<void> {
  await apiClient.delete(`${base}/${id}/members/${membershipId}`)
}

export async function leaveOrganization(id: string): Promise<void> {
  await apiClient.post(`${base}/${id}/leave`)
}
