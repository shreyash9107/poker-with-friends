import { useEffect, useState } from 'react'

export default function Lobby({ state, isHost, send }) {
  const s = state.settings
  const [form, setForm] = useState(s)
  const [copied, setCopied] = useState(false)
  const link = `${location.origin}/?room=${state.code}`

  useEffect(() => setForm(s), [s.startingChips, s.smallBlind, s.bigBlind, s.allowRebuy])

  const dirty = form.startingChips !== s.startingChips || form.smallBlind !== s.smallBlind
    || form.bigBlind !== s.bigBlind || form.allowRebuy !== s.allowRebuy

  async function copy() {
    try {
      await navigator.clipboard.writeText(link)
      setCopied(true)
      setTimeout(() => setCopied(false), 1500)
    } catch {
      prompt('Copy this link', link)
    }
  }

  const num = (key) => (e) => setForm({ ...form, [key]: Number(e.target.value) })

  return (
    <div className="lobby">
      <h2>Waiting for players</h2>
      <div className="share">
        <div>
          <div className="muted small">Room code</div>
          <div className="big-code mono">{state.code}</div>
        </div>
        <div className="share-link">
          <input readOnly value={link} onFocus={(e) => e.target.select()} />
          <button onClick={copy}>{copied ? 'Copied' : 'Copy link'}</button>
        </div>
      </div>

      <h3>Players ({state.players.length}/8)</h3>
      <ul className="lobby-players">
        {state.players.map((p) => (
          <li key={p.id}>
            <span className={`dot ${p.connected ? 'on' : 'off'}`} />
            {p.name}
            {p.id === state.hostId && <span className="tag">Host</span>}
            {p.id === state.me.id && <span className="tag">You</span>}
            {isHost && p.id !== state.me.id && (
              <button className="ghost small" onClick={() => send('kick', { targetId: p.id })}>Kick</button>
            )}
          </li>
        ))}
      </ul>

      <h3>Table settings</h3>
      {isHost ? (
        <form
          className="settings"
          onSubmit={(e) => {
            e.preventDefault()
            send('settings', form)
          }}
        >
          <label>Starting chips<input type="number" min={1} value={form.startingChips} onChange={num('startingChips')} /></label>
          <label>Small blind<input type="number" min={1} value={form.smallBlind} onChange={num('smallBlind')} /></label>
          <label>Big blind<input type="number" min={1} value={form.bigBlind} onChange={num('bigBlind')} /></label>
          <label className="check">
            <input type="checkbox" checked={form.allowRebuy} onChange={(e) => setForm({ ...form, allowRebuy: e.target.checked })} />
            Allow rebuys
          </label>
          <button type="submit" disabled={!dirty}>Save settings</button>
        </form>
      ) : (
        <p className="muted">
          {s.startingChips.toLocaleString()} starting chips · Blinds {s.smallBlind}/{s.bigBlind} · Rebuys {s.allowRebuy ? 'on' : 'off'}
        </p>
      )}

      {isHost ? (
        <button className="primary start" disabled={state.players.length < 2 || dirty} onClick={() => send('start')}>
          {state.players.length < 2 ? 'Need at least 2 players' : dirty ? 'Save settings first' : 'Start game'}
        </button>
      ) : (
        <p className="muted">Waiting for the host to start the game...</p>
      )}
    </div>
  )
}
