import type { PlatformRole } from '@/features/auth/types'
import { apiClient } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  AdminEvent,
  AdminOrganization,
  AdminOverview,
  AdminUser,
  AuditEntry,
  AuditFilter,
  CaseView,
  ModerationResolution,
  ModerationSource,
  ModerationStatus,
  ModerationView,
  ModPerson,
  PlatformAnalytics,
  QueueItem,
  ReportedContent,
} from './types'

const base = '/api/v1/admin'
const PAGE_SIZE = 25

export interface ListParams {
  q?: string
  status?: string
  role?: string
  page: number
}

function params(p: Record<string, string | number | undefined>) {
  return Object.fromEntries(Object.entries(p).filter(([, v]) => v !== undefined && v !== ''))
}

export async function getOverview(): Promise<AdminOverview> {
  const { data } = await apiClient.get<AdminOverview>(`${base}/overview`)
  return data
}

export async function getUsers(p: ListParams): Promise<PageResponse<AdminUser>> {
  const { data } = await apiClient.get<PageResponse<AdminUser>>(`${base}/users`, { params: params({ ...p, size: PAGE_SIZE }) })
  return data
}

export async function suspendUser(userId: string, reason: string): Promise<AdminUser> {
  const { data } = await apiClient.post<AdminUser>(`${base}/users/${userId}/suspend`, { reason })
  return data
}

export async function reinstateUser(userId: string, reason: string): Promise<AdminUser> {
  const { data } = await apiClient.post<AdminUser>(`${base}/users/${userId}/reinstate`, { reason })
  return data
}

export async function changeRole(userId: string, role: PlatformRole): Promise<AdminUser> {
  const { data } = await apiClient.put<AdminUser>(`${base}/users/${userId}/role`, { role })
  return data
}

export async function getOrganizations(p: ListParams): Promise<PageResponse<AdminOrganization>> {
  const { data } = await apiClient.get<PageResponse<AdminOrganization>>(`${base}/organizations`, { params: params({ ...p, size: PAGE_SIZE }) })
  return data
}

export async function suspendOrganization(id: string, reason: string): Promise<AdminOrganization> {
  const { data } = await apiClient.post<AdminOrganization>(`${base}/organizations/${id}/suspend`, { reason })
  return data
}

export async function unsuspendOrganization(id: string, reason: string): Promise<AdminOrganization> {
  const { data } = await apiClient.post<AdminOrganization>(`${base}/organizations/${id}/unsuspend`, { reason })
  return data
}

export async function getEvents(p: ListParams): Promise<PageResponse<AdminEvent>> {
  const { data } = await apiClient.get<PageResponse<AdminEvent>>(`${base}/events`, { params: params({ ...p, size: PAGE_SIZE }) })
  return data
}

export async function cancelEvent(id: string, reason: string): Promise<void> {
  await apiClient.post(`${base}/events/${id}/cancel`, { reason })
}

// ---------------------------------------------------------------- moderation

const mod = `${base}/moderation`

export async function getQueue(view: ModerationView, source: ModerationSource | undefined, page: number): Promise<PageResponse<QueueItem>> {
  const { data } = await apiClient.get<PageResponse<QueueItem>>(mod, { params: params({ view, source, page, size: PAGE_SIZE }) })
  return data
}

export async function getCase(source: ModerationSource, id: string): Promise<CaseView> {
  const { data } = await apiClient.get<CaseView>(`${mod}/${source}/${id}`)
  return data
}

export async function setCaseStatus(
  source: ModerationSource,
  id: string,
  input: { status: ModerationStatus; resolution?: ModerationResolution; note?: string },
): Promise<CaseView> {
  const { data } = await apiClient.put<CaseView>(`${mod}/${source}/${id}/status`, input)
  return data
}

export async function addCaseNote(source: ModerationSource, id: string, body: string): Promise<CaseView> {
  const { data } = await apiClient.post<CaseView>(`${mod}/${source}/${id}/notes`, { body })
  return data
}

export async function viewContent(source: ModerationSource, id: string, justification: string): Promise<ReportedContent> {
  const { data } = await apiClient.post<ReportedContent>(`${mod}/${source}/${id}/content`, { justification })
  return data
}

export async function revealAuthor(source: ModerationSource, id: string, justification: string): Promise<ModPerson> {
  const { data } = await apiClient.post<ModPerson>(`${mod}/${source}/${id}/author`, { justification })
  return data
}

export async function hideContent(source: ModerationSource, id: string, note?: string): Promise<CaseView> {
  const { data } = await apiClient.post<CaseView>(`${mod}/${source}/${id}/hide`, note ? { body: note } : undefined)
  return data
}

export async function suspendAuthor(source: ModerationSource, id: string, reason: string): Promise<CaseView> {
  const { data } = await apiClient.post<CaseView>(`${mod}/${source}/${id}/suspend`, { reason })
  return data
}

// ---------------------------------------------------------------- analytics and audit

export async function getPlatformAnalytics(days: number): Promise<PlatformAnalytics> {
  const { data } = await apiClient.get<PlatformAnalytics>(`${base}/analytics`, { params: { days } })
  return data
}

export async function getAudit(f: AuditFilter): Promise<PageResponse<AuditEntry>> {
  const { data } = await apiClient.get<PageResponse<AuditEntry>>(`${base}/audit`, { params: params({ ...f, size: 50 }) })
  return data
}

export async function getAuditActions(): Promise<string[]> {
  const { data } = await apiClient.get<string[]>(`${base}/audit/actions`)
  return data
}
