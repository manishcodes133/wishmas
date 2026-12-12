import { useEffect } from 'react'

const APP_NAME = 'Wishmas'

/** Sets the browser tab title for the current page, e.g. "Events · Wishmas". */
export function useDocumentTitle(title?: string): void {
  useEffect(() => {
    document.title = title ? `${title} · ${APP_NAME}` : APP_NAME
  }, [title])
}
