import { motion } from 'framer-motion'
import { useLocation, useOutlet } from 'react-router'

/**
 * Route outlet with a short cross-fade on navigation (a response to the user's click, not decoration). Enter-only (no exit) so navigation is never
 * delayed; MotionConfig reducedMotion="user" disables the movement for users who ask for it.
 */
export function AnimatedOutlet({ className }: { className?: string }) {
  const location = useLocation()
  const outlet = useOutlet()
  return (
    <motion.div
      key={location.pathname}
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      transition={{ duration: 0.18, ease: 'easeOut' }}
      className={className}
    >
      {outlet}
    </motion.div>
  )
}
