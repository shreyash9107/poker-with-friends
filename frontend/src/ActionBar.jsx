import { useEffect, useState } from 'react'

export default function ActionBar({ state, me, send }) {
  const o = state.me.options
  const [raiseTo, setRaiseTo] = useState(0)

  useEffect(() => {
    if (o) setRaiseTo(o.minRaiseTo)
  }, [o?.minRaiseTo, state.currentPlayerId, state.stage])

  if (!me) return null

  if (!o) {
    const canRebuy = state.settings.allowRebuy && me.chips === 0 && !(me.inHand && !me.folded && isRunning(state))
    const current = state.players.find((p) => p.id === state.currentPlayerId)
    return (
      <div className="actionbar idle">
        {canRebuy ? (
          <>
            <span>You are out of chips.</span>
            <button className="primary" onClick={() => send('rebuy')}>Rebuy {state.settings.startingChips.toLocaleString()}</button>
          </>
        ) : me.chips === 0 && !me.inHand ? (
          <span className="muted">You are out of chips. Rebuys are off in this room.</span>
        ) : current ? (
          <span className="muted">Waiting for {current.name}...</span>
        ) : (
          <span className="muted">&nbsp;</span>
        )}
      </div>
    )
  }

  const pot = state.pot
  const clamp = (v) => Math.max(o.minRaiseTo, Math.min(o.maxRaiseTo, Math.round(v)))
  const presets = [
    ['Min', o.minRaiseTo],
    ['½ Pot', clamp(state.currentBet + (pot + o.callAmount) / 2)],
    ['Pot', clamp(state.currentBet + pot + o.callAmount)],
  ]
  const act = (action, amount) => send('action', { action, amount })
  const raiseLabel = state.currentBet === 0 ? 'Bet' : 'Raise to'

  return (
    <div className="actionbar">
      <button className="danger" onClick={() => act('FOLD')}>Fold</button>
      {o.canCheck ? (
        <button onClick={() => act('CHECK')}>Check</button>
      ) : (
        <button onClick={() => act('CALL')}>Call {o.callAmount.toLocaleString()}</button>
      )}
      {o.canRaise && o.minRaiseTo < o.maxRaiseTo && (
        <div className="raise">
          <div className="presets">
            {presets.map(([label, v]) => (
              <button key={label} className="ghost small" onClick={() => setRaiseTo(v)}>{label}</button>
            ))}
          </div>
          <input type="range" min={o.minRaiseTo} max={o.maxRaiseTo} step={state.settings.smallBlind}
            value={raiseTo} onChange={(e) => setRaiseTo(Number(e.target.value))} />
          <input type="number" className="mono" min={o.minRaiseTo} max={o.maxRaiseTo} value={raiseTo}
            onChange={(e) => setRaiseTo(Number(e.target.value))} />
          <button className="primary" onClick={() => act('RAISE', clamp(raiseTo))}>{raiseLabel} {clamp(raiseTo).toLocaleString()}</button>
        </div>
      )}
      {(o.canRaise || o.callAmount >= me.chips) && (
        <button className="allin" onClick={() => act('ALL_IN')}>All-in {(me.bet + me.chips).toLocaleString()}</button>
      )}
    </div>
  )
}

function isRunning(state) {
  return ['PREFLOP', 'FLOP', 'TURN', 'RIVER'].includes(state.stage)
}
