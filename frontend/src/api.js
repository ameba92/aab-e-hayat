const isTauri = () =>
  typeof window !== 'undefined' &&
  typeof window.__TAURI__?.core?.invoke === 'function'

async function tauriInvoke(cmd, args = {}) {
  return window.__TAURI__.core.invoke(cmd, args)
}

async function httpRequest(path, options = {}) {
  const res = await fetch(path, {
    headers: {
      'Content-Type': 'application/json',
      ...(options.headers || {})
    },
    ...options
  })
  if (!res.ok) {
    const text = await res.text()
    throw new Error(`API ${res.status}: ${text}`)
  }
  return res.json()
}

export const api = {
  isNativeAndroid() {
    return isTauri()
  },
  getCommandments() {
    return isTauri()
      ? tauriInvoke('get_commandments')
      : httpRequest('/api/commandments')
  },
  getStats() {
    return isTauri()
      ? tauriInvoke('get_stats')
      : httpRequest('/api/stats')
  },
  toggleFavorite(id) {
    return isTauri()
      ? tauriInvoke('toggle_favorite', { id })
      : httpRequest(`/api/favorites/${id}/toggle`, { method: 'POST' })
  },
  togglePracticed(id) {
    return isTauri()
      ? tauriInvoke('toggle_practiced', { id })
      : httpRequest(`/api/practiced/${id}/toggle`, { method: 'POST' })
  },
  saveNote(id, note) {
    return isTauri()
      ? tauriInvoke('save_note', { id, note })
      : httpRequest(`/api/notes/${id}`, {
          method: 'POST',
          body: JSON.stringify({ note })
        })
  },
  markProgress(id) {
    return isTauri()
      ? tauriInvoke('mark_progress', { id })
      : httpRequest(`/api/progress/${id}`, { method: 'POST' })
  },
  savePreferences(prefs) {
    return isTauri()
      ? tauriInvoke('save_preferences', { prefs })
      : httpRequest('/api/preferences', {
          method: 'POST',
          body: JSON.stringify(prefs)
        })
  }
}
