<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import Button from 'primevue/button'
import Select from 'primevue/select'
import InputNumber from 'primevue/inputnumber'
import ToggleSwitch from 'primevue/toggleswitch'
import Tag from 'primevue/tag'
import {
  ASR_JURISTICS,
  CALC_METHODS,
  CITIES,
  calculatePrayerTimes,
  calculateTahajjudWindow
} from '../utils/prayerTimes'
import { getHijriDate, loadHijriOffset } from '../utils/hijriCalendar'
import { JUMMAH_SUNNAHS } from '../data/dailyWorshipData'
import DailyWorshipHub from './DailyWorshipHub.vue'
import PersonalToolsPanel from './PersonalToolsPanel.vue'

const props = defineProps({
  location: { type: Object, required: true },
  initialSubTab: { type: String, default: 'namaz' }
})

const emit = defineEmits(['update-location', 'detect-gps', 'notify', 'next-prayer-updated'])

const SETTINGS_KEY = 'aab_e_hayat_namaz_settings_v2'
const TASBEEH_KEY = 'aab_e_hayat_tasbeeh_v1'
const JUMMAH_KEY = 'aab_e_hayat_jummah_v1'

const subTab = ref(props.initialSubTab || 'namaz') // 'namaz' | 'azkar' | 'asma' | 'tracker' | 'tasbeeh' | 'ramadan'
watch(
  () => props.initialSubTab,
  (val) => {
    if (val) subTab.value = val
  }
)

const hijriOffset = ref(loadHijriOffset())
const hijriToday = computed(() => getHijriDate(now.value, hijriOffset.value))
const showJummahPanel = ref(new Date().getDay() === 5)

function loadJummahChecks() {
  try {
    const raw = localStorage.getItem(JUMMAH_KEY)
    if (raw) return JSON.parse(raw)
  } catch {
    // ignore
  }
  return {}
}
const jummahChecks = ref(loadJummahChecks())
function toggleJummahSunnah(key) {
  jummahChecks.value = { ...jummahChecks.value, [key]: !jummahChecks.value[key] }
  navigator.vibrate?.(12)
  try {
    localStorage.setItem(JUMMAH_KEY, JSON.stringify(jummahChecks.value))
  } catch {
    // ignore
  }
}
function openDuroodTasbeeh() {
  selectZikrPreset('durood')
  subTab.value = 'tasbeeh'
}

const AZAN_OPTIONS = [
  { key: 'makkah', label_ur: 'اذانِ مکہ مکرمہ (مسجد الحرام)', file: '/audio/azan_makkah.mp3' },
  { key: 'madinah', label_ur: 'اذانِ مدینہ منورہ (مسجد نبوی)', file: '/audio/azan_madinah.mp3' },
  { key: 'mishary', label_ur: 'اذانِ شیخ مشاری العفاسی', file: '/audio/azan_mishary.mp3' },
  { key: 'default', label_ur: 'موبائل ڈیفالٹ الارم', file: null }
]

const FATIMAH_STAGES = [
  { key: 'subhan', arabic: 'سُبْحَانَ اللَّهِ', urdu: 'تسبیحِ فاطمہ — مرحلہ 1 از 3 (اللہ پاک ہے)', limit: 33, start: 0 },
  { key: 'hamd', arabic: 'الْحَمْدُ لِلَّهِ', urdu: 'تسبیحِ فاطمہ — مرحلہ 2 از 3 (تمام تعریفیں اللہ کے لیے)', limit: 33, start: 33 },
  { key: 'akbar', arabic: 'اللَّهُ أَكْبَرُ', urdu: 'تسبیحِ فاطمہ — مرحلہ 3 از 3 (اللہ سب سے بڑا ہے)', limit: 34, start: 66 }
]

const ZIKR_PRESETS = [
  { key: 'fatimah', arabic: 'تسبیحِ فاطمہ ؓ', urdu: '33 سبحان اللہ ← 33 الحمدللہ ← 34 اللہ اکبر', target: 100, autoFlow: true },
  { key: 'subhanallah', arabic: 'سُبْحَانَ اللَّهِ', urdu: 'اللہ پاک ہے', target: 33 },
  { key: 'alhamdulillah', arabic: 'الْحَمْدُ لِلَّهِ', urdu: 'تمام تعریفیں اللہ کے لیے ہیں', target: 33 },
  { key: 'allahuakbar', arabic: 'اللَّهُ أَكْبَرُ', urdu: 'اللہ سب سے بڑا ہے', target: 34 },
  { key: 'astaghfirullah', arabic: 'أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ', urdu: 'میں اللہ عظیم سے مغفرت مانگتا ہوں', target: 100 },
  { key: 'kalima', arabic: 'لَا إِلَٰهَ إِلَّا اللَّهُ', urdu: 'اللہ کے سوا کوئی معبود نہیں', target: 100 },
  { key: 'durood', arabic: 'اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ', urdu: 'درودِ پاک ﷺ', target: 100 }
]

function loadSettings() {
  try {
    const raw = localStorage.getItem(SETTINGS_KEY) || localStorage.getItem('aab_e_hayat_namaz_settings_v1')
    if (raw) {
      const parsed = JSON.parse(raw)
      return { azanSound: 'makkah', preAlert10Min: true, ...parsed }
    }
  } catch {
    // ignore
  }
  return {
    method: 'karachi',
    asr: 'hanafi',
    leadMinutes: 0,
    preAlert10Min: true,
    azanSound: 'makkah',
    alarms: { fajr: true, dhuhr: true, asr: true, maghrib: true, isha: true }
  }
}

function loadTasbeeh() {
  try {
    const raw = localStorage.getItem(TASBEEH_KEY)
    if (raw) return JSON.parse(raw)
  } catch {
    // ignore
  }
  return {
    presetKey: 'subhanallah',
    count: 0,
    rounds: 0,
    totalAllTime: 0,
    soundEnabled: true
  }
}

const settings = ref(loadSettings())
const tasbeeh = ref(loadTasbeeh())
const now = ref(new Date())
const showManualCoords = ref(false)
const customLat = ref(props.location.lat)
const customLng = ref(props.location.lng)
const customTz = ref(props.location.tz)
const permGranted = ref(true)
const playingPreview = ref(false)
let webAudioPlayer = null
let tickTimer = null
const firedTodayKeys = new Set()

watch(
  () => props.location,
  (loc) => {
    customLat.value = loc.lat
    customLng.value = loc.lng
    customTz.value = loc.tz
  },
  { deep: true }
)

const prayers = computed(() =>
  calculatePrayerTimes({
    date: now.value,
    lat: props.location.lat,
    lng: props.location.lng,
    tzOffsetHours: props.location.tz,
    methodKey: settings.value.method,
    asrKey: settings.value.asr
  })
)

const fajrPrayer = computed(() => prayers.value.find((p) => p.key === 'fajr') || prayers.value[0])
const maghribPrayer = computed(() => prayers.value.find((p) => p.key === 'maghrib') || prayers.value[4])
const tahajjudWindow = computed(() => calculateTahajjudWindow(prayers.value))

const nextPrayerInfo = computed(() => {
  const curSecs =
    now.value.getHours() * 3600 + now.value.getMinutes() * 60 + now.value.getSeconds()

  const candidates = prayers.value.filter((p) => p.alertable)
  for (const p of candidates) {
    const pSecs = p.h24 * 3600 + p.minute * 60
    if (pSecs > curSecs) {
      return { prayer: p, remainingSec: pSecs - curSecs }
    }
  }
  const fajr = candidates[0]
  const remaining = 24 * 3600 - curSecs + (fajr.h24 * 3600 + fajr.minute * 60)
  return { prayer: fajr, remainingSec: remaining }
})

// Ramadan Sehri / Iftar live countdown
const ramadanCountdown = computed(() => {
  const curSecs =
    now.value.getHours() * 3600 + now.value.getMinutes() * 60 + now.value.getSeconds()
  const fajrSecs = fajrPrayer.value.h24 * 3600 + fajrPrayer.value.minute * 60
  const maghribSecs = maghribPrayer.value.h24 * 3600 + maghribPrayer.value.minute * 60

  if (curSecs < fajrSecs) {
    return {
      label: 'سحری کے اختتام میں باقی وقت',
      targetName: 'سحری ختم (فجر)',
      targetTime: fajrPrayer.value.formatted,
      sec: fajrSecs - curSecs
    }
  }
  if (curSecs < maghribSecs) {
    return {
      label: 'افطار میں باقی وقت',
      targetName: 'افطار (مغرب)',
      targetTime: maghribPrayer.value.formatted,
      sec: maghribSecs - curSecs
    }
  }
  return {
    label: 'اگلی سحری میں باقی وقت',
    targetName: 'سحری ختم (فجر)',
    targetTime: fajrPrayer.value.formatted,
    sec: 24 * 3600 - curSecs + fajrSecs
  }
})

function formatHMS(totalSec) {
  const s = Math.max(0, totalSec)
  const hh = Math.floor(s / 3600)
  const mm = Math.floor((s % 3600) / 60)
  const ss = s % 60
  return `${String(hh).padStart(2, '0')}:${String(mm).padStart(2, '0')}:${String(ss).padStart(2, '0')}`
}

const countdownText = computed(() => formatHMS(nextPrayerInfo.value.remainingSec))
const ramadanCountdownText = computed(() => formatHMS(ramadanCountdown.value.sec))

const activeZikr = computed(
  () => ZIKR_PRESETS.find((z) => z.key === tasbeeh.value.presetKey) || ZIKR_PRESETS[0]
)

const isFatimahMode = computed(() => !!activeZikr.value.autoFlow)

const fatimahStage = computed(() => {
  const c = tasbeeh.value.count
  if (c < 33) return { idx: 0, ...FATIMAH_STAGES[0], localCount: c }
  if (c < 66) return { idx: 1, ...FATIMAH_STAGES[1], localCount: c - 33 }
  return { idx: 2, ...FATIMAH_STAGES[2], localCount: c - 66 }
})

const displayZikrArabic = computed(() =>
  isFatimahMode.value ? fatimahStage.value.arabic : activeZikr.value.arabic
)
const displayZikrUrdu = computed(() =>
  isFatimahMode.value ? fatimahStage.value.urdu : activeZikr.value.urdu
)
const displayTapCount = computed(() =>
  isFatimahMode.value ? fatimahStage.value.localCount : tasbeeh.value.count
)
const displayTapTarget = computed(() =>
  isFatimahMode.value ? fatimahStage.value.limit : activeZikr.value.target
)

const tasbeehPct = computed(() =>
  Math.min(100, Math.round((displayTapCount.value / displayTapTarget.value) * 100))
)

const tasbeehDashOffset = computed(() => {
  const circ = 2 * Math.PI * 96
  return circ - (circ * tasbeehPct.value) / 100
})

function playClickTone(completed = false) {
  if (!tasbeeh.value.soundEnabled) return
  try {
    const AudioCtx = window.AudioContext || window.webkitAudioContext
    if (!AudioCtx) return
    const ctx = new AudioCtx()
    const osc = ctx.createOscillator()
    const gain = ctx.createGain()
    osc.type = 'sine'
    osc.frequency.value = completed ? 880 : 540
    gain.gain.setValueAtTime(0.08, ctx.currentTime)
    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + (completed ? 0.25 : 0.06))
    osc.connect(gain)
    gain.connect(ctx.destination)
    osc.start()
    osc.stop(ctx.currentTime + (completed ? 0.26 : 0.07))
  } catch {
    // ignore
  }
}

function tapTasbeeh() {
  tasbeeh.value.count += 1
  tasbeeh.value.totalAllTime += 1
  if (tasbeeh.value.count >= activeZikr.value.target) {
    tasbeeh.value.rounds += 1
    tasbeeh.value.count = 0
    navigator.vibrate?.([40, 60, 80])
    playClickTone(true)
    emit('notify', {
      severity: 'success',
      summary: isFatimahMode.value
        ? 'ماشاءاللہ! مکمل تسبیحِ فاطمہ ؓ (100) ادا ہو گئی ✨'
        : 'ماشاءاللہ! ایک تسبیح مکمل ہو گئی',
      detail: `${activeZikr.value.arabic} (${activeZikr.value.target})`
    })
  } else if (isFatimahMode.value && (tasbeeh.value.count === 33 || tasbeeh.value.count === 66)) {
    navigator.vibrate?.([28, 45, 28])
    playClickTone(true)
    emit('notify', {
      severity: 'info',
      summary: tasbeeh.value.count === 33 ? 'اب الْحَمْدُ لِلَّهِ (33 بار) شروع کریں' : 'اب اللَّهُ أَكْبَرُ (34 بار) شروع کریں',
      detail: 'تسبیحِ فاطمہ ؓ خودکار اگلے مرحلے پر منتقل ہو گئی'
    })
  } else {
    navigator.vibrate?.(12)
    playClickTone(false)
  }
  saveTasbeeh()
}

function selectZikrPreset(key) {
  tasbeeh.value.presetKey = key
  tasbeeh.value.count = 0
  saveTasbeeh()
}

function resetTasbeeh() {
  tasbeeh.value.count = 0
  saveTasbeeh()
}

function saveTasbeeh() {
  try {
    localStorage.setItem(TASBEEH_KEY, JSON.stringify(tasbeeh.value))
  } catch {
    // ignore
  }
}

const cityOptions = computed(() =>
  CITIES.map((c) => ({ label: `${c.label_ur} (${c.name})`, value: c.name }))
)

const leadOptions = [
  { label: 'عین وقت پر (اذان)', value: 0 },
  { label: '5 منٹ پہلے', value: 5 },
  { label: '10 منٹ پہلے', value: 10 },
  { label: '15 منٹ پہلے', value: 15 }
]

function refreshPermissionState() {
  if (typeof window.AabEHayatNative?.hasNotificationPermission === 'function') {
    permGranted.value = !!window.AabEHayatNative.hasNotificationPermission()
  }
}

function stopAzanPreview() {
  playingPreview.value = false
  try {
    window.AabEHayatNative?.stopAzanPreview?.()
  } catch {
    // ignore
  }
  if (webAudioPlayer) {
    webAudioPlayer.pause()
    webAudioPlayer.currentTime = 0
    webAudioPlayer = null
  }
}

function togglePreviewAzan() {
  if (playingPreview.value) {
    stopAzanPreview()
    return
  }
  const key = settings.value.azanSound || 'makkah'
  if (typeof window.AabEHayatNative?.previewAzan === 'function') {
    playingPreview.value = true
    window.AabEHayatNative.previewAzan(key)
    setTimeout(() => {
      playingPreview.value = false
    }, 28000)
    return
  }
  const opt = AZAN_OPTIONS.find((o) => o.key === key)
  if (opt?.file) {
    webAudioPlayer = new Audio(opt.file)
    playingPreview.value = true
    webAudioPlayer.onended = () => {
      playingPreview.value = false
    }
    webAudioPlayer.play().catch(() => {
      playingPreview.value = false
    })
  }
}

function persistSettings() {
  try {
    localStorage.setItem(SETTINGS_KEY, JSON.stringify(settings.value))
  } catch {
    // ignore
  }
  if (typeof window.AabEHayatNative?.setAzanSound === 'function') {
    window.AabEHayatNative.setAzanSound(settings.value.azanSound || 'makkah')
  }
  syncNativeAlarms()
}

function syncNativeAlarms() {
  const alertable = prayers.value.filter((p) => p.alertable)
  const payload = alertable.map((p) => {
    let totalMins = p.h24 * 60 + p.minute - (settings.value.leadMinutes || 0)
    if (totalMins < 0) totalMins += 24 * 60
    return {
      key: p.key,
      name_ur: p.name_ur,
      name_en: p.name_en,
      hour: Math.floor(totalMins / 60),
      minute: totalMins % 60,
      enabled: !!settings.value.alarms[p.key],
      time_label: p.formatted
    }
  })

  // Optional gentle 10-minute Pre-Namaz reminder alarms
  for (const p of alertable) {
    let preMins = p.h24 * 60 + p.minute - 10
    if (preMins < 0) preMins += 24 * 60
    payload.push({
      key: `pre_${p.key}`,
      name_ur: p.name_ur,
      name_en: p.name_en,
      hour: Math.floor(preMins / 60),
      minute: preMins % 60,
      enabled: !!settings.value.preAlert10Min && !!settings.value.alarms[p.key],
      time_label: p.formatted
    })
  }

  emit(
    'next-prayer-updated',
    `${nextPrayerInfo.value.prayer.name_ur} • ${nextPrayerInfo.value.prayer.formatted}`
  )

  if (typeof window !== 'undefined' && typeof window.AabEHayatNative?.schedulePrayerAlarms === 'function') {
    try {
      window.AabEHayatNative.setAzanSound?.(settings.value.azanSound || 'makkah')
      window.AabEHayatNative.schedulePrayerAlarms(JSON.stringify(payload), props.location.label_ur)
    } catch {
      // ignore
    }
  }
}

async function requestAlertPermission() {
  if (typeof window.AabEHayatNative?.requestNotificationPermission === 'function') {
    window.AabEHayatNative.requestNotificationPermission()
    setTimeout(refreshPermissionState, 1200)
  }
  if (typeof Notification !== 'undefined' && Notification.permission === 'default') {
    try {
      await Notification.requestPermission()
    } catch {
      // ignore
    }
  }
}

async function trigger5SecAlarmTest() {
  await requestAlertPermission()
  if (typeof window.AabEHayatNative?.scheduleTestAlarmIn5Seconds === 'function') {
    window.AabEHayatNative.setAzanSound?.(settings.value.azanSound || 'makkah')
    window.AabEHayatNative.scheduleTestAlarmIn5Seconds(props.location.label_ur)
    emit('notify', {
      severity: 'success',
      summary: '5 سیکنڈ ٹیسٹ اذان الارم سیٹ ہو گیا',
      detail: '5 سیکنڈ میں آپ کی منتخب کردہ اذان کے ساتھ الارم بجے گا۔'
    })
  } else {
    emit('notify', {
      severity: 'info',
      summary: '5 سیکنڈ میں ٹیسٹ اذان...',
      detail: 'ویب ٹیسٹ الرٹ 5 سیکنڈ میں چلے گا۔'
    })
    setTimeout(() => {
      togglePreviewAzan()
      emit('notify', {
        severity: 'success',
        summary: 'آبِ حیات — ٹیسٹ اذان الارم ✓',
        detail: `${nextPrayerInfo.value.prayer.name_ur} • ${nextPrayerInfo.value.prayer.formatted}`
      })
    }, 5000)
  }
}

function onSelectCity(cityName) {
  const found = CITIES.find((c) => c.name === cityName)
  if (found) {
    emit('update-location', {
      mode: 'city',
      name: found.name,
      label_ur: found.label_ur,
      lat: found.lat,
      lng: found.lng,
      tz: found.tz
    })
  }
}

function applyManualCoords() {
  emit('update-location', {
    mode: 'custom',
    name: 'Custom',
    label_ur: `دستی مقام (${customLat.value.toFixed(2)}, ${customLng.value.toFixed(2)})`,
    lat: Number(customLat.value),
    lng: Number(customLng.value),
    tz: Number(customTz.value)
  })
  showManualCoords.value = false
}

watch(
  () => [settings.value, props.location],
  () => persistSettings(),
  { deep: true }
)

onMounted(() => {
  refreshPermissionState()
  requestAlertPermission()
  syncNativeAlarms()
  tickTimer = setInterval(() => {
    now.value = new Date()
  }, 1000)
})

onUnmounted(() => {
  stopAzanPreview()
  if (tickTimer) clearInterval(tickTimer)
})
</script>

<template>
  <section class="dashboard-grid" aria-label="نماز، اذکار، اسماء الحسنیٰ، رمضان اور تسبیح">
    <!-- Live Hijri Date Strip & Jummah Quick Toggle -->
    <div class="sanctuary-panel hijri-strip">
      <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap">
        <i class="pi pi-calendar" style="color: var(--gold-soft)"></i>
        <strong style="color: var(--gold-soft); font-size: 0.9rem">{{ hijriToday.formattedUr }}</strong>
        <Tag v-if="hijriToday.isFriday" value="جمعہ مبارک ✨" severity="success" rounded />
        <Tag v-else-if="hijriToday.sunnahFastHint" value="مسنون روزہ" severity="warn" rounded />
      </div>
      <Button
        :label="showJummahPanel ? 'جمعہ موڈ بند' : 'جمعہ موڈ'"
        icon="pi pi-star"
        size="small"
        severity="warn"
        :outlined="!showJummahPanel"
        @click="showJummahPanel = !showJummahPanel"
      />
    </div>

    <!-- Jummah Mubarak Mode Panel (Auto-open on Fridays, toggleable any day) -->
    <div v-if="showJummahPanel" class="sanctuary-panel panel-section jummah-banner">
      <div class="section-heading">
        <h3 class="section-title">
          <i class="pi pi-star-fill" style="color: var(--gold-soft)"></i>
          جمعہ مبارک — مسنون اعمال اور درودِ پاک ﷺ
        </h3>
        <Button label="درودِ پاک تسبیح" icon="pi pi-circle" size="small" severity="warn" @click="openDuroodTasbeeh" />
      </div>
      <div class="amal-grid">
        <button
          v-for="s in JUMMAH_SUNNAHS"
          :key="s.key"
          type="button"
          class="amal-pill"
          :class="{ done: !!jummahChecks[s.key] }"
          @click="toggleJummahSunnah(s.key)"
        >
          <i :class="jummahChecks[s.key] ? 'pi pi-check-circle' : 'pi pi-circle'"></i>
          <span>{{ s.label_ur }}</span>
        </button>
      </div>
    </div>

    <!-- Clean 6-Way Worship Sub-Navigation -->
    <div class="worship-subnav" role="tablist">
      <button type="button" class="dash-subnav-btn" :class="{ active: subTab === 'namaz' }" @click="subTab = 'namaz'">
        <i class="pi pi-clock"></i>
        <span>اوقات و اذان</span>
      </button>
      <button type="button" class="dash-subnav-btn" :class="{ active: subTab === 'azkar' }" @click="subTab = 'azkar'">
        <i class="pi pi-sun"></i>
        <span>اذکار و دعائیں</span>
      </button>
      <button type="button" class="dash-subnav-btn" :class="{ active: subTab === 'asma' }" @click="subTab = 'asma'">
        <i class="pi pi-sparkles"></i>
        <span>اسماء الحسنیٰ</span>
      </button>
      <button type="button" class="dash-subnav-btn" :class="{ active: subTab === 'tracker' }" @click="subTab = 'tracker'">
        <i class="pi pi-check-square"></i>
        <span>عمل و کیلنڈر</span>
      </button>
      <button type="button" class="dash-subnav-btn" :class="{ active: subTab === 'tasbeeh' }" @click="subTab = 'tasbeeh'">
        <i class="pi pi-circle"></i>
        <span>تسبیح و رمضان</span>
      </button>
      <button type="button" class="dash-subnav-btn" :class="{ active: subTab === 'tools' }" @click="subTab = 'tools'">
        <i class="pi pi-calculator"></i>
        <span>دعا و زکوٰۃ</span>
      </button>
    </div>

    <!-- ==================== NEW DAILY WORSHIP TABS ==================== -->
    <DailyWorshipHub
      v-if="subTab === 'azkar' || subTab === 'asma' || subTab === 'tracker'"
      :mode="subTab"
      @notify="(m) => emit('notify', m)"
      @hijri-changed="(off) => (hijriOffset = off)"
    />

    <PersonalToolsPanel
      v-else-if="subTab === 'tools'"
      @notify="(m) => emit('notify', m)"
    />

    <!-- ==================== TAB 1: NAMAZ & CUSTOM AZAN ALARMS ==================== -->
    <template v-else-if="subTab === 'namaz'">
      <div class="sanctuary-panel hero-resume-banner">
        <div class="hero-resume-copy">
          <div class="hero-eyebrow">
            <i class="pi pi-clock"></i>
            <span>اگلی نماز • {{ location.label_ur }}</span>
          </div>
          <div style="display: flex; align-items: baseline; gap: 12px; flex-wrap: wrap">
            <h2 class="hero-quote" style="font-size: 1.48rem; margin: 0">
              {{ nextPrayerInfo.prayer.name_ur }} — {{ nextPrayerInfo.prayer.formatted }}
            </h2>
            <Tag :value="`${countdownText} باقی`" severity="warn" rounded style="font-size: 0.9rem; padding: 5px 12px" />
          </div>
        </div>

        <div class="hero-actions">
          <Button label="آٹو GPS" icon="pi pi-map-marker" size="small" @click="emit('detect-gps')" />
          <Button label="5 سیکنڈ ٹیسٹ اذان" icon="pi pi-bell" size="small" severity="warn" outlined @click="trigger5SecAlarmTest" />
          <Button
            v-if="!permGranted"
            label="اجازت دیں"
            icon="pi pi-shield"
            size="small"
            severity="danger"
            @click="requestAlertPermission"
          />
        </div>
      </div>

      <!-- Custom Real Azan Audio Selector -->
      <div class="sanctuary-panel panel-section">
        <div class="section-heading">
          <h3 class="section-title">
            <i class="pi pi-volume-up"></i>
            اذان کی آواز منتخب کریں (آف لائن)
          </h3>
          <Button
            :label="playingPreview ? 'اذان روکیں' : 'اذان سنیں'"
            :icon="playingPreview ? 'pi pi-stop-circle' : 'pi pi-play'"
            size="small"
            :severity="playingPreview ? 'danger' : 'warn'"
            outlined
            @click="togglePreviewAzan"
          />
        </div>

        <div class="azan-picker-grid">
          <button
            v-for="az in AZAN_OPTIONS"
            :key="az.key"
            type="button"
            class="azan-choice-pill"
            :class="{ active: settings.azanSound === az.key }"
            @click="settings.azanSound = az.key"
          >
            <i :class="settings.azanSound === az.key ? 'pi pi-check-circle' : 'pi pi-volume-up'"></i>
            <span>{{ az.label_ur }}</span>
          </button>
        </div>
      </div>

      <!-- Prayer Schedule -->
      <div class="sanctuary-panel panel-section">
        <div class="section-heading">
          <h3 class="section-title">
            <i class="pi pi-bell"></i>
            آج کے اوقاتِ نماز اور الارم
          </h3>
          <Tag value="عین وقت پر الارم فعال" severity="success" rounded />
        </div>

        <div class="prayer-time-card" style="margin-bottom: 12px; border-color: rgba(243, 215, 125, 0.35)">
          <div>
            <div style="font-weight: 700; font-size: 0.94rem; color: var(--gold-soft)">نماز سے 10 منٹ پہلے یاددہانی</div>
            <div style="font-size: 0.76rem; color: var(--text-muted)">
              وضو اور تیاری کے لیے ہر فعال نماز سے 10 منٹ قبل ہلکا نوٹیفکیشن
            </div>
          </div>
          <ToggleSwitch v-model="settings.preAlert10Min" @change="requestAlertPermission" aria-label="10 منٹ قبل یاددہانی" />
        </div>

        <div class="prayer-cards-grid">
          <div
            v-for="p in prayers"
            :key="p.key"
            class="prayer-time-card"
            :class="{ 'is-next': nextPrayerInfo.prayer.key === p.key }"
          >
            <div style="display: flex; align-items: center; gap: 10px">
              <div class="kpi-icon-box" style="width: 38px; height: 38px; font-size: 1rem">
                <i :class="p.icon"></i>
              </div>
              <div>
                <div style="font-size: 1.02rem; font-weight: 700; color: var(--text-primary)">
                  {{ p.name_ur }}
                  <Tag v-if="nextPrayerInfo.prayer.key === p.key" value="اگلی" severity="warn" rounded style="margin-right: 5px; font-size: 0.68rem" />
                </div>
                <div style="font-size: 0.74rem; color: var(--text-muted)">{{ p.name_en }}</div>
              </div>
            </div>

            <div style="display: flex; align-items: center; gap: 12px">
              <div style="font-size: 1.08rem; font-weight: 700; color: var(--gold-soft); direction: ltr">
                {{ p.formatted }}
              </div>
              <ToggleSwitch
                v-if="p.alertable"
                v-model="settings.alarms[p.key]"
                @change="requestAlertPermission"
                :aria-label="`الارم برائے ${p.name_ur}`"
              />
              <Tag v-else value="طلوع" severity="secondary" rounded />
            </div>
          </div>
        </div>

        <!-- Auto-Tahajjud (Last Third of the Night) Offline Calculation -->
        <div v-if="tahajjudWindow" class="tahajjud-card">
          <div style="display: flex; align-items: center; gap: 10px">
            <div class="kpi-icon-box" style="width: 38px; height: 38px; font-size: 1rem">
              <i class="pi pi-moon"></i>
            </div>
            <div>
              <div style="font-size: 0.96rem; font-weight: 700; color: var(--gold-soft)">
                تہجد کا بہترین وقت (رات کا آخری تہائی حصہ)
              </div>
              <div style="font-size: 0.74rem; color: var(--text-muted)">
                Last Third of Night • مغرب سے فجر تک خودکار حساب
              </div>
            </div>
          </div>
          <div style="direction: ltr; font-weight: 700; font-size: 0.96rem; color: var(--gold-soft)">
            {{ tahajjudWindow.startFormatted }} — {{ tahajjudWindow.endFormatted }}
          </div>
        </div>
      </div>

      <!-- Location & Fiqh Settings -->
      <div class="sanctuary-panel panel-section">
        <div class="section-heading">
          <h3 class="section-title">
            <i class="pi pi-sliders-h"></i>
            شہر اور فقہی ترتیب
          </h3>
          <Button
            :label="showManualCoords ? 'بند کریں' : 'دستی Lat/Lng'"
            icon="pi pi-globe"
            size="small"
            severity="secondary"
            text
            @click="showManualCoords = !showManualCoords"
          />
        </div>

        <div class="namaz-settings-grid">
          <div class="setting-field">
            <label>شہر منتخب کریں</label>
            <Select
              :modelValue="location.mode === 'city' ? location.name : null"
              :options="cityOptions"
              optionLabel="label"
              optionValue="value"
              filter
              placeholder="شہر تلاش کریں..."
              style="width: 100%"
              @update:modelValue="onSelectCity"
            />
          </div>
          <div class="setting-field">
            <label>حساب کا طریقہ</label>
            <Select v-model="settings.method" :options="CALC_METHODS" optionLabel="label_ur" optionValue="key" style="width: 100%" />
          </div>
          <div class="setting-field">
            <label>عصر کا مسلک</label>
            <Select v-model="settings.asr" :options="ASR_JURISTICS" optionLabel="label_ur" optionValue="key" style="width: 100%" />
          </div>
          <div class="setting-field">
            <label>الارم یاد دہانی</label>
            <Select v-model="settings.leadMinutes" :options="leadOptions" optionLabel="label" optionValue="value" style="width: 100%" />
          </div>
        </div>

        <div v-if="showManualCoords" class="manual-coords-bar">
          <div class="setting-field"><label>Latitude</label><InputNumber v-model="customLat" :min="-90" :max="90" :maxFractionDigits="4" fluid /></div>
          <div class="setting-field"><label>Longitude</label><InputNumber v-model="customLng" :min="-180" :max="180" :maxFractionDigits="4" fluid /></div>
          <div class="setting-field"><label>UTC Offset</label><InputNumber v-model="customTz" :min="-12" :max="14" :maxFractionDigits="2" fluid /></div>
          <Button label="محفوظ کریں" icon="pi pi-check" @click="applyManualCoords" />
        </div>
      </div>
    </template>

    <!-- ==================== TAB 2: TASBEEH & RAMADAN COMPANION ==================== -->
    <template v-else>
      <div class="sanctuary-panel tasbeeh-stage">
        <div class="tasbeeh-preset-grid">
          <button
            v-for="z in ZIKR_PRESETS"
            :key="z.key"
            type="button"
            class="tasbeeh-preset-btn"
            :class="{ active: tasbeeh.presetKey === z.key }"
            @click="selectZikrPreset(z.key)"
          >
            <span class="tasbeeh-preset-ar">{{ z.arabic }}</span>
            <span style="font-size: 0.72rem; color: var(--gold-soft)">{{ z.target }}</span>
          </button>
        </div>

        <div style="text-align: center">
          <div class="tasbeeh-active-arabic">{{ displayZikrArabic }}</div>
          <div style="color: var(--text-secondary); font-size: 0.9rem; margin-top: 4px">{{ displayZikrUrdu }}</div>
          <div v-if="isFatimahMode" class="fatimah-stage-pills">
            <span class="fatimah-stage-pill" :class="{ active: fatimahStage.idx === 0, done: fatimahStage.idx > 0 }">
              سبحان اللہ (33)
            </span>
            <span class="fatimah-stage-pill" :class="{ active: fatimahStage.idx === 1, done: fatimahStage.idx > 1 }">
              الحمدللہ (33)
            </span>
            <span class="fatimah-stage-pill" :class="{ active: fatimahStage.idx === 2 }">
              اللہ اکبر (34)
            </span>
          </div>
        </div>

        <!-- Illuminated Haptic Tap Circle -->
        <button type="button" class="tasbeeh-tap-ring" @click="tapTasbeeh" aria-label="تسبیح گنیں">
          <svg class="tasbeeh-svg" viewBox="0 0 220 220" aria-hidden="true">
            <circle cx="110" cy="110" r="96" fill="none" class="tasbeeh-ring-track" stroke-width="10" />
            <circle
              cx="110"
              cy="110"
              r="96"
              fill="none"
              class="tasbeeh-ring-progress"
              stroke-width="10"
              stroke-linecap="round"
              :stroke-dasharray="2 * Math.PI * 96"
              :stroke-dashoffset="tasbeehDashOffset"
              transform="rotate(-90 110 110)"
            />
          </svg>
          <div class="tasbeeh-ring-inner">
            <span class="tasbeeh-big-count">{{ displayTapCount }}</span>
            <span class="tasbeeh-target-sub">
              از {{ displayTapTarget }}<template v-if="isFatimahMode"> ({{ tasbeeh.count }}/100)</template>
            </span>
            <span style="font-size: 0.76rem; color: var(--accent-emerald); margin-top: 4px">ٹیپ کریں</span>
          </div>
        </button>

        <div class="tasbeeh-footer-row">
          <Tag :value="`مکمل چکر: ${tasbeeh.rounds}`" severity="warn" rounded />
          <Tag :value="`کل ذکر: ${tasbeeh.totalAllTime}`" severity="success" rounded />
          <Button
            :icon="tasbeeh.soundEnabled ? 'pi pi-volume-up' : 'pi pi-volume-off'"
            size="small"
            severity="secondary"
            outlined
            rounded
            @click="tasbeeh.soundEnabled = !tasbeeh.soundEnabled; saveTasbeeh()"
            aria-label="کلک آواز"
          />
          <Button label="ری سیٹ" icon="pi pi-refresh" size="small" severity="danger" text @click="resetTasbeeh" />
        </div>
      </div>

      <!-- Ramadan Sehri & Iftar Section -->
      <div class="sanctuary-panel hero-resume-banner">
        <div class="hero-resume-copy">
          <div class="hero-eyebrow">
            <i class="pi pi-moon"></i>
            <span>رمضان المبارک سحر و افطار • {{ location.label_ur }}</span>
          </div>
          <div style="display: flex; align-items: baseline; gap: 12px; flex-wrap: wrap">
            <h2 class="hero-quote" style="font-size: 1.4rem; margin: 0">
              {{ ramadanCountdown.label }}
            </h2>
            <Tag :value="ramadanCountdownText" severity="warn" rounded style="font-size: 1rem; padding: 6px 14px" />
          </div>
        </div>
      </div>

      <div class="ramadan-twin-grid">
        <div class="sanctuary-panel panel-section ramadan-time-card">
          <div class="hero-eyebrow"><i class="pi pi-moon"></i> سحری کا اختتام</div>
          <div class="ramadan-big-time">{{ fajrPrayer.formatted }}</div>
          <p class="dua-arabic">وَبِصَوْمِ غَدٍ نَّوَيْتُ مِنْ شَهْرِ رَمَضَانَ</p>
          <p class="dua-urdu">اور میں نے ماہِ رمضان کے کل کے روزے کی نیت کی۔</p>
        </div>

        <div class="sanctuary-panel panel-section ramadan-time-card iftar">
          <div class="hero-eyebrow"><i class="pi pi-sun"></i> افطار کا وقت</div>
          <div class="ramadan-big-time">{{ maghribPrayer.formatted }}</div>
          <p class="dua-arabic">اللَّهُمَّ إِنِّي لَكَ صُمْتُ وَبِكَ آمَنْتُ وَعَلَيْكَ تَوَكَّلْتُ وَعَلَى رِزْقِكَ أَفْطَرْتُ</p>
          <p class="dua-urdu">اے اللہ! میں نے تیرے ہی لیے روزہ رکھا، تجھ پر ایمان لایا، تجھ پر بھروسہ کیا اور تیرے رزق سے افطار کیا۔</p>
        </div>
      </div>
    </template>
  </section>
</template>
