const SUITS = { s: '♠', h: '♥', d: '♦', c: '♣' }

export default function Card({ code, hidden, small, highlight }) {
  if (hidden || !code) {
    return <div className={`card back${small ? ' small' : ''}`} aria-label="Hidden card" />
  }
  const rank = code[0] === 'T' ? '10' : code[0]
  const suit = code[1]
  const red = suit === 'h' || suit === 'd'
  return (
    <div className={`card${red ? ' red' : ''}${small ? ' small' : ''}${highlight ? ' highlight' : ''}`} aria-label={code}>
      <span className="rank">{rank}</span>
      <span className="suit">{SUITS[suit]}</span>
    </div>
  )
}
