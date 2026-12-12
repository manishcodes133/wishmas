import { describe, expect, it } from 'vitest'
import { getPaginationRange } from '@/components/navigation/paginationRange'
import { formatBytes, matchesAccept } from './files'
import { initials } from './initials'

describe('getPaginationRange', () => {
  it('lists every page when there are few', () => {
    expect(getPaginationRange(0, 5)).toEqual([0, 1, 2, 3, 4])
  })
  it('collapses the middle with ellipses', () => {
    expect(getPaginationRange(5, 12)).toEqual([0, 'ellipsis-start', 4, 5, 6, 'ellipsis-end', 11])
  })
  it('omits the leading ellipsis near the start and trailing near the end', () => {
    expect(getPaginationRange(1, 12)).toEqual([0, 1, 2, 'ellipsis-end', 11])
    expect(getPaginationRange(11, 12)).toEqual([0, 'ellipsis-start', 10, 11])
  })
  it('returns nothing for zero pages', () => {
    expect(getPaginationRange(0, 0)).toEqual([])
  })
})

describe('file helpers', () => {
  const png = new File(['x'], 'photo.PNG', { type: 'image/png' })
  it('matches MIME types, wildcards and extensions', () => {
    expect(matchesAccept(png, 'image/png')).toBe(true)
    expect(matchesAccept(png, 'image/*')).toBe(true)
    expect(matchesAccept(png, '.png')).toBe(true)
    expect(matchesAccept(png, 'application/pdf, .pdf')).toBe(false)
    expect(matchesAccept(png)).toBe(true)
  })
  it('formats sizes', () => {
    expect(formatBytes(512)).toBe('512 B')
    expect(formatBytes(2048)).toBe('2 KB')
    expect(formatBytes(5 * 1024 * 1024)).toBe('5.0 MB')
  })
})

describe('initials', () => {
  it('uses first and last name', () => {
    expect(initials('Alex Morgan')).toBe('AM')
    expect(initials('  priya  ')).toBe('P')
    expect(initials('Mary Jane Watson')).toBe('MW')
    expect(initials('')).toBe('')
  })
})
