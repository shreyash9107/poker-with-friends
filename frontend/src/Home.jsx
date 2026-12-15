import { useState } from 'react'
import { api } from './session'

export default function Home({ initialCode, notice, onJoined }) {
  const [name, setName] = useState(localStorage.getItem('poker:name') || '')
  const [code, setCode] = useState(initialCode || '')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  async function submit(kind) {
    setError(null)
    if (!name.trim()) {
      setError('Enter a nickname first')
      return
    }
    if (kind === 'join' && code.trim().length !== 6) {
      setError('Room codes are 6 characters')
      return
    }
    setBusy(true)
    try {
      localStorage.setItem('poker:name', name.trim())
      const res = kind === 'create'
        ? await api('', { name })
        : await api(`/${code.trim().toUpperCase()}/join`, { name })
      onJoined(res)
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <main className="home">
      <div className="home-card">
        <h1><span className="logo">♠</span> Poker with Friends</h1>
        <p className="muted">Texas Hold'em, No-Limit. Play chips only.</p>
        {notice && <p className="notice">{notice}</p>}
        <label>
          Nickname
          <input value={name} maxLength={20} onChange={(e) => setName(e.target.value)} placeholder="e.g. Shreyash" autoFocus />
        </label>
        <div className="home-actions">
          <section>
            <h2>Join a room</h2>
            <input
              value={code}
              maxLength={6}
              onChange={(e) => setCode(e.target.value.toUpperCase())}
              onKeyDown={(e) => e.key === 'Enter' && submit('join')}
              placeholder="ROOM CODE"
              className="code-input"
            />
            <button disabled={busy} onClick={() => submit('join')}>Join</button>
          </section>
          <div className="divider">or</div>
          <section>
            <h2>Host a game</h2>
            <p className="muted small">Get a code to share with friends.</p>
            <button className="primary" disabled={busy} onClick={() => submit('create')}>Create room</button>
          </section>
        </div>
        {error && <p className="error">{error}</p>}
      </div>
    </main>
  )
}
