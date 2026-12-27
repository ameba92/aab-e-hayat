// Offline-first Over-the-Air (OTA) content sync for Aab-e-Hayat 100 Commandments.
// Works 100% offline from bundled Rust data + localStorage cache; silently syncs updates
// from GitHub whenever online without touching user favorites, notes, or progress.

const OTA_URL =
  'https://raw.githubusercontent.com/ameba92/aab-e-hayat/main/data/commandments.json'
const OTA_CACHE_KEY = 'aab_e_hayat_ota_commandments_v1'
const OTA_META_KEY = 'aab_e_hayat_ota_meta_v1'

function isValidOtaList(list) {
  if (!Array.isArray(list) || list.length < 100) return false
  for (const item of list) {
    if (
      !item ||
      typeof item.id !== 'number' ||
      typeof item.text_ur !== 'string' ||
      item.text_ur.trim().length === 0 ||
      typeof item.reference_ur !== 'string' ||
      item.reference_ur.trim().length === 0
    ) {
      return false
    }
  }
  return true
}

export function loadCachedOtaCommandments() {
  try {
    const raw = localStorage.getItem(OTA_CACHE_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw)
    return isValidOtaList(parsed) ? parsed : null
  } catch {
    return null
  }
}

export function getOtaMeta() {
  try {
    const raw = localStorage.getItem(OTA_META_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

export function mergeOtaIntoCommandments(baseItems, otaItems) {
  if (!Array.isArray(baseItems) || !Array.isArray(otaItems) || otaItems.length === 0) {
    return { merged: baseItems || [], changedCount: 0 }
  }
  const byId = new Map()
  for (const row of otaItems) {
    byId.set(row.id, row)
  }

  let changedCount = 0
  const merged = baseItems.map((item) => {
    const fresh = byId.get(item.id)
    if (!fresh) return item

    const updated = {
      ...item,
      arabic_ayah: fresh.arabic_ayah ?? item.arabic_ayah,
      text_ur: fresh.text_ur ?? item.text_ur,
      text_en: fresh.text_en ?? item.text_en,
      surah_ur: fresh.surah_ur ?? item.surah_ur,
      surah_en: fresh.surah_en ?? item.surah_en,
      ayah: fresh.ayah ?? item.ayah,
      reference_ur: fresh.reference_ur ?? item.reference_ur,
      reference_en: fresh.reference_en ?? item.reference_en,
      category: fresh.category ?? item.category,
      category_ur: fresh.category_ur ?? item.category_ur,
      moods: Array.isArray(fresh.moods) ? fresh.moods : item.moods,
      bg_image: fresh.bg_image ?? item.bg_image
    }

    if (
      updated.text_ur !== item.text_ur ||
      updated.text_en !== item.text_en ||
      updated.arabic_ayah !== item.arabic_ayah ||
      updated.reference_ur !== item.reference_ur ||
      updated.reference_en !== item.reference_en ||
      updated.surah_ur !== item.surah_ur ||
      updated.ayah !== item.ayah ||
      updated.category_ur !== item.category_ur
    ) {
      changedCount++
    }
    return updated
  })

  return { merged, changedCount }
}

export async function syncCommandmentsOta(currentItems) {
  if (typeof navigator !== 'undefined' && navigator.onLine === false) {
    return { ok: false, offline: true, changedCount: 0, merged: currentItems }
  }
  try {
    const res = await fetch(`${OTA_URL}?_t=${Date.now()}`, {
      method: 'GET',
      cache: 'no-store'
    })
    if (!res.ok) {
      return { ok: false, status: res.status, changedCount: 0, merged: currentItems }
    }
    const remoteList = await res.json()
    if (!isValidOtaList(remoteList)) {
      return { ok: false, invalid: true, changedCount: 0, merged: currentItems }
    }

    const { merged, changedCount } = mergeOtaIntoCommandments(currentItems, remoteList)
    const meta = {
      syncedAt: new Date().toISOString(),
      count: remoteList.length
    }
    try {
      localStorage.setItem(OTA_CACHE_KEY, JSON.stringify(remoteList))
      localStorage.setItem(OTA_META_KEY, JSON.stringify(meta))
    } catch {
      // ignore storage quota errors
    }

    return { ok: true, changedCount, merged, meta }
  } catch {
    return { ok: false, networkError: true, changedCount: 0, merged: currentItems }
  }
}
