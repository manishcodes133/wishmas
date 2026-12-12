import { motion } from 'framer-motion'
import { useLocation, useOutlet } from 'react-router'

/**
 * Route outlet with a short fade/rise on navigation. Enter-only (no exit) so navigation is never
 * delayed; MotionConfig reducedMotion="user" disables the movement for users who ask for it.
 */
export function AnimatedOutlet({ className }: { className?: string }) {
  const location = useLocation()
  const outlet = useOutlet()
  return (
    <motion.div
      key={location.pathname}
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25, ease: [0.22, 1, 0.36, 1] }}
      className={className}
    >
      {outlet}
    </motion.div>
  )
}
