export type PageItem = number | 'ellipsis-start' | 'ellipsis-end'

/**
 * Page numbers to display (0-based, like the API's PageResponse.page). Always shows the first and
 * last page and `siblings` pages either side of the current one.
 */
export function getPaginationRange(page: number, totalPages: number, siblings = 1): PageItem[] {
  if (totalPages <= 0) return []
  const totalNumbers = siblings * 2 + 5 // first, last, current, 2 ellipses
  if (totalPages <= totalNumbers) return Array.from({ length: totalPages }, (_, i) => i)

  const start = Math.max(page - siblings, 1)
  const end = Math.min(page + siblings, totalPages - 2)
  const items: PageItem[] = [0]
  if (start > 1) items.push('ellipsis-start')
  for (let i = start; i <= end; i++) items.push(i)
  if (end < totalPages - 2) items.push('ellipsis-end')
  items.push(totalPages - 1)
  return items
}
