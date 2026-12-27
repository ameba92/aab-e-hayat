<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import Toast from 'primevue/toast'
import { useToast } from 'primevue/usetoast'
import ProgressSpinner from 'primevue/progressspinner'
import { api } from './api'
import { CITIES, calculatePrayerTimes } from './utils/prayerTimes'
import { APP_VERSION, checkUpdatesAndFeed, recordAnonymousTelemetry } from './utils/telemetry'
import {
  getOtaMeta,
  loadCachedOtaCommandments,
  mergeOtaIntoCommandments,
  syncCommandmentsOta
} from './utils/otaSync'
import SwipeReader from './components/SwipeReader.vue'
import DashboardView from './components/DashboardView.vue'
import FavoritesView from './components/FavoritesView.vue'
import QiblaView from './components/QiblaView.vue'
import PrayerTimesView from './components/PrayerTimesView.vue'
import ShareStudioDialog from './components/ShareStudioDialog.vue'
import OnboardingModal from './components/OnboardingModal.vue'

const toast = useToast()

const loading = ref(true)
const activeTab = ref('swipe') // 'swipe' | 'namaz' | 'qibla' | 'dashboard' | 'favorites'
const commandments = ref([])
const stats = ref({
  total: 100,
  favorites_count: 0,
  read_count: 1,
  practiced_count: 0,
  notes_count: 0,
  completion_pct: 1,
  streak_days: 1,
  daily_id: 1,
  last_viewed_id: 1,
  background: 'bg-emerald-sanctuary.jpg',
  bg_mode: 'per_commandment',
  show_arabic: false,
  categories: [],
  top_surahs: []
})

const currentId = ref(1)
const swipeFilter = ref({ type: 'all', value: null })
const activeBackground = ref('bg-emerald-sanctuary.jpg')
const bgMode = ref('per_commandment')
const showArabic = ref(false) // Disabled by default as requested
const SHOW_EN_KEY = 'aab_e_hayat_show_english_v1'
function loadShowEnglish() {
  try {
    return localStorage.getItem(SHOW_EN_KEY) === '1'
  } catch {
    return false
  }
}
const showEnglish = ref(loadShowEnglish()) // Disabled by default as requested

const shareVisible = ref(false)
const shareTarget = ref(null)
const ONBOARD_KEY = 'aab_e_hayat_onboarded_v1'
const onboardingVisible = ref(false)
try {
  onboardingVisible.value = !localStorage.getItem(ONBOARD_KEY)
} catch {
  onboardingVisible.value = false
}
function completeOnboarding() {
  onboardingVisible.value = false
  try {
    localStorage.setItem(ONBOARD_KEY, '1')
  } catch {
    // ignore
  }
}
const updateInfo = ref(null)
const updateBannerDismissed = ref(false)
const remoteAnnouncements = ref([])
const otaMeta = ref(getOtaMeta())
const otaSyncing = ref(false)
const worshipSubTab = ref('namaz')

const FONT_SCALE_KEY = 'aab_e_hayat_font_scale_v1'
const FONT_SCALE_STEPS = [0.88, 1.0, 1.16, 1.32]
function loadFontScale() {
  try {
    const val = Number(localStorage.getItem(FONT_SCALE_KEY))
    if (Number.isFinite(val) && val >= 0.8 && val <= 1.45) return val
  } catch {
    // ignore
  }
  return 1.0
}
const fontScale = ref(loadFontScale())

const UI_THEME_KEY = 'aab_e_hayat_ui_theme_v1'
function loadUiTheme() {
  try {
    const t = localStorage.getItem(UI_THEME_KEY)
    if (t === 'midone' || t === 'primevue') return t
  } catch {
    // ignore
  }
  return 'primevue'
}
const uiTheme = ref(loadUiTheme())

function applyThemeToDoc(theme) {
  if (typeof document !== 'undefined') {
    document.documentElement.setAttribute('data-ui-theme', theme)
  }
}
applyThemeToDoc(uiTheme.value)

function setUiTheme(theme) {
  uiTheme.value = theme === 'midone' ? 'midone' : 'primevue'
  applyThemeToDoc(uiTheme.value)
  try {
    localStorage.setItem(UI_THEME_KEY, uiTheme.value)
  } catch {
    // ignore
  }
  syncHomeWidget()
  toast.add({
    severity: 'success',
    summary: uiTheme.value === 'midone' ? 'میڈون کلین تھیم فعال ✓' : 'زمرد محراب تھیم فعال ✓',
    detail: uiTheme.value === 'midone' ? 'روشن اور صاف ڈے لائٹ ڈیزائن' : 'کلاسک سنہری و زمرد ڈیزائن',
    life: 1800
  })
}

function toggleUiTheme() {
  setUiTheme(uiTheme.value === 'midone' ? 'primevue' : 'midone')
}

function setFontScale(scale) {
  fontScale.value = scale
  try {
    localStorage.setItem(FONT_SCALE_KEY, String(scale))
  } catch {
    // ignore
  }
}

function cycleFontScale() {
  const idx = FONT_SCALE_STEPS.findIndex((s) => Math.abs(s - fontScale.value) < 0.05)
  const next = FONT_SCALE_STEPS[(idx + 1) % FONT_SCALE_STEPS.length]
  setFontScale(next)
  const labels = { 0.88: 'چھوٹا', 1.0: 'درمیانہ', 1.16: 'بڑا', 1.32: 'بہت بڑا (بزرگوں کے لیے)' }
  toast.add({
    severity: 'info',
    summary: `اردو خط کا سائز: ${labels[next] || ''}`,
    life: 1600
  })
}

function openWorshipSection(sectionKey) {
  worshipSubTab.value = sectionKey
  switchTab('namaz')
}

// Shared persistent location for Qibla & Namaz Timings
const LOC_STORAGE_KEY = 'aab_e_hayat_location_v1'
function loadSavedLocation() {
  try {
    const raw = localStorage.getItem(LOC_STORAGE_KEY)
    if (raw) return JSON.parse(raw)
  } catch {
    // ignore
  }
  const def = CITIES[0]
  return {
    mode: 'city',
    name: def.name,
    label_ur: def.label_ur,
    lat: def.lat,
    lng: def.lng,
    tz: def.tz
  }
}
const userLocation = ref(loadSavedLocation())

function handleUpdateLocation(loc) {
  userLocation.value = loc
  try {
    localStorage.setItem(LOC_STORAGE_KEY, JSON.stringify(loc))
  } catch {
    // ignore
  }
  toast.add({
    severity: 'success',
    summary: 'مقام اپڈیٹ ہو گیا',
    detail: loc.label_ur,
    life: 2400
  })
}

function handleDetectGps() {
  // Prefer Native Android LocationManager (reliable even when WebView geolocation is blocked!)
  if (typeof window.AabEHayatNative?.requestNativeLocation === 'function') {
    toast.add({
      severity: 'info',
      summary: 'GPS مقام تلاش کیا جا رہا ہے...',
      detail: 'براہِ کرم لوکیشن آن رکھیں۔',
      life: 2000
    })
    window.__onNativeLocation = (lat, lng) => {
      const tz = -new Date().getTimezoneOffset() / 60
      handleUpdateLocation({
        mode: 'gps',
        name: 'GPS',
        label_ur: `GPS مقام (${lat.toFixed(2)}°, ${lng.toFixed(2)}°)`,
        lat,
        lng,
        tz
      })
    }
    window.__onNativeLocationError = () => {
      toast.add({
        severity: 'warn',
        summary: 'موبائل GPS بند ہے',
        detail: 'براہِ کرم Location آن کریں یا فہرست سے اپنا شہر منتخب کریں۔',
        life: 3200
      })
    }
    window.AabEHayatNative.requestNativeLocation()
    return
  }

  if (!navigator.geolocation) {
    toast.add({
      severity: 'warn',
      summary: 'GPS دستیاب نہیں',
      detail: 'براہِ کرم فہرست سے اپنا شہر دستی طور پر منتخب کریں۔',
      life: 3200
    })
    return
  }
  toast.add({
    severity: 'info',
    summary: 'مقام تلاش کیا جا رہا ہے...',
    detail: 'براہِ کرم GPS کی اجازت دیں۔',
    life: 2000
  })
  navigator.geolocation.getCurrentPosition(
    (pos) => {
      const lat = pos.coords.latitude
      const lng = pos.coords.longitude
      const tz = -new Date().getTimezoneOffset() / 60
      handleUpdateLocation({
        mode: 'gps',
        name: 'GPS',
        label_ur: `موجودہ GPS مقام (${lat.toFixed(2)}°, ${lng.toFixed(2)}°)`,
        lat,
        lng,
        tz
      })
    },
    () => {
      toast.add({
        severity: 'warn',
        summary: 'GPS لوکیشن حاصل نہیں ہو سکی',
        detail: 'فہرست سے اپنا شہر یا دستی Lat/Lng منتخب کریں۔',
        life: 3500
      })
    },
    { enableHighAccuracy: true, timeout: 10000 }
  )
}

const backgrounds = [
  { file: 'bg-emerald-sanctuary.jpg', label: 'زمرد محراب' },
  { file: 'bg-fajr-courtyard.jpg', label: 'فجر صحن' },
  { file: 'bg-ottoman-night.jpg', label: 'عثمانی شب' }
]

const moods = [
  { key: 'anger', label_ur: 'غصہ و صبر', subtitle_ur: 'سکون اور نرمی', icon: 'pi pi-sun' },
  { key: 'hopeless', label_ur: 'مایوسی و امید', subtitle_ur: 'اللہ کی رحمت', icon: 'pi pi-sparkles' },
  { key: 'family', label_ur: 'والدین و خاندان', subtitle_ur: 'رشتوں کے حقوق', icon: 'pi pi-home' },
  { key: 'money', label_ur: 'رزق و معاملات', subtitle_ur: 'حلال و سخاوت', icon: 'pi pi-wallet' },
  { key: 'relations', label_ur: 'معاشرہ و صلح', subtitle_ur: 'حسنِ سلوک', icon: 'pi pi-users' },
  { key: 'justice', label_ur: 'حق و انصاف', subtitle_ur: 'سچائی اور عدل', icon: 'pi pi-shield' },
  { key: 'purity', label_ur: 'پاکیزگی و اخلاق', subtitle_ur: 'تزکیہ نفس', icon: 'pi pi-star' },
  { key: 'faith', label_ur: 'ایمان و حکمت', subtitle_ur: 'توحید و علم', icon: 'pi pi-book' }
]

const swipeDeck = computed(() => {
  if (swipeFilter.value.type === 'favorites') {
    return commandments.value.filter((c) => c.is_favorite)
  }
  if (swipeFilter.value.type === 'category') {
    return commandments.value.filter((c) => c.category === swipeFilter.value.value)
  }
  if (swipeFilter.value.type === 'mood') {
    return commandments.value.filter((c) => (c.moods || []).includes(swipeFilter.value.value))
  }
  return commandments.value
})

const activeCommandment = computed(() => {
  return commandments.value.find((c) => c.id === currentId.value) || commandments.value[0] || null
})

const resolvedBackdropUrl = computed(() => {
  if (bgMode.value === 'per_commandment' && activeCommandment.value?.bg_image) {
    return `/backgrounds/cards/${activeCommandment.value.bg_image}`
  }
  return `/backgrounds/${activeBackground.value}`
})

const shareTargetBgUrl = computed(() => {
  if (shareTarget.value?.bg_image) {
    return `/backgrounds/cards/${shareTarget.value.bg_image}`
  }
  return resolvedBackdropUrl.value
})

const swipeDeckTitle = computed(() => {
  if (swipeFilter.value.type === 'favorites') return 'پسندیدہ احکام'
  if (swipeFilter.value.type === 'category') {
    const found = (stats.value.categories || []).find((c) => c.key === swipeFilter.value.value)
    return found ? `موضوع: ${found.label_ur}` : 'منتخب موضوع'
  }
  if (swipeFilter.value.type === 'mood') {
    const found = moods.find((m) => m.key === swipeFilter.value.value)
    return found ? `کیفیت: ${found.label_ur}` : 'کیفیت'
  }
  return 'احکامِ قرآن'
})

function switchTab(tab) {
  activeTab.value = tab
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

function syncHomeWidget(customNextPrayer = null) {
  if (typeof window.AabEHayatNative?.updateHomeWidget !== 'function') return
  const daily =
    commandments.value.find((c) => c.id === stats.value.daily_id) ||
    commandments.value[0]
  if (!daily) return
  let nextLabel = customNextPrayer
  if (!nextLabel) {
    const loc = userLocation.value
    const list = calculatePrayerTimes({ date: new Date(), lat: loc.lat, lng: loc.lng, tzOffsetHours: loc.tz })
    const now = new Date()
    const curMins = now.getHours() * 60 + now.getMinutes()
    const next = list.find((p) => p.alertable && p.h24 * 60 + p.minute > curMins) || list[0]
    nextLabel = `${next.name_ur} • ${next.formatted}`
  }
  try {
    if (typeof window.AabEHayatNative?.setWidgetTheme === 'function') {
      window.AabEHayatNative.setWidgetTheme(uiTheme.value)
    }
    window.AabEHayatNative.updateHomeWidget(daily.id, daily.text_ur, daily.reference_ur, nextLabel)
  } catch {
    // ignore
  }
}

async function refreshAll(initial = false) {
  try {
    const [items, st] = await Promise.all([api.getCommandments(), api.getStats()])
    const cachedOta = loadCachedOtaCommandments()
    const { merged } = cachedOta ? mergeOtaIntoCommandments(items, cachedOta) : { merged: items }
    commandments.value = merged
    stats.value = st
    if (initial) {
      currentId.value = st.last_viewed_id || 1
      activeBackground.value = st.background || 'bg-emerald-sanctuary.jpg'
      bgMode.value = st.bg_mode || 'per_commandment'
      showArabic.value = st.show_arabic === true
      syncHomeWidget()
    }
  } catch (err) {
    toast.add({ severity: 'error', summary: 'رابطہ ناکام', detail: err.message, life: 4000 })
  } finally {
    loading.value = false
  }
}

async function runOtaSync(manual = false) {
  if (otaSyncing.value || commandments.value.length === 0) return
  otaSyncing.value = true
  try {
    const res = await syncCommandmentsOta(commandments.value)
    if (res.ok) {
      otaMeta.value = res.meta
      if (res.changedCount > 0) {
        commandments.value = res.merged
        syncHomeWidget()
        toast.add({
          severity: 'success',
          summary: 'احکامِ قرآن کا مواد اپ ڈیٹ ہو گیا',
          detail: `${res.changedCount} احکام میں تازہ اصلاحات شامل ہو گئیں۔`,
          life: 3200
        })
      } else if (manual) {
        toast.add({
          severity: 'info',
          summary: 'تمام احکام تازہ ترین ہیں ✓',
          detail: 'تازہ ترین مواد پہلے سے محفوظ ہے۔',
          life: 2400
        })
      }
    } else if (manual) {
      toast.add({
        severity: 'warn',
        summary: 'انٹرنیٹ دستیاب نہیں',
        detail: 'آن لائن ہونے پر احکام خودکار طور پر اپ ڈیٹ ہو جائیں گے۔',
        life: 2800
      })
    }
  } finally {
    otaSyncing.value = false
  }
}

async function handleToggleFavorite(id) {
  try {
    navigator.vibrate?.(14)
    const res = await api.toggleFavorite(id)
    const item = commandments.value.find((c) => c.id === id)
    if (item) item.is_favorite = res.is_favorite
    stats.value = await api.getStats()

    toast.add({
      severity: res.is_favorite ? 'success' : 'info',
      summary: res.is_favorite ? 'پسندیدہ میں شامل ہو گیا' : 'پسندیدہ سے ہٹا دیا گیا',
      detail: `حکم نمبر ${id}`,
      life: 1800
    })

    if (swipeFilter.value.type === 'favorites' && swipeDeck.value.length > 0) {
      if (!swipeDeck.value.some((c) => c.id === currentId.value)) {
        currentId.value = swipeDeck.value[0].id
      }
    }
  } catch (err) {
    toast.add({ severity: 'error', summary: 'خرابی', detail: err.message, life: 3000 })
  }
}

async function handleTogglePracticed(id) {
  try {
    navigator.vibrate?.(16)
    const res = await api.togglePracticed(id)
    const item = commandments.value.find((c) => c.id === id)
    if (item) item.is_practiced = res.is_practiced
    stats.value = await api.getStats()
    toast.add({
      severity: res.is_practiced ? 'success' : 'info',
      summary: res.is_practiced ? 'ماشاءاللہ! عمل میں شامل ہو گیا' : 'عمل کی فہرست سے ہٹایا گیا',
      detail: `حکم نمبر ${id}`,
      life: 1800
    })
  } catch (err) {
    toast.add({ severity: 'error', summary: 'خرابی', detail: err.message, life: 3000 })
  }
}

async function handleSaveNote({ id, note }) {
  try {
    const res = await api.saveNote(id, note)
    const item = commandments.value.find((c) => c.id === id)
    if (item) item.note = res.note
    stats.value = await api.getStats()
    toast.add({
      severity: 'success',
      summary: res.note ? 'ذاتی نوٹ محفوظ ہو گیا' : 'ذاتی نوٹ حذف ہو گیا',
      detail: `حکم نمبر ${id}`,
      life: 1800
    })
  } catch (err) {
    toast.add({ severity: 'error', summary: 'خرابی', detail: err.message, life: 3000 })
  }
}

async function handleMarkRead(id) {
  try {
    await api.markProgress(id)
    const item = commandments.value.find((c) => c.id === id)
    if (item && !item.is_read) item.is_read = true
    stats.value = await api.getStats()
  } catch {
    // non-fatal
  }
}

async function handleToggleArabic() {
  showArabic.value = !showArabic.value
  try {
    await api.savePreferences({ show_arabic: showArabic.value })
  } catch {
    // keep local
  }
}

function handleToggleEnglish() {
  showEnglish.value = !showEnglish.value
  try {
    localStorage.setItem(SHOW_EN_KEY, showEnglish.value ? '1' : '0')
  } catch {
    // ignore
  }
}

async function handleSelectBackground(file) {
  activeBackground.value = file
  bgMode.value = 'fixed'
  try {
    await api.savePreferences({ background: file, bg_mode: 'fixed' })
  } catch {
    // keep local
  }
}

async function handleSetBgMode(mode) {
  bgMode.value = mode
  try {
    await api.savePreferences({ bg_mode: mode })
  } catch {
    // keep local
  }
}

function openInSwipe(id) {
  swipeFilter.value = { type: 'all', value: null }
  currentId.value = id
  switchTab('swipe')
}

function startCategorySwipe(catKey) {
  swipeFilter.value = { type: 'category', value: catKey }
  const first = commandments.value.find((c) => c.category === catKey)
  if (first) currentId.value = first.id
  switchTab('swipe')
}

function startMoodSwipe(moodKey) {
  swipeFilter.value = { type: 'mood', value: moodKey }
  const first = commandments.value.find((c) => (c.moods || []).includes(moodKey))
  if (first) currentId.value = first.id
  switchTab('swipe')
}

function startFavoritesSwipe() {
  const firstFav = commandments.value.find((c) => c.is_favorite)
  if (!firstFav) {
    toast.add({
      severity: 'info',
      summary: 'کوئی پسندیدہ حکم نہیں',
      detail: 'پہلے کسی حکم کو دل کے بٹن سے محفوظ کریں۔',
      life: 2400
    })
    return
  }
  swipeFilter.value = { type: 'favorites', value: null }
  currentId.value = firstFav.id
  switchTab('swipe')
}

function openShare(item) {
  shareTarget.value = item
  shareVisible.value = true
}

function clearFilter() {
  swipeFilter.value = { type: 'all', value: null }
}

async function copyCommandment(item) {
  const text = `${item.id}. ﴿ ${item.arabic_ayah} ﴾\n${item.text_ur} (${item.reference_ur}) — آبِ حیات`
  try {
    await navigator.clipboard.writeText(text)
    toast.add({ severity: 'success', summary: 'کاپی ہو گیا', detail: item.reference_ur, life: 1800 })
  } catch {
    toast.add({ severity: 'warn', summary: 'کاپی دستیاب نہیں', detail: text, life: 2800 })
  }
}

// Android hardware/gesture back button handler
function registerBackHandler() {
  window.__aabEHayatHandleBack = () => {
    if (shareVisible.value) {
      shareVisible.value = false
      return true
    }
    if (activeTab.value !== 'swipe') {
      switchTab('swipe')
      return true
    }
    if (swipeFilter.value.type !== 'all') {
      clearFilter()
      return true
    }
    return false
  }
}

onMounted(async () => {
  registerBackHandler()
  await refreshAll(true)
  runOtaSync(false)
  recordAnonymousTelemetry()
  checkUpdatesAndFeed().then((info) => {
    if (!info) return
    remoteAnnouncements.value = info.announcements || []
    if (info.updateAvailable) {
      updateInfo.value = info
    }
  })
})

onUnmounted(() => {
  delete window.__aabEHayatHandleBack
})
</script>

<template>
  <div class="app-shell" :data-ui-theme="uiTheme" :style="{ '--urdu-scale': fontScale }">
    <Toast position="top-center" style="margin-top: 66px" />

    <!-- Luminous Per-Commandment Unique Islamic Background -->
    <div
      class="bg-backdrop"
      :style="{ backgroundImage: `url(${resolvedBackdropUrl})` }"
      aria-hidden="true"
    ></div>
    <div class="bg-overlay" aria-hidden="true"></div>

    <!-- Fixed Urdu-Only Top Header -->
    <header class="top-nav-wrap">
      <nav class="top-nav" aria-label="بنیادی مینیو">
        <div class="brand-group" @click="switchTab('swipe')">
          <img src="/app-icon.png" alt="آبِ حیات" class="brand-icon-img" />
          <div class="brand-titles">
            <span class="brand-title">آبِ حیات</span>
            <span class="brand-sub">احکامِ قرآن</span>
          </div>
        </div>

        <div class="nav-pills desktop-only" role="tablist">
          <button type="button" role="tab" class="nav-pill" :class="{ active: activeTab === 'swipe' }" @click="switchTab('swipe')">
            <i class="pi pi-book"></i>
            <span>احکام</span>
          </button>
          <button type="button" role="tab" class="nav-pill" :class="{ active: activeTab === 'namaz' }" @click="switchTab('namaz')">
            <i class="pi pi-clock"></i>
            <span>نماز</span>
          </button>
          <button type="button" role="tab" class="nav-pill" :class="{ active: activeTab === 'qibla' }" @click="switchTab('qibla')">
            <i class="pi pi-compass"></i>
            <span>قبلہ</span>
          </button>
          <button type="button" role="tab" class="nav-pill" :class="{ active: activeTab === 'dashboard' }" @click="switchTab('dashboard')">
            <i class="pi pi-objects-column"></i>
            <span>ڈیش بورڈ</span>
          </button>
          <button type="button" role="tab" class="nav-pill" :class="{ active: activeTab === 'favorites' }" @click="switchTab('favorites')">
            <i class="pi pi-heart-fill"></i>
            <span>پسندیدہ</span>
            <span v-if="stats.favorites_count > 0" class="fav-pill-badge">{{ stats.favorites_count }}</span>
          </button>
        </div>

        <div class="nav-tools">
          <button
            type="button"
            class="theme-toggle-btn"
            :title="uiTheme === 'midone' ? 'زمرد محراب (ڈارک) پر جائیں' : 'میڈون کلین (روشن) پر جائیں'"
            :aria-label="uiTheme === 'midone' ? 'زمرد محراب تھیم' : 'میڈون کلین تھیم'"
            @click="toggleUiTheme"
          >
            <i :class="uiTheme === 'midone' ? 'pi pi-moon' : 'pi pi-sun'"></i>
          </button>
          <div class="bg-switcher" aria-label="پس منظر منتخب کریں">
            <button
              type="button"
              class="bg-mode-btn"
              :class="{ active: bgMode === 'per_commandment' }"
              title="ہر حکم کا اپنا پسِ منظر"
              @click="handleSetBgMode('per_commandment')"
            >
              <i class="pi pi-images"></i>
            </button>
            <button
              v-for="bg in backgrounds"
              :key="bg.file"
              type="button"
              class="bg-thumb"
              :class="{ active: bgMode === 'fixed' && activeBackground === bg.file }"
              :style="{ backgroundImage: `url(/backgrounds/${bg.file})` }"
              :aria-label="bg.label"
              @click="handleSelectBackground(bg.file)"
            ></button>
          </div>
        </div>
      </nav>
    </header>

    <!-- Main View -->
    <main class="main-content" :class="{ 'is-reader-view': activeTab === 'swipe' }">
      <!-- Non-intrusive In-App Update Banner -->
      <div
        v-if="updateInfo?.updateAvailable && !updateBannerDismissed"
        class="sanctuary-panel"
        style="margin-bottom: 12px; padding: 10px 14px; display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; border-color: rgba(243, 215, 125, 0.7); background: linear-gradient(135deg, rgba(217, 180, 74, 0.22), rgba(16, 185, 129, 0.22))"
      >
        <div style="display: flex; align-items: center; gap: 8px; font-size: 0.86rem; color: #fcfaf2">
          <i class="pi pi-download" style="color: #f3d77d"></i>
          <span>نیا ورژن <strong>v{{ updateInfo.latestVersion }}</strong> دستیاب ہے! (موجودہ: v{{ APP_VERSION }})</span>
        </div>
        <div style="display: flex; align-items: center; gap: 6px">
          <a
            :href="updateInfo.releaseUrl"
            target="_blank"
            rel="noopener"
            style="background: #f3d77d; color: #061814; padding: 5px 12px; border-radius: 10px; font-size: 0.8rem; font-weight: 700; text-decoration: none"
          >
            اپڈیٹ ڈاؤن لوڈ کریں
          </a>
          <button
            type="button"
            style="border: none; background: transparent; color: #c5d4ce; cursor: pointer; padding: 4px"
            aria-label="بند کریں"
            @click="updateBannerDismissed = true"
          >
            <i class="pi pi-times"></i>
          </button>
        </div>
      </div>

      <div v-if="loading" style="min-height: 60vh; display: grid; place-items: center">
        <ProgressSpinner />
      </div>

      <SwipeReader
        v-else-if="activeTab === 'swipe'"
        :deck="swipeDeck"
        v-model:currentId="currentId"
        :deckTitle="swipeDeckTitle"
        :isFiltered="swipeFilter.type !== 'all'"
        :showArabic="showArabic"
        :showEnglish="showEnglish"
        :fontScale="fontScale"
        @cycle-font-scale="cycleFontScale"
        @toggle-favorite="handleToggleFavorite"
        @toggle-practiced="handleTogglePracticed"
        @toggle-arabic="handleToggleArabic"
        @toggle-english="handleToggleEnglish"
        @save-note="handleSaveNote"
        @open-share="openShare"
        @clear-filter="clearFilter"
        @copy-commandment="copyCommandment"
        @mark-read="handleMarkRead"
      />

      <PrayerTimesView
        v-else-if="activeTab === 'namaz'"
        :location="userLocation"
        :initialSubTab="worshipSubTab"
        @update-location="handleUpdateLocation"
        @detect-gps="handleDetectGps"
        @next-prayer-updated="(label) => syncHomeWidget(label)"
        @notify="(msg) => toast.add({ ...msg, life: 2800 })"
      />

      <QiblaView
        v-else-if="activeTab === 'qibla'"
        :location="userLocation"
        @update-location="handleUpdateLocation"
        @detect-gps="handleDetectGps"
        @notify="(msg) => toast.add({ ...msg, life: 2800 })"
      />

      <DashboardView
        v-else-if="activeTab === 'dashboard'"
        :commandments="commandments"
        :stats="stats"
        :backgrounds="backgrounds"
        :activeBackground="activeBackground"
        :bgMode="bgMode"
        :moods="moods"
        :announcements="remoteAnnouncements"
        :otaMeta="otaMeta"
        :otaSyncing="otaSyncing"
        :fontScale="fontScale"
        :uiTheme="uiTheme"
        @sync-ota="runOtaSync(true)"
        @update-font-scale="setFontScale"
        @update-ui-theme="setUiTheme"
        @open-worship="openWorshipSection"
        @open-in-swipe="openInSwipe"
        @start-category-swipe="startCategorySwipe"
        @start-mood-swipe="startMoodSwipe"
        @start-favorites-swipe="startFavoritesSwipe"
        @go-favorites="switchTab('favorites')"
        @toggle-favorite="handleToggleFavorite"
        @toggle-practiced="handleTogglePracticed"
        @open-share="openShare"
        @select-background="handleSelectBackground"
        @set-bg-mode="handleSetBgMode"
        @notify="(msg) => toast.add({ ...msg, life: 2600 })"
      />

      <FavoritesView
        v-else
        :commandments="commandments"
        @open-in-swipe="openInSwipe"
        @start-favorites-swipe="startFavoritesSwipe"
        @toggle-favorite="handleToggleFavorite"
        @open-share="openShare"
        @copy-commandment="copyCommandment"
        @go-explore="switchTab('swipe')"
      />
    </main>

    <!-- Fixed Mobile Bottom Navigation Bar (5 Urdu Tabs) -->
    <nav class="mobile-bottom-nav five-tabs" aria-label="موبائل مینیو">
      <button type="button" class="mobile-nav-item" :class="{ active: activeTab === 'swipe' }" @click="switchTab('swipe')">
        <i class="pi pi-book"></i>
        <span>احکام</span>
      </button>
      <button type="button" class="mobile-nav-item" :class="{ active: activeTab === 'namaz' }" @click="switchTab('namaz')">
        <i class="pi pi-clock"></i>
        <span>نماز</span>
      </button>
      <button type="button" class="mobile-nav-item" :class="{ active: activeTab === 'qibla' }" @click="switchTab('qibla')">
        <i class="pi pi-compass"></i>
        <span>قبلہ</span>
      </button>
      <button type="button" class="mobile-nav-item" :class="{ active: activeTab === 'dashboard' }" @click="switchTab('dashboard')">
        <i class="pi pi-objects-column"></i>
        <span>ڈیش بورڈ</span>
      </button>
      <button type="button" class="mobile-nav-item" :class="{ active: activeTab === 'favorites' }" @click="switchTab('favorites')">
        <span class="mobile-icon-wrap">
          <i class="pi pi-heart-fill"></i>
          <span v-if="stats.favorites_count > 0" class="mobile-badge">{{ stats.favorites_count }}</span>
        </span>
        <span>پسندیدہ</span>
      </button>
    </nav>

    <!-- Social Media Share Studio Dialog -->
    <ShareStudioDialog
      v-model:visible="shareVisible"
      :commandment="shareTarget"
      :bgUrl="shareTargetBgUrl"
      :showArabic="showArabic"
      :showEnglish="showEnglish"
      @notify="(msg) => toast.add({ ...msg, life: 2400 })"
    />

    <!-- Friendly 10-Second First-Launch Onboarding -->
    <OnboardingModal
      v-model:visible="onboardingVisible"
      :location="userLocation"
      :fontScale="fontScale"
      :uiTheme="uiTheme"
      @update-location="handleUpdateLocation"
      @detect-gps="handleDetectGps"
      @update-font-scale="setFontScale"
      @update-ui-theme="setUiTheme"
      @finish="completeOnboarding"
    />
  </div>
</template>
