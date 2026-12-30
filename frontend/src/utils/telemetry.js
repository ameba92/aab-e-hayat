// Privacy-first anonymous install/DAU counter & in-app update checker for Aab-e-Hayat
// Zero personal data collected: no name, email, GPS, notes, or favorites ever leave the device.

export const APP_VERSION = '2.7.1'
export const APP_VERSION_LABEL = '2.7.1-beta'
export const APP_BUILD_CODE = 2007001
const COUNTER_NS = 'aab-e-hayat-ameba92'
const FEED_URL =
  'https://raw.githubusercontent.com/ameba92/aab-e-hayat/main/announcements/feed.json'
const INSTALL_KEY = 'aab_e_hayat_install_recorded_v1'
const DAU_KEY = 'aab_e_hayat_last_dau_day_v1'
const VERSION_PING_KEY = 'aab_e_hayat_ver_recorded'

function todayKey() {
  const d = new Date()
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

async function pingCounter(counterName) {
  try {
    const res = await fetch(
      `https://abacus.jasoncameron.dev/hit/${COUNTER_NS}/${encodeURIComponent(counterName)}`,
      {
        method: 'GET',
        mode: 'cors',
        cache: 'no-store'
      }
    )
    return res.ok
  } catch {
    return false
  }
}

export async function recordAnonymousTelemetry() {
  if (typeof navigator !== 'undefined' && navigator.onLine === false) return
  try {
    // 1. Unique first-time install ping
    if (!localStorage.getItem(INSTALL_KEY)) {
      const ok = await pingCounter('installs')
      if (ok) localStorage.setItem(INSTALL_KEY, todayKey())
    }

    // 2. Version adoption ping (once per version)
    const verTag = `v${APP_VERSION.replace(/\./g, '-')}`
    if (localStorage.getItem(VERSION_PING_KEY) !== verTag) {
      const ok = await pingCounter(`version-${verTag}`)
      if (ok) localStorage.setItem(VERSION_PING_KEY, verTag)
    }

    // 3. Daily active session ping (at most once per calendar day)
    const today = todayKey()
    if (localStorage.getItem(DAU_KEY) !== today) {
      const ok = await pingCounter('active-days')
      await pingCounter(`dau-${today}`)
      if (ok) localStorage.setItem(DAU_KEY, today)
    }
  } catch {
    // Completely silent when offline
  }
}

export function compareSemver(a, b) {
  const pa = String(a || '0.0.0').replace(/^v/i, '').split('.').map(Number)
  const pb = String(b || '0.0.0').replace(/^v/i, '').split('.').map(Number)
  for (let i = 0; i < 3; i++) {
    const diff = (pa[i] || 0) - (pb[i] || 0)
    if (diff !== 0) return diff
  }
  return 0
}

export async function checkUpdatesAndFeed() {
  try {
    const res = await fetch(FEED_URL, { cache: 'no-store' })
    if (!res.ok) return null
    const data = await res.json()
    const latest = data.latest_version || APP_VERSION
    const updateAvailable = compareSemver(latest, APP_VERSION) > 0
    return {
      updateAvailable,
      latestVersion: latest,
      releaseUrl: 'https://github.com/ameba92/aab-e-hayat/releases/latest',
      announcements: Array.isArray(data.announcements) ? data.announcements : []
    }
  } catch {
    return null
  }
}
