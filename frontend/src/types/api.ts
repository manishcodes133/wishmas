/**
 * Shapes shared with the backend. Keep in sync with
 * backend/src/main/java/com/wishmas/common/api/{ApiError,PageResponse}.java.
 */

export interface FieldViolation {
  field: string
  message: string
}

/** Error body returned by every backend endpoint on failure. */
export interface ApiErrorBody {
  timestamp: string
  status: number
  code: string
  message: string
  path: string
  requestId?: string
  errors?: FieldViolation[]
}

/** Envelope for paginated collections. Successful single resources are returned unwrapped. */
export interface PageResponse<T> {
  items: T[]
  page: number
  size: number
  totalItems: number
  totalPages: number
  hasNext: boolean
}
