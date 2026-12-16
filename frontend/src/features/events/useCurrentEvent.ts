import { useOutletContext } from 'react-router'
import type { WishmasEvent } from './types'

/** The event loaded by EventFrame, for the pages rendered inside it. */
export function useCurrentEvent(): WishmasEvent {
  return useOutletContext<WishmasEvent>()
}
