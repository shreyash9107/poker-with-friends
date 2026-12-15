import { useEffect, useRef, useState, useCallback } from 'react'
import { Client } from '@stomp/stompjs'

export function useRoom(session, onKicked, onInvalid) {
  const [state, setState] = useState(null)
  const [connected, setConnected] = useState(false)
  const [error, setError] = useState(null)
  const [clockOffset, setClockOffset] = useState(0)
  const clientRef = useRef(null)
  const handlers = useRef({ onKicked, onInvalid })
  handlers.current = { onKicked, onInvalid }

  useEffect(() => {
    const proto = location.protocol === 'https:' ? 'wss' : 'ws'
    const client = new Client({
      brokerURL: `${proto}://${location.host}/ws`,
      reconnectDelay: 2000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
    })
    client.onConnect = () => {
      setConnected(true)
      client.subscribe(`/topic/player/${session.token}`, (frame) => {
        const msg = JSON.parse(frame.body)
        if (msg.type === 'state') {
          setState(msg.state)
          setClockOffset(msg.state.serverTime - Date.now())
        } else if (msg.type === 'error') {
          if (msg.message === 'You are not in this room' || msg.message.startsWith('Room not found')) {
            handlers.current.onInvalid(msg.message)
          } else {
            setError(msg.message)
          }
        } else if (msg.type === 'kicked') {
          handlers.current.onKicked()
        }
      })
      client.publish({
        destination: `/app/room/${session.roomCode}/sync`,
        body: JSON.stringify({ token: session.token }),
      })
    }
    client.onWebSocketClose = () => setConnected(false)
    client.activate()
    clientRef.current = client
    return () => {
      client.deactivate()
    }
  }, [session.roomCode, session.token])

  useEffect(() => {
    if (!error) return
    const t = setTimeout(() => setError(null), 4000)
    return () => clearTimeout(t)
  }, [error])

  const send = useCallback(
    (kind, payload = {}) => {
      const client = clientRef.current
      if (!client || !client.connected) {
        setError('Not connected. Reconnecting...')
        return
      }
      client.publish({
        destination: `/app/room/${session.roomCode}/${kind}`,
        body: JSON.stringify({ token: session.token, ...payload }),
      })
    },
    [session.roomCode, session.token],
  )

  return { state, connected, error, send, clockOffset }
}
