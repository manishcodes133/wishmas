import { motion } from 'framer-motion'
import type { ReactNode } from 'react'

/** Reveals a headline word by word. `children` are strings or elements (e.g. an emphasised word). */
export function WordReveal({ words, className }: { words: ReactNode[]; className?: string }) {
  return (
    <span className={className}>
      {words.map((word, index) => (
        <span key={index} className="inline-block overflow-hidden pb-[0.12em] align-bottom">
          <motion.span
            className="inline-block"
            initial={{ y: '110%', opacity: 0 }}
            animate={{ y: 0, opacity: 1 }}
            transition={{ duration: 0.7, delay: 0.1 + index * 0.07, ease: [0.22, 1, 0.36, 1] }}
          >
            {word}
            {index < words.length - 1 ? ' ' : ''}
          </motion.span>
        </span>
      ))}
    </span>
  )
}
