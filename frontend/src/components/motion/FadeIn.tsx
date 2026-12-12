import { motion, type HTMLMotionProps } from 'framer-motion'

export interface FadeInProps extends HTMLMotionProps<'div'> {
  /** Element to render; use "li" inside lists so markup stays valid. */
  as?: 'div' | 'li' | 'section'
  delay?: number
  /** Vertical offset in px to rise from. */
  y?: number
}

/** Fades content in once when it scrolls into view. Movement is dropped for reduced-motion users. */
export function FadeIn({ as = 'div', delay = 0, y = 16, children, ...props }: FadeInProps) {
  const Component = motion[as] as typeof motion.div
  return (
    <Component
      initial={{ opacity: 0, y }}
      whileInView={{ opacity: 1, y: 0 }}
      viewport={{ once: true, margin: '-60px' }}
      transition={{ duration: 0.5, delay, ease: [0.22, 1, 0.36, 1] }}
      {...props}
    >
      {children}
    </Component>
  )
}
