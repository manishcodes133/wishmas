/** Visual designs for the server's card template keys (GameCatalog.CARD_TEMPLATES). */
export const cardDesigns: Record<string, { label: string; greeting: string; emoji: string; background: string; ink: string }> = {
  SNOWY_NIGHT: { label: 'Snowy night', greeting: 'Merry Christmas', emoji: '❄️', background: 'linear-gradient(160deg, #0b1d3a 0%, #24467a 100%)', ink: '#ffffff' },
  GINGERBREAD: { label: 'Gingerbread', greeting: 'Sweet holidays', emoji: '🍪', background: 'linear-gradient(160deg, #7a4a20 0%, #c98b4a 100%)', ink: '#fff8ee' },
  CANDY_CANE: {
    label: 'Candy cane',
    greeting: 'Season’s greetings',
    emoji: '🍬',
    background: 'repeating-linear-gradient(45deg, #ffffff 0 16px, #c8102e 16px 32px)',
    ink: '#8a1220',
  },
  GOLDEN_STAR: { label: 'Golden star', greeting: 'Shine bright', emoji: '⭐', background: 'linear-gradient(160deg, #2b1d00 0%, #c9a227 100%)', ink: '#fff8e1' },
  REINDEER: { label: 'Reindeer', greeting: 'Happy holidays', emoji: '🦌', background: 'linear-gradient(160deg, #5c3b1e 0%, #a8743f 100%)', ink: '#ffffff' },
  MISTLETOE: { label: 'Mistletoe', greeting: 'With love this Christmas', emoji: '🌿', background: 'linear-gradient(160deg, #1f5f3f 0%, #4c9a6a 100%)', ink: '#ffffff' },
  FIREPLACE: { label: 'Cosy fireplace', greeting: 'Warm wishes', emoji: '🔥', background: 'linear-gradient(160deg, #6b1a0d 0%, #e0762b 100%)', ink: '#fff8ee' },
  WINTER_FOREST: { label: 'Winter forest', greeting: 'Peace and joy', emoji: '🌲', background: 'linear-gradient(160deg, #102e21 0%, #2e6b4a 100%)', ink: '#ffffff' },
}
