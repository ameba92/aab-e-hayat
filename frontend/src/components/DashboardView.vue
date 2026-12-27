<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import Button from 'primevue/button'
import Knob from 'primevue/knob'
import MeterGroup from 'primevue/metergroup'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import InputText from 'primevue/inputtext'
import Select from 'primevue/select'
import ToggleSwitch from 'primevue/toggleswitch'
import Tag from 'primevue/tag'
import { APP_BUILD_CODE, APP_VERSION, APP_VERSION_LABEL } from '../utils/telemetry'
import { getHijriDate, loadHijriOffset } from '../utils/hijriCalendar'
import QuranChallengeCard from './QuranChallengeCard.vue'

const props = defineProps({
  commandments: { type: Array, required: true },
  stats: { type: Object, required: true },
  backgrounds: { type: Array, required: true },
  activeBackground: { type: String, required: true },
  bgMode: { type: String, default: 'per_commandment' },
  moods: { type: Array, required: true },
  announcements: { type: Array, default: () => [] },
  otaMeta: { type: Object, default: null },
  otaSyncing: { type: Boolean, default: false },
  fontScale: { type: Number, default: 1.0 },
  uiTheme: { type: String, default: 'primevue' }
})

const emit = defineEmits([
  'open-in-swipe',
  'start-category-swipe',
  'start-mood-swipe',
  'start-favorites-swipe',
  'go-favorites',
  'toggle-favorite',
  'toggle-practiced',
  'open-share',
  'select-background',
  'set-bg-mode',
  'sync-ota',
  'update-font-scale',
  'update-ui-theme',
  'open-worship',
  'notify'
])

const hijriToday = computed(() => getHijriDate(new Date(), loadHijriOffset()))
const fontScaleOptions = [
  { label: 'چھوٹا', value: 0.88 },
  { label: 'درمیانہ', value: 1.0 },
  { label: 'بڑا', value: 1.16 },
  { label: 'بہت بڑا', value: 1.32 }
]

// Internal Dashboard sub-tabs: overview | topics | list | alerts
const dashSection = ref('overview')
const PUSH_PREFS_KEY = 'aab_e_hayat_push_ui_v1'
function loadPushPrefs() {
  try {
    const raw = localStorage.getItem(PUSH_PREFS_KEY)
    if (raw) return JSON.parse(raw)
  } catch {
    // ignore
  }
  return { remoteEnabled: true, dailyEnabled: true, dailyHour: 8, dailyMinute: 0 }
}
const pushPrefs = ref(loadPushPrefs())
const fcmStatus = ref({ fcm_configured: false, has_token: false, token_preview: '' })
const fcmInbox = ref([])

const dailyTimeOptions = [
  { label: 'صبح 06:00 بجے', value: 6 },
  { label: 'صبح 07:00 بجے', value: 7 },
  { label: 'صبح 08:00 بجے', value: 8 },
  { label: 'صبح 09:00 بجے', value: 9 },
  { label: 'صبح 10:00 بجے', value: 10 },
  { label: 'رات 08:00 بجے', value: 20 },
  { label: 'رات 09:00 بجے', value: 21 }
]

const combinedInbox = computed(() => {
  const map = new Map()
  for (const item of [...fcmInbox.value, ...(props.announcements || [])]) {
    if (item?.id && !map.has(item.id)) map.set(item.id, item)
  }
  return Array.from(map.values())
})

function syncPushToAndroid() {
  try {
    localStorage.setItem(PUSH_PREFS_KEY, JSON.stringify(pushPrefs.value))
  } catch {
    // ignore
  }
  if (typeof window.AabEHayatNative?.configurePushNotifications === 'function') {
    window.AabEHayatNative.configurePushNotifications(
      !!pushPrefs.value.remoteEnabled,
      !!pushPrefs.value.dailyEnabled,
      Number(pushPrefs.value.dailyHour),
      Number(pushPrefs.value.dailyMinute || 0)
    )
  }
}

function sendTestPush() {
  if (typeof window.AabEHayatNative?.sendTestPushNotification === 'function') {
    window.AabEHayatNative.sendTestPushNotification()
    emit('notify', { severity: 'success', summary: 'ٹیسٹ پش نوٹیفکیشن بھیج دیا گیا', detail: 'اپنے موبائل کے نوٹیفکیشن بار میں چیک کریں۔' })
  } else {
    emit('notify', { severity: 'info', summary: 'آبِ حیات — پش نوٹیفکیشن ٹیسٹ ✓', detail: 'اینڈرائیڈ ایپ میں حقیقی FCM اور روزانہ نوٹیفکیشن فعال ہیں۔' })
  }
}

function openFeedback(channel) {
  const subject = `Aab-e-Hayat Beta v${APP_VERSION} Feedback`
  const body = `Assalam-o-Alaikum,\n\nApp Version: v${APP_VERSION}-beta\nMy feedback / bug report:\n`
  if (channel === 'github') {
    window.open(
      `https://github.com/ameba92/aab-e-hayat/issues/new?title=${encodeURIComponent(subject)}&body=${encodeURIComponent(body)}`,
      '_blank',
      'noopener'
    )
  } else if (channel === 'email') {
    window.open(
      `mailto:me@abdulqadoos.com?subject=${encodeURIComponent(subject)}&body=${encodeURIComponent(body)}`,
      '_blank'
    )
  } else if (channel === 'whatsapp') {
    window.open(`https://wa.me/?text=${encodeURIComponent(body)}`, '_blank', 'noopener')
  }
}

watch(pushPrefs, () => syncPushToAndroid(), { deep: true })

onMounted(() => {
  if (typeof window.AabEHayatNative?.getFcmStatus === 'function') {
    try {
      fcmStatus.value = JSON.parse(window.AabEHayatNative.getFcmStatus())
    } catch {
      // ignore
    }
  }
  if (typeof window.AabEHayatNative?.getFcmInbox === 'function') {
    try {
      fcmInbox.value = JSON.parse(window.AabEHayatNative.getFcmInbox())
    } catch {
      // ignore
    }
  }
  syncPushToAndroid()
})
const searchQuery = ref('')
const selectedCategory = ref('all')
const selectedSurah = ref('')
const filterQuick = ref('all') // 'all' | 'favorites' | 'practiced' | 'notes'
const mobileVisibleCount = ref(20)

const categoryColors = [
  '#e5c158',
  '#10b981',
  '#38bdf8',
  '#f59e0b',
  '#a78bfa',
  '#fb7185',
  '#2dd4bf'
]

const dailyItem = computed(() => {
  return (
    props.commandments.find((c) => c.id === props.stats.daily_id) ||
    props.commandments[0] ||
    null
  )
})

const meterValues = computed(() => {
  const total = props.stats.total || 100
  return (props.stats.categories || []).map((cat, idx) => ({
    label: cat.label_ur,
    value: Math.round((cat.count / total) * 100),
    color: categoryColors[idx % categoryColors.length]
  }))
})

const maxSurahCount = computed(() => {
  const list = props.stats.top_surahs || []
  return list.length ? list[0].count : 1
})

const categoryDropdownOptions = computed(() => [
  { label: 'تمام موضوعات (100)', value: 'all' },
  ...(props.stats.categories || []).map((c) => ({
    label: `${c.label_ur} (${c.count})`,
    value: c.key
  }))
])

const filteredCommandments = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  return props.commandments.filter((c) => {
    if (filterQuick.value === 'favorites' && !c.is_favorite) return false
    if (filterQuick.value === 'practiced' && !c.is_practiced) return false
    if (filterQuick.value === 'notes' && !c.note) return false
    if (selectedCategory.value !== 'all' && c.category !== selectedCategory.value) return false
    if (selectedSurah.value && c.surah_ur !== selectedSurah.value) return false
    if (!q) return true
    return (
      c.text_ur.toLowerCase().includes(q) ||
      (c.text_en || '').toLowerCase().includes(q) ||
      (c.arabic_ayah || '').toLowerCase().includes(q) ||
      c.surah_ur.toLowerCase().includes(q) ||
      (c.surah_en || '').toLowerCase().includes(q) ||
      c.reference_ur.toLowerCase().includes(q) ||
      (c.reference_en || '').toLowerCase().includes(q) ||
      (c.note || '').toLowerCase().includes(q) ||
      String(c.id) === q
    )
  })
})

function openFilteredList(quickFilter) {
  filterQuick.value = quickFilter
  dashSection.value = 'list'
}

function filterBySurah(surah) {
  selectedSurah.value = selectedSurah.value === surah ? '' : surah
  dashSection.value = 'list'
}

function onRowClick(event) {
  emit('open-in-swipe', event.data.id)
}
</script>

<template>
  <section class="dashboard-grid" aria-label="آبِ حیات ڈیش بورڈ">
    <!-- 1. FOUR KPI CARDS RIGHT AT THE TOP (Clickable!) -->
    <div class="kpi-grid">
      <button type="button" class="kpi-card clickable" @click="emit('go-favorites')">
        <div style="text-align: right">
          <div class="kpi-label">پسندیدہ احکام</div>
          <div class="kpi-value" style="color: #fda4af">{{ stats.favorites_count }}</div>
          <div class="kpi-sub">دیکھنے کے لیے ٹیپ کریں</div>
        </div>
        <div class="kpi-icon-box" style="color: #fda4af; border-color: rgba(244, 63, 94, 0.35)">
          <i class="pi pi-heart-fill"></i>
        </div>
      </button>

      <button type="button" class="kpi-card clickable" @click="openFilteredList('practiced')">
        <div style="text-align: right">
          <div class="kpi-label">آج عمل کیا</div>
          <div class="kpi-value" style="color: #f3d77d">{{ stats.practiced_count || 0 }}</div>
          <div class="kpi-sub">عملی فہرست</div>
        </div>
        <div class="kpi-icon-box">
          <i class="pi pi-verified"></i>
        </div>
      </button>

      <button type="button" class="kpi-card clickable" @click="openFilteredList('notes')">
        <div style="text-align: right">
          <div class="kpi-label">مطالعہ و نوٹس</div>
          <div class="kpi-value" style="color: #6ee7b7">{{ stats.read_count }}</div>
          <div class="kpi-sub">نوٹس: {{ stats.notes_count || 0 }}</div>
        </div>
        <div class="kpi-icon-box" style="color: #6ee7b7; border-color: rgba(16, 185, 129, 0.35)">
          <i class="pi pi-book"></i>
        </div>
      </button>

      <button type="button" class="kpi-card clickable" @click="dashSection = 'list'">
        <div style="text-align: right">
          <div class="kpi-label">مجموعی تکمیل</div>
          <div class="kpi-sub">مسلسل {{ stats.streak_days || 1 }} دن</div>
        </div>
        <Knob
          :modelValue="stats.completion_pct"
          readonly
          :size="64"
          valueTemplate="{value}%"
          valueColor="#e5c158"
          rangeColor="rgba(255,255,255,0.14)"
          textColor="#fcfaf2"
        />
      </button>
    </div>

    <!-- 2. Clean Internal Dashboard Section Navigation Pills -->
    <div class="dash-subnav four-tabs" role="tablist">
      <button type="button" class="dash-subnav-btn" :class="{ active: dashSection === 'overview' }" @click="dashSection = 'overview'">
        <i class="pi pi-sun"></i>
        <span>حکمِ روز</span>
      </button>
      <button type="button" class="dash-subnav-btn" :class="{ active: dashSection === 'topics' }" @click="dashSection = 'topics'">
        <i class="pi pi-th-large"></i>
        <span>موضوعات</span>
      </button>
      <button type="button" class="dash-subnav-btn" :class="{ active: dashSection === 'list' }" @click="dashSection = 'list'">
        <i class="pi pi-list"></i>
        <span>100 فہرست</span>
      </button>
      <button type="button" class="dash-subnav-btn" :class="{ active: dashSection === 'alerts' }" @click="dashSection = 'alerts'">
        <i class="pi pi-bell"></i>
        <span>نوٹیفکیشن</span>
      </button>
    </div>

    <!-- SECTION A: OVERVIEW (Daily Commandment + Mood Finder) -->
    <template v-if="dashSection === 'overview'">
      <div
        v-if="dailyItem"
        class="sanctuary-panel hero-resume-banner card-with-bg"
        :style="{ '--card-bg': `url(/backgrounds/cards/${dailyItem.bg_image})` }"
      >
        <div class="hero-resume-copy">
          <div class="hero-eyebrow">
            <i class="pi pi-sun"></i>
            <span>حکمِ روز • نمبر {{ dailyItem.id }} — {{ dailyItem.reference_ur }}</span>
          </div>
          <h2 class="hero-quote">{{ dailyItem.text_ur }}</h2>
        </div>

        <div class="hero-actions">
          <Button label="پڑھیں" icon="pi pi-play" size="small" @click="emit('open-in-swipe', dailyItem.id)" />
          <Button
            label="فیملی کو بھیجیں"
            icon="pi pi-whatsapp"
            size="small"
            severity="success"
            @click="emit('open-share', dailyItem)"
          />
        </div>
      </div>

      <!-- 100-Day Quranic Challenge & Shareable Milestone Poster -->
      <QuranChallengeCard :stats="stats" @notify="(m) => emit('notify', m)" />

      <div class="sanctuary-panel panel-section">
        <div class="section-heading">
          <h3 class="section-title">
            <i class="pi pi-compass"></i>
            آج کی کیفیت کے مطابق قرآنی رہنمائی
          </h3>
        </div>

        <div class="mood-chip-grid">
          <button
            v-for="m in moods"
            :key="m.key"
            type="button"
            class="mood-chip"
            @click="emit('start-mood-swipe', m.key)"
          >
            <i :class="m.icon" class="mood-icon"></i>
            <div style="text-align: right">
              <div style="font-weight: 700; font-size: 0.92rem">{{ m.label_ur }}</div>
              <div style="font-size: 0.72rem; color: var(--text-muted)">{{ m.subtitle_ur }}</div>
            </div>
          </button>
        </div>
      </div>
    </template>

    <!-- SECTION B: TOPICS, TOP SURAHS & BACKGROUND MODE -->
    <div v-else-if="dashSection === 'topics'" class="insights-row">
      <div class="sanctuary-panel panel-section">
        <div class="section-heading">
          <h3 class="section-title">
            <i class="pi pi-th-large"></i>
            موضوعات کے مطابق تقسیم
          </h3>
        </div>

        <MeterGroup :value="meterValues" />

        <div class="category-tiles">
          <button
            v-for="(cat, idx) in stats.categories"
            :key="cat.key"
            type="button"
            class="category-tile"
            @click="emit('start-category-swipe', cat.key)"
          >
            <div>
              <div style="font-weight: 700; font-size: 0.94rem">{{ cat.label_ur }}</div>
              <div style="font-size: 0.76rem; color: var(--text-muted); margin-top: 2px">
                مطالعہ: {{ cat.read_count }}/{{ cat.count }}
                <span v-if="cat.practiced_count"> • عمل: {{ cat.practiced_count }}</span>
              </div>
            </div>
            <Tag
              :value="`${cat.count}`"
              rounded
              :style="{
                background: 'rgba(217, 180, 74, 0.16)',
                color: categoryColors[idx % categoryColors.length],
                border: '1px solid rgba(255,255,255,0.12)'
              }"
            />
          </button>
        </div>
      </div>

      <div class="sanctuary-panel panel-section">
        <div class="section-heading">
          <h3 class="section-title">
            <i class="pi pi-chart-bar"></i>
            نمایاں قرآنی سورتیں
          </h3>
        </div>

        <div class="surah-list">
          <div
            v-for="s in stats.top_surahs"
            :key="s.surah_ur"
            class="surah-row"
            @click="filterBySurah(s.surah_ur)"
          >
            <div class="surah-row-top">
              <span style="font-weight: 600">{{ s.surah_ur }}</span>
              <span style="color: var(--gold-soft); font-weight: 700">{{ s.count }} احکام</span>
            </div>
            <div class="surah-bar-track">
              <div
                class="surah-bar-fill"
                :style="{ width: `${Math.round((s.count / maxSurahCount) * 100)}%` }"
              ></div>
            </div>
          </div>
        </div>

        <div style="margin-top: 18px; padding-top: 14px; border-top: 1px solid rgba(255, 255, 255, 0.08)">
          <div style="display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 10px; flex-wrap: wrap">
            <span style="font-size: 0.86rem; color: var(--gold-soft); font-weight: 600">
              <i class="pi pi-image" style="margin-left: 5px"></i>
              پسِ منظر (100 منفرد تصاویر)
            </span>
            <Button
              :label="bgMode === 'per_commandment' ? 'ہر حکم کا منفرد ✓' : 'منفرد آن کریں'"
              size="small"
              :severity="bgMode === 'per_commandment' ? 'success' : 'secondary'"
              :outlined="bgMode !== 'per_commandment'"
              @click="emit('set-bg-mode', bgMode === 'per_commandment' ? 'fixed' : 'per_commandment')"
            />
          </div>

          <div style="display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px">
            <button
              v-for="bg in backgrounds"
              :key="bg.file"
              type="button"
              @click="emit('select-background', bg.file)"
              :style="{
                cursor: 'pointer',
                padding: '6px',
                borderRadius: '12px',
                background: 'rgba(255,255,255,0.04)',
                border:
                  bgMode === 'fixed' && activeBackground === bg.file
                    ? '1.5px solid #f3d77d'
                    : '1px solid rgba(255,255,255,0.1)',
                color: '#f7f4eb',
                fontFamily: 'var(--font-ui)',
                textAlign: 'center'
              }"
            >
              <div
                :style="{
                  height: '38px',
                  borderRadius: '8px',
                  backgroundImage: `url(/backgrounds/${bg.file})`,
                  backgroundSize: 'cover',
                  backgroundPosition: 'center',
                  marginBottom: '5px'
                }"
              ></div>
              <div style="font-size: 0.72rem">{{ bg.label }}</div>
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- SECTION D: PUSH NOTIFICATIONS, INBOX & BETA FEEDBACK -->
    <div v-else-if="dashSection === 'alerts'" class="dashboard-grid">
      <div class="sanctuary-panel panel-section">
        <div class="section-heading">
          <h3 class="section-title">
            <i class="pi pi-bell"></i>
            اطلاعات اور روزانہ یاد دہانی
          </h3>
          <Tag value="اطلاعات فعال ✓" severity="success" rounded />
        </div>

        <div style="display: flex; flex-direction: column; gap: 12px">
          <div class="prayer-time-card">
            <div>
              <div style="font-weight: 700; font-size: 0.96rem">اہم اعلانات اور اسلامی پیغامات</div>
              <div style="font-size: 0.78rem; color: var(--text-muted)">
                اہم اسلامی مواقع، رمضان اعلانات اور نئی اپڈیٹس کی اطلاع
              </div>
            </div>
            <ToggleSwitch v-model="pushPrefs.remoteEnabled" aria-label="اہم اعلانات" />
          </div>

          <div class="prayer-time-card" style="flex-wrap: wrap">
            <div>
              <div style="font-weight: 700; font-size: 0.96rem">روزانہ حکمِ روز نوٹیفکیشن</div>
              <div style="font-size: 0.78rem; color: var(--text-muted)">
                روزانہ منتخب وقت پر ایک قرآنی حکم کا الرٹ
              </div>
            </div>
            <div style="display: flex; align-items: center; gap: 10px">
              <Select
                v-model="pushPrefs.dailyHour"
                :options="dailyTimeOptions"
                optionLabel="label"
                optionValue="value"
                size="small"
                :disabled="!pushPrefs.dailyEnabled"
              />
              <ToggleSwitch v-model="pushPrefs.dailyEnabled" aria-label="روزانہ حکمِ روز" />
            </div>
          </div>

          <div style="display: flex; gap: 8px; flex-wrap: wrap; align-items: center">
            <Button label="ٹیسٹ نوٹیفکیشن چیک کریں" icon="pi pi-send" size="small" severity="warn" outlined @click="sendTestPush" />
            <Button
              :label="otaSyncing ? 'مواد چیک ہو رہا ہے...' : 'تازہ مواد چیک کریں'"
              icon="pi pi-refresh"
              size="small"
              severity="success"
              outlined
              :loading="otaSyncing"
              @click="emit('sync-ota')"
            />
          </div>
          <div v-if="otaMeta?.syncedAt" style="font-size: 0.74rem; color: var(--text-muted)">
            آخری مواد اپڈیٹ: {{ new Date(otaMeta.syncedAt).toLocaleString() }}
          </div>
        </div>
      </div>

      <!-- Announcements Inbox -->
      <div class="sanctuary-panel panel-section">
        <div class="section-heading">
          <h3 class="section-title">
            <i class="pi pi-inbox"></i>
            اعلانات اور پیغامات ({{ combinedInbox.length }})
          </h3>
        </div>
        <div v-if="combinedInbox.length > 0" style="display: flex; flex-direction: column; gap: 10px">
          <div v-for="msg in combinedInbox" :key="msg.id" class="prayer-time-card" style="flex-direction: column; align-items: flex-start; gap: 6px">
            <div style="display: flex; justify-content: space-between; width: 100%; align-items: center; gap: 8px">
              <strong style="color: var(--gold-soft)">{{ msg.title_ur }}</strong>
              <span style="font-size: 0.72rem; color: var(--text-muted)">{{ msg.date || '' }}</span>
            </div>
            <p style="margin: 0; font-size: 0.88rem; color: var(--text-secondary); line-height: 1.7">{{ msg.body_ur }}</p>
            <a
              v-if="msg.url"
              :href="msg.url"
              target="_blank"
              rel="noopener"
              style="color: #6ee7b7; font-size: 0.8rem; font-weight: 600"
            >
              تفصیل دیکھیں ←
            </a>
          </div>
        </div>
        <p v-else style="margin: 0; color: var(--text-muted); font-size: 0.88rem">فی الحال کوئی نیا اعلان موجود نہیں ہے۔</p>
      </div>

      <!-- Daily Worship Quick Shortcuts + Hijri Date -->
      <div class="sanctuary-panel panel-section">
        <div class="section-heading">
          <h3 class="section-title">
            <i class="pi pi-sparkles"></i>
            روزمرہ عبادات • {{ hijriToday.formattedUr }}
          </h3>
        </div>
        <div class="worship-shortcuts">
          <button type="button" class="worship-shortcut-card" @click="emit('open-worship', 'azkar')">
            <i class="pi pi-sun"></i>
            <strong>مسنون اذکار و دعائیں</strong>
            <span>صبح و شام کاؤنٹر</span>
          </button>
          <button type="button" class="worship-shortcut-card" @click="emit('open-worship', 'asma')">
            <i class="pi pi-star"></i>
            <strong>99 اسماء الحسنیٰ</strong>
            <span>معنی اور تلفظ</span>
          </button>
          <button type="button" class="worship-shortcut-card" @click="emit('open-worship', 'tracker')">
            <i class="pi pi-check-square"></i>
            <strong>نماز و عمل ٹریکر</strong>
            <span>ہجری کیلنڈر اور گراف</span>
          </button>
          <button type="button" class="worship-shortcut-card" @click="emit('open-worship', 'tools')">
            <i class="pi pi-calculator"></i>
            <strong>ذاتی دعائیں و زکوٰۃ</strong>
            <span>دعا ڈائری اور زکوٰۃ</span>
          </button>
        </div>
      </div>

      <!-- App UI Theme Switcher (Default Emerald Sanctuary + Midone Clean Daylight) -->
      <div class="sanctuary-panel panel-section">
        <div class="section-heading">
          <h3 class="section-title">
            <i class="pi pi-palette"></i>
            ایپ تھیم منتخب کریں (ڈیزائن اسٹائل)
          </h3>
        </div>
        <div class="theme-picker-grid">
          <button
            type="button"
            class="theme-pick-card"
            :class="{ active: uiTheme !== 'midone' }"
            @click="emit('update-ui-theme', 'primevue')"
          >
            <div class="theme-swatch swatch-primevue"></div>
            <strong>زمرد محراب (کلاسک)</strong>
            <span>گہرا سنہری و زمرد ڈیزائن</span>
          </button>
          <button
            type="button"
            class="theme-pick-card"
            :class="{ active: uiTheme === 'midone' }"
            @click="emit('update-ui-theme', 'midone')"
          >
            <div class="theme-swatch swatch-midone"></div>
            <strong>میڈون کلین (روشن)</strong>
            <span>صاف سفید ڈے لائٹ ڈیزائن</span>
          </button>
        </div>
      </div>

      <!-- 1-Tap Beta Feedback & Bug Report -->
      <div class="sanctuary-panel panel-section">
        <div class="section-heading">
          <h3 class="section-title">
            <i class="pi pi-search-plus"></i>
            اردو خط کا سائز (بزرگوں کے لیے آسان مطالعہ)
          </h3>
        </div>
        <div style="display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 10px">
          <Button
            v-for="opt in fontScaleOptions"
            :key="opt.value"
            :label="opt.label"
            size="small"
            :severity="Math.abs(fontScale - opt.value) < 0.05 ? 'warn' : 'secondary'"
            :outlined="Math.abs(fontScale - opt.value) >= 0.05"
            @click="emit('update-font-scale', opt.value)"
          />
        </div>
        <div class="prayer-time-card" style="justify-content: center; text-align: center">
          <span class="worship-urdu-text" style="color: #fcfaf2">لوگوں سے اچھی بات کہو — (سورۃ البقرۃ، آیت 83)</span>
        </div>
      </div>

      <!-- App Version & Build Info Card -->
      <div class="sanctuary-panel panel-section">
        <div class="section-heading">
          <h3 class="section-title">
            <i class="pi pi-info-circle"></i>
            ایپ کی معلومات (App Info)
          </h3>
          <Tag :value="`v${APP_VERSION_LABEL}`" severity="success" rounded />
        </div>
        <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 8px; font-size: 0.82rem; color: var(--text-secondary)">
          <div><strong>ایپ نام:</strong> آبِ حیات (Aab-e-Hayat)</div>
          <div><strong>ورژن نمبر:</strong> {{ APP_VERSION_LABEL }} (Build {{ APP_BUILD_CODE }})</div>
          <div><strong>حیثیت:</strong> 100% مفت • اشتہارات سے پاک • آف لائن</div>
        </div>
      </div>

      <div class="sanctuary-panel panel-section">
        <div class="section-heading">
          <h3 class="section-title">
            <i class="pi pi-comments"></i>
            رائے یا مسئلہ بتائیں (v{{ APP_VERSION_LABEL }})
          </h3>
        </div>
        <p style="margin: 0 0 12px; font-size: 0.86rem; color: var(--text-secondary)">
          آبِ حیات بیٹا ورژن کو مزید بہتر بنانے کے لیے اپنی تجویز یا کسی بھی مسئلے کی اطلاع ہمیں ایک کلک میں بھیجیں:
        </p>
        <div style="display: flex; gap: 8px; flex-wrap: wrap">
          <Button label="GitHub Issue" icon="pi pi-github" size="small" outlined @click="openFeedback('github')" />
          <Button label="ای میل بھیجیں" icon="pi pi-envelope" size="small" severity="warn" outlined @click="openFeedback('email')" />
          <Button label="WhatsApp پیغام" icon="pi pi-whatsapp" size="small" severity="success" outlined @click="openFeedback('whatsapp')" />
        </div>
      </div>
    </div>

    <!-- SECTION C: FULL SEARCHABLE LIST (Mobile Card List + Desktop PrimeVue DataTable) -->
    <div v-else class="sanctuary-panel panel-section">
      <div class="explorer-toolbar">
        <h3 class="section-title">
          <i class="pi pi-list"></i>
          فہرستِ احکام ({{ filteredCommandments.length }})
        </h3>

        <div class="explorer-filters">
          <InputText
            v-model="searchQuery"
            placeholder="اردو، English، سورت یا حکم نمبر تلاش کریں..."
            size="small"
            style="flex: 1; min-width: 180px"
          />
          <Select
            v-model="selectedCategory"
            :options="categoryDropdownOptions"
            optionLabel="label"
            optionValue="value"
            size="small"
            style="min-width: 165px"
          />
          <div style="display: flex; gap: 6px; flex-wrap: wrap">
            <Button
              label="سب"
              size="small"
              :severity="filterQuick === 'all' && !selectedSurah ? 'warn' : 'secondary'"
              :outlined="filterQuick !== 'all' || !!selectedSurah"
              @click="filterQuick = 'all'; selectedSurah = ''"
            />
            <Button
              label="پسندیدہ"
              icon="pi pi-heart-fill"
              size="small"
              :severity="filterQuick === 'favorites' ? 'danger' : 'secondary'"
              :outlined="filterQuick !== 'favorites'"
              @click="filterQuick = filterQuick === 'favorites' ? 'all' : 'favorites'"
            />
            <Button
              label="عمل"
              icon="pi pi-verified"
              size="small"
              :severity="filterQuick === 'practiced' ? 'success' : 'secondary'"
              :outlined="filterQuick !== 'practiced'"
              @click="filterQuick = filterQuick === 'practiced' ? 'all' : 'practiced'"
            />
            <Button
              label="نوٹس"
              icon="pi pi-pencil"
              size="small"
              :severity="filterQuick === 'notes' ? 'info' : 'secondary'"
              :outlined="filterQuick !== 'notes'"
              @click="filterQuick = filterQuick === 'notes' ? 'all' : 'notes'"
            />
          </div>
        </div>
      </div>

      <!-- Mobile Native Card List (Zero horizontal scroll!) -->
      <div class="mobile-only-list">
        <article
          v-for="item in filteredCommandments.slice(0, mobileVisibleCount)"
          :key="item.id"
          class="mobile-cmd-card card-with-bg"
          :style="{ '--card-bg': `url(/backgrounds/cards/${item.bg_image})` }"
          @click="emit('open-in-swipe', item.id)"
        >
          <div style="display: flex; align-items: center; justify-content: space-between; gap: 8px">
            <Tag :value="`حکم #${item.id}`" severity="warn" rounded />
            <Tag :value="item.category_ur" severity="success" rounded />
          </div>
          <p class="mobile-cmd-text">{{ item.text_ur }}</p>
          <div style="display: flex; align-items: center; justify-content: space-between; gap: 8px">
            <span style="color: var(--gold-soft); font-size: 0.82rem; font-weight: 600">{{ item.reference_ur }}</span>
            <div style="display: flex; gap: 4px" @click.stop>
              <Button
                :icon="item.is_favorite ? 'pi pi-heart-fill' : 'pi pi-heart'"
                size="small"
                rounded
                text
                :severity="item.is_favorite ? 'danger' : 'secondary'"
                @click="emit('toggle-favorite', item.id)"
              />
              <Button
                icon="pi pi-share-alt"
                size="small"
                rounded
                text
                severity="warn"
                @click="emit('open-share', item)"
              />
            </div>
          </div>
        </article>

        <Button
          v-if="filteredCommandments.length > mobileVisibleCount"
          :label="`مزید دکھائیں (${filteredCommandments.length - mobileVisibleCount} باقی)`"
          severity="secondary"
          outlined
          style="width: 100%"
          @click="mobileVisibleCount += 25"
        />
      </div>

      <!-- Desktop PrimeVue DataTable -->
      <div class="desktop-only-table">
        <DataTable
          :value="filteredCommandments"
          paginator
          :rows="10"
          :rowsPerPageOptions="[10, 25, 50, 100]"
          stripedRows
          responsiveLayout="scroll"
          @row-click="onRowClick"
        >
          <Column field="id" header="#" style="width: 64px">
            <template #body="{ data }">
              <Tag :value="`${data.id}`" severity="warn" rounded />
            </template>
          </Column>

          <Column field="text_ur" header="قرآنی حکم">
            <template #body="{ data }">
              <div class="table-urdu-cell">{{ data.text_ur }}</div>
              <div v-if="data.note" style="font-size: 0.78rem; color: #93c5fd; margin-top: 2px">
                <i class="pi pi-pencil" style="font-size: 0.72rem; margin-left: 4px"></i>{{ data.note }}
              </div>
            </template>
          </Column>

          <Column field="reference_ur" header="حوالہ" style="min-width: 185px">
            <template #body="{ data }">
              <span style="color: var(--gold-soft); font-weight: 600">{{ data.reference_ur }}</span>
            </template>
          </Column>

          <Column field="category_ur" header="موضوع" style="min-width: 140px">
            <template #body="{ data }">
              <Tag :value="data.category_ur" severity="success" rounded />
            </template>
          </Column>

          <Column header="عمل" style="width: 150px">
            <template #body="{ data }">
              <div style="display: flex; align-items: center; gap: 4px" @click.stop>
                <Button
                  :icon="data.is_favorite ? 'pi pi-heart-fill' : 'pi pi-heart'"
                  rounded
                  text
                  :severity="data.is_favorite ? 'danger' : 'secondary'"
                  @click="emit('toggle-favorite', data.id)"
                  aria-label="پسندیدہ"
                />
                <Button
                  :icon="data.is_practiced ? 'pi pi-verified' : 'pi pi-check'"
                  rounded
                  text
                  :severity="data.is_practiced ? 'success' : 'secondary'"
                  @click="emit('toggle-practiced', data.id)"
                  aria-label="عمل کیا"
                />
                <Button
                  icon="pi pi-share-alt"
                  rounded
                  text
                  severity="warn"
                  @click="emit('open-share', data)"
                  aria-label="شیئر کریں"
                />
              </div>
            </template>
          </Column>
        </DataTable>
      </div>
    </div>
  </section>
</template>
