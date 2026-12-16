import { apiClient } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  CreateInvitationsInput,
  Invitation,
  InvitationAcceptance,
  InvitationBatch,
  InvitationPreview,
  InvitationResent,
  InvitationStatusFilter,
} from './types'

const orgBase = (organizationId: string) => `/api/v1/organizations/${organizationId}/invitations`
/** The token is the credential: it is only ever placed in the path of these calls. */
const tokenBase = (token: string) => `/api/v1/invitations/${encodeURIComponent(token)}`

export interface InvitationListParams {
  status: InvitationStatusFilter
  search: string
  page: number
  size: number
}

export async function createInvitations(organizationId: string, input: CreateInvitationsInput): Promise<InvitationBatch> {
  const { data } = await apiClient.post<InvitationBatch>(orgBase(organizationId), input)
  return data
}

export async function listInvitations(organizationId: string, params: InvitationListParams): Promise<PageResponse<Invitation>> {
  const { data } = await apiClient.get<PageResponse<Invitation>>(orgBase(organizationId), { params })
  return data
}

export async function resendInvitation(organizationId: string, invitationId: string, sendEmail: boolean): Promise<InvitationResent> {
  const { data } = await apiClient.post<InvitationResent>(`${orgBase(organizationId)}/${invitationId}/resend`, null, { params: { sendEmail } })
  return data
}

export async function revokeInvitation(organizationId: string, invitationId: string): Promise<void> {
  await apiClient.delete(`${orgBase(organizationId)}/${invitationId}`)
}

export async function getInvitationPreview(token: string): Promise<InvitationPreview> {
  const { data } = await apiClient.get<InvitationPreview>(tokenBase(token))
  return data
}

export async function acceptInvitation(token: string): Promise<InvitationAcceptance> {
  const { data } = await apiClient.post<InvitationAcceptance>(`${tokenBase(token)}/accept`)
  return data
}

export async function declineInvitation(token: string): Promise<void> {
  await apiClient.post(`${tokenBase(token)}/decline`)
}
