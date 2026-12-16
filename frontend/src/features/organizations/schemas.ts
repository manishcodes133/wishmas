import { z } from 'zod'

/** Client-side validation. It mirrors the backend rules; the backend remains the authority. */
const safeText = /^[^\p{Cc}<>]*$/u
const multiline = /^[^<>\p{Cc}]*(?:[\r\n]+[^<>\p{Cc}]*)*$/u
const httpsUrl = /^https:\/\/[A-Za-z0-9](?:[A-Za-z0-9.-]*[A-Za-z0-9])?(?::[0-9]{1,5})?(?:[/?#][^\s<>"'\\@]*)?$/

const optionalHttps = (label: string) =>
  z
    .string()
    .trim()
    .max(500, `${label} is too long`)
    .refine((value) => value === '' || httpsUrl.test(value), `Enter a valid link starting with https://`)

export const organizationSchema = z.object({
  name: z.string().trim().min(2, 'Enter at least 2 characters').max(100, 'Name is too long').regex(safeText, 'Name contains invalid characters'),
  type: z.enum(['COMPANY', 'PRIVATE_GROUP', 'COMMUNITY']),
  description: z.string().trim().max(1000, 'Description is too long').regex(multiline, 'Description contains invalid characters'),
  logoUrl: optionalHttps('Logo link'),
  contactEmail: z
    .string()
    .trim()
    .max(254, 'Email is too long')
    .refine((value) => value === '' || z.email().safeParse(value).success, 'Enter a valid email address'),
  websiteUrl: optionalHttps('Website'),
  visibility: z.enum(['PRIVATE', 'PUBLIC']),
})
export type OrganizationValues = z.infer<typeof organizationSchema>

export const emptyOrganization: OrganizationValues = {
  name: '',
  type: 'COMPANY',
  description: '',
  logoUrl: '',
  contactEmail: '',
  websiteUrl: '',
  visibility: 'PRIVATE',
}

