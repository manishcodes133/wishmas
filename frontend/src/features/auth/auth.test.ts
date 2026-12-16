import { describe, expect, it } from 'vitest'
import { safeNextPath } from './safeNext'
import { changePasswordSchema, loginSchema, registerSchema, resetPasswordSchema } from './schemas'

const valid = { fullName: 'Amelia Santos', email: 'amelia@example.com', password: 'correct horse battery', confirmPassword: 'correct horse battery', acceptTerms: true }
const issues = (r: { success: boolean; error?: { issues: { path: PropertyKey[]; message: string }[] } }) => r.error?.issues.map((i) => `${String(i.path[0])}: ${i.message}`) ?? []

describe('safeNextPath', () => {
  it.each(['/app/wishlist', '/organizer/events/1?tab=a'])('allows same-site path %s', (p) => expect(safeNextPath(p)).toBe(p))
  it.each(['https://evil.example', '//evil.example', '/\\evil.example', 'javascript:alert(1)', 'app', '', null, undefined])('rejects %s', (p) =>
    expect(safeNextPath(p)).toBe('/app'),
  )
  it('never bounces back to an auth page', () => {
    expect(safeNextPath('/login?next=/app')).toBe('/app')
    expect(safeNextPath('/reset-password')).toBe('/app')
  })
})

describe('registerSchema', () => {
  it('accepts a valid registration', () => expect(registerSchema.safeParse(valid).success).toBe(true))
  it('requires terms, matching passwords, a valid email and a long enough password', () => {
    expect(issues(registerSchema.safeParse({ ...valid, acceptTerms: false }))).toContain('acceptTerms: You must accept the terms to create an account')
    expect(issues(registerSchema.safeParse({ ...valid, confirmPassword: 'different password' }))).toContain('confirmPassword: Passwords do not match')
    expect(registerSchema.safeParse({ ...valid, email: 'nope' }).success).toBe(false)
    expect(registerSchema.safeParse({ ...valid, password: 'short', confirmPassword: 'short' }).success).toBe(false)
  })
  it('rejects markup in the name and passwords over 72 bytes', () => {
    expect(registerSchema.safeParse({ ...valid, fullName: '<script>' }).success).toBe(false)
    const long = 'é'.repeat(40)
    expect(registerSchema.safeParse({ ...valid, password: long, confirmPassword: long }).success).toBe(false)
  })
})

describe('other auth schemas', () => {
  it('login needs an email and a password', () => {
    expect(loginSchema.safeParse({ email: 'a@example.com', password: 'x' }).success).toBe(true)
    expect(loginSchema.safeParse({ email: 'a@example.com', password: '' }).success).toBe(false)
  })
  it('reset password enforces the policy and confirmation', () => {
    expect(resetPasswordSchema.safeParse({ password: 'correct horse battery', confirmPassword: 'correct horse battery' }).success).toBe(true)
    expect(resetPasswordSchema.safeParse({ password: 'correct horse battery', confirmPassword: 'other' }).success).toBe(false)
  })
  it('change password requires the current password', () => {
    expect(changePasswordSchema.safeParse({ currentPassword: '', newPassword: 'correct horse battery', confirmPassword: 'correct horse battery' }).success).toBe(false)
  })
})
