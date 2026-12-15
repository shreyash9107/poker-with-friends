const key = (code) => `poker:${code}`

export function saveSession(s) {
  localStorage.setItem(key(s.roomCode), JSON.stringify(s))
  localStorage.setItem('poker:last', s.roomCode)
}

export function loadSession(code) {
  try {
    return JSON.parse(localStorage.getItem(key(code)))
  } catch {
    return null
  }
}

export function clearSession(code) {
  localStorage.removeItem(key(code))
}

export function roomFromUrl() {
  const code = new URLSearchParams(location.search).get('room')
  return code ? code.trim().toUpperCase() : null
}

export function setUrlRoom(code) {
  const url = code ? `?room=${code}` : location.pathname
  history.replaceState(null, '', url)
}

export async function api(path, body) {
  const res = await fetch(`/api/rooms${path}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  const data = await res.json().catch(() => ({}))
  if (!res.ok) throw new Error(data.error || 'Something went wrong')
  return data
}
