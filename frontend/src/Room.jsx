import { useEffect, useState } from 'react'
import { useRoom } from './useRoom'
import Card from './Card'
import ActionBar from './ActionBar'
import Chat from './Chat'
import Lobby from './Lobby'

function useNow(active) {
  const [now, setNow] = useState(Date.now())
  useEffect(() => {
    if (!active) return
    const t = setInterval(() => setNow(Date.now()), 250)
    return () => clearInterval(t)
  }, [active])
  return now
}

function seatPosition(i, n) {
  const angle = Math.PI / 2 + (i * 2 * Math.PI) / n
  return { left: `${50 + 44 * Math.cos(angle)}%`, top: `${50 + 40 * Math.sin(angle)}%` }
}

export default function Room({ session, onLeave, onKicked, onInvalid }) {
  const { state, connected, error, send, clockOffset } = useRoom(session, onKicked, onInvalid)
  const now = useNow(true) + clockOffset

  if (!state) {
    return (
      <main className="loading">
        <p>{connected ? 'Joining room...' : 'Connecting to the table...'}</p>
        <p className="muted small">The free server can take about a minute to wake up.</p>
      </main>
    )
  }

  const meId = state.me.id
  const isHost = state.hostId === meId
  const players = state.players
  const myIndex = Math.max(0, players.findIndex((p) => p.id === meId))
  const ordered = players.map((_, i) => players[(myIndex + i) % players.length])
  const me = players.find((p) => p.id === meId)
  const nameOf = (id) => players.find((p) => p.id === id)?.name || 'Someone'
  const winners = new Set(state.lastResult?.pots.flatMap((p) => p.winnerIds) || [])

  function leave() {
    if (confirm('Leave this room? You will lose your seat and chips.')) {
      send('leave')
      onLeave()
    }
  }

  return (
    <div className="room">
      <header className="topbar">
        <div className="brand"><span className="logo">♠</span> Poker with Friends</div>
        <div className="room-meta">
          <span>Room <strong className="mono">{state.code}</strong></span>
          <span>Blinds {state.settings.smallBlind}/{state.settings.bigBlind}</span>
          {state.handNumber > 0 && <span>Hand #{state.handNumber}</span>}
          <span className={`conn ${connected ? 'ok' : 'bad'}`}>{connected ? 'Connected' : 'Reconnecting...'}</span>
          <button className="ghost" onClick={leave}>Leave</button>
        </div>
      </header>

      <div className="room-body">
        <section className="table-area">
          {!state.started ? (
            <Lobby state={state} isHost={isHost} send={send} />
          ) : (
            <>
              <div className="felt">
                <div className="center">
                  <div className="community">
                    {[0, 1, 2, 3, 4].map((i) =>
                      state.community[i] ? <Card key={i} code={state.community[i]} /> : <div key={i} className="card slot" />,
                    )}
                  </div>
                  <div className="pot">Pot {state.pot.toLocaleString()}</div>
                  {state.lastResult && (
                    <div className="result">
                      {state.lastResult.pots.map((pot, i) => (
                        <div key={i}>
                          {pot.winnerIds.map(nameOf).join(' & ')} {pot.winnerIds.length > 1 ? 'split' : 'wins'} {pot.amount.toLocaleString()}
                          {pot.handLabel ? ` with ${pot.handLabel}` : ''}
                          {state.lastResult.pots.length > 1 ? (i === 0 ? ' (main pot)' : ' (side pot)') : ''}
                        </div>
                      ))}
                      {state.nextHandAt > 0 && (
                        <div className="muted small">Next hand in {Math.max(0, Math.ceil((state.nextHandAt - now) / 1000))}s</div>
                      )}
                    </div>
                  )}
                  {!state.lastResult && state.stage !== 'PREFLOP' && state.stage !== 'FLOP' && state.stage !== 'TURN' && state.stage !== 'RIVER' && (
                    <div className="result muted">Waiting for at least 2 players with chips...</div>
                  )}
                </div>
                {ordered.map((p, i) => (
                  <Seat
                    key={p.id}
                    p={p}
                    style={seatPosition(i, ordered.length)}
                    isMe={p.id === meId}
                    myHole={state.me.hole}
                    state={state}
                    now={now}
                    winner={winners.has(p.id)}
                    canKick={isHost && p.id !== meId}
                    onKick={() => confirm(`Remove ${p.name} from the room?`) && send('kick', { targetId: p.id })}
                  />
                ))}
              </div>
              <ActionBar state={state} me={me} send={send} />
            </>
          )}
          {error && <div className="toast">{error}</div>}
        </section>
        <Chat chat={state.chat} meId={meId} send={send} />
      </div>
    </div>
  )
}

function Seat({ p, style, isMe, myHole, state, now, winner, canKick, onKick }) {
  const turn = state.currentPlayerId === p.id
  const left = turn && state.turnDeadline ? Math.max(0, state.turnDeadline - now) : 0
  const badges = []
  if (state.dealerId === p.id) badges.push('D')
  if (state.smallBlindId === p.id && state.stage !== 'WAITING') badges.push('SB')
  if (state.bigBlindId === p.id && state.stage !== 'WAITING') badges.push('BB')

  let status = null
  if (!p.connected) status = 'Offline'
  else if (p.sittingOut) status = 'Sitting out'
  else if (p.folded) status = 'Folded'
  else if (p.allIn) status = 'All-in'
  else if (p.chips === 0 && !p.inHand) status = 'Busted'
  else if (!p.inHand && state.handNumber > 0) status = 'Next hand'

  const cards = isMe ? myHole : p.shownCards
  return (
    <div className={`seat${turn ? ' turn' : ''}${p.folded ? ' folded' : ''}${winner ? ' winner' : ''}${isMe ? ' me' : ''}`} style={style}>
      <div className="seat-cards">
        {cards && cards.length > 0
          ? cards.map((c) => <Card key={c} code={c} small />)
          : p.hasCards && [0, 1].map((i) => <Card key={i} hidden small />)}
      </div>
      <div className="seat-box">
        <div className="seat-name">
          {p.name}{isMe && ' (you)'}
          {canKick && <button className="kick" title="Remove player" onClick={onKick}>×</button>}
        </div>
        <div className="seat-chips mono">{p.chips.toLocaleString()}</div>
        {p.shownHand && <div className="seat-hand">{p.shownHand}</div>}
        {status && <div className="seat-status">{status}</div>}
        {badges.length > 0 && (
          <div className="badges">{badges.map((b) => <span key={b} className={`badge b-${b}`}>{b}</span>)}</div>
        )}
        {turn && <div className="timer"><div style={{ width: `${(left / 30000) * 100}%` }} /></div>}
      </div>
      {p.bet > 0 && <div className="seat-bet mono">{p.bet.toLocaleString()}</div>}
    </div>
  )
}
