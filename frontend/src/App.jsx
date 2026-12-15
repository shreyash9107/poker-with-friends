import { useState } from 'react'
import Home from './Home'
import Room from './Room'
import { clearSession, loadSession, roomFromUrl, saveSession, setUrlRoom } from './session'

export default function App() {
  const urlRoom = roomFromUrl()
  const [session, setSession] = useState(() => (urlRoom ? loadSession(urlRoom) : null))
  const [notice, setNotice] = useState(null)

  function joined(res) {
    saveSession(res)
    setUrlRoom(res.roomCode)
    setNotice(null)
    setSession(res)
  }

  function exit(message, keepCode) {
    if (session) clearSession(session.roomCode)
    setUrlRoom(keepCode ? session?.roomCode : null)
    setNotice(message || null)
    setSession(null)
  }

  if (!session) {
    return <Home initialCode={urlRoom} notice={notice} onJoined={joined} />
  }
  return (
    <Room
      key={session.token}
      session={session}
      onLeave={() => exit()}
      onKicked={() => exit('The host removed you from the room.')}
      onInvalid={(msg) => exit(msg === 'You are not in this room' ? 'Your seat expired. Join again.' : msg, msg === 'You are not in this room')}
    />
  )
}
