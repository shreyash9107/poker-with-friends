import { useEffect, useRef, useState } from 'react'

export default function Chat({ chat, meId, send }) {
  const [text, setText] = useState('')
  const listRef = useRef(null)

  useEffect(() => {
    const el = listRef.current
    if (el) el.scrollTop = el.scrollHeight
  }, [chat.length])

  function submit(e) {
    e.preventDefault()
    if (!text.trim()) return
    send('chat', { text })
    setText('')
  }

  return (
    <aside className="chat">
      <h2>Chat</h2>
      <div className="chat-list" ref={listRef}>
        {chat.map((m, i) =>
          m.system ? (
            <div key={i} className="chat-msg system">{m.text}</div>
          ) : (
            <div key={i} className={`chat-msg${m.playerId === meId ? ' mine' : ''}`}>
              <strong>{m.name}</strong> {m.text}
            </div>
          ),
        )}
      </div>
      <form onSubmit={submit}>
        <input value={text} maxLength={200} onChange={(e) => setText(e.target.value)} placeholder="Say something..." />
        <button type="submit">Send</button>
      </form>
    </aside>
  )
}
