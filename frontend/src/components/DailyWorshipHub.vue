<script setup>
import { computed, ref } from 'vue'
import Button from 'primevue/button'
import InputText from 'primevue/inputtext'
import Tag from 'primevue/tag'
import ProgressBar from 'primevue/progressbar'
import {
  ASMA_UL_HUSNA,
  EVENING_AZKAR,
  MASNOON_DUAS,
  MORNING_AZKAR
} from '../data/dailyWorshipData'
import {
  getHijriDate,
  getUpcomingIslamicEvents,
  loadHijriOffset,
  saveHijriOffset
} from '../utils/hijriCalendar'

const props = defineProps({
  mode: { type: String, required: true } // 'azkar' | 'asma' | 'tracker'
})

const emit = defineEmits(['notify', 'hijri-changed'])

function todayStr(date = new Date()) {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

// ---------- 1. SUBAH-O-SHAM AZKAR ----------
const AZKAR_KEY = 'aab_e_hayat_azkar_progress_v1'
const azkarPeriod = ref(new Date().getHours() < 15 ? 'morning' : 'evening')

function loadAzkarState() {
  try {
    const raw = localStorage.getItem(AZKAR_KEY)
    if (raw) {
      const parsed = JSON.parse(raw)
      if (parsed.date === todayStr()) return parsed.counts || {}
    }
  } catch {
    // ignore
  }
  return {}
}
const azkarCounts = ref(loadAzkarState())

function saveAzkarState() {
  try {
    localStorage.setItem(AZKAR_KEY, JSON.stringify({ date: todayStr(), counts: azkarCounts.value }))
  } catch {
    // ignore
  }
}

const activeAzkarList = computed(() =>
  azkarPeriod.value === 'morning' ? MORNING_AZKAR : EVENING_AZKAR
)

const azkarDoneCount = computed(
  () => activeAzkarList.value.filter((a) => (azkarCounts.value[a.id] || 0) >= a.target).length
)

const azkarProgressPct = computed(() =>
  Math.round((azkarDoneCount.value / Math.max(1, activeAzkarList.value.length)) * 100)
)

function tapAzkar(item) {
  const cur = azkarCounts.value[item.id] || 0
  if (cur >= item.target) return
  azkarCounts.value = { ...azkarCounts.value, [item.id]: cur + 1 }
  navigator.vibrate?.(cur + 1 >= item.target ? [18, 28, 18] : 10)
  saveAzkarState()
  if (cur + 1 === item.target) {
    emit('notify', {
      severity: 'success',
      summary: `${item.title_ur} مکمل ہو گیا ✓`,
      detail: 'ماشاءاللہ! اللہ قبول فرمائے۔'
    })
  }
}

function resetAzkarPeriod() {
  const next = { ...azkarCounts.value }
  for (const a of activeAzkarList.value) delete next[a.id]
  azkarCounts.value = next
  saveAzkarState()
}

// ---------- 2. POCKET MASNOON DUAS ----------
const selectedDuaCat = ref('all')
const duaCategories = computed(() => {
  const cats = Array.from(new Set(MASNOON_DUAS.map((d) => d.cat_ur)))
  return ['all', ...cats]
})
const filteredDuas = computed(() =>
  selectedDuaCat.value === 'all'
    ? MASNOON_DUAS
    : MASNOON_DUAS.filter((d) => d.cat_ur === selectedDuaCat.value)
)

async function shareTextCard(title, arabic, urdu, ref) {
  const text = `${title}\n\n${arabic}\n\n${urdu}\n(${ref})\n— آبِ حیات (احکامِ قرآن 100)`
  if (navigator.share) {
    try {
      await navigator.share({ title, text })
      return
    } catch {
      // fallback to clipboard
    }
  }
  try {
    await navigator.clipboard.writeText(text)
    emit('notify', { severity: 'success', summary: 'دعا کاپی ہو گئی', detail: title })
  } catch {
    emit('notify', { severity: 'info', summary: title, detail: urdu })
  }
}

// ---------- 3. 99 NAMES OF ALLAH (ASMA-UL-HUSNA) ----------
const asmaSearch = ref('')
const filteredAsma = computed(() => {
  const q = asmaSearch.value.trim().toLowerCase()
  if (!q) return ASMA_UL_HUSNA
  return ASMA_UL_HUSNA.filter(
    (n) =>
      String(n.id) === q ||
      n.ar.includes(q) ||
      n.ur.includes(q) ||
      n.en.toLowerCase().includes(q)
  )
})

function speakAsma(name) {
  try {
    if (typeof window.AabEHayatNative?.speakCommandment === 'function') {
      window.AabEHayatNative.speakCommandment(name.ar, name.ur, true)
      return
    }
    if (typeof window.speechSynthesis !== 'undefined') {
      window.speechSynthesis.cancel()
      const u = new SpeechSynthesisUtterance(name.ar)
      u.lang = 'ar-SA'
      u.rate = 0.85
      window.speechSynthesis.speak(u)
    }
  } catch {
    // ignore
  }
}

// ---------- 4. DAILY 5-NAMAZ & AMAL HABIT TRACKER ----------
const AMAL_KEY = 'aab_e_hayat_amal_tracker_v1'
const AMAL_ITEMS = [
  { key: 'fajr', label_ur: 'نمازِ فجر', icon: 'pi pi-sun' },
  { key: 'dhuhr', label_ur: 'نمازِ ظہر', icon: 'pi pi-sun' },
  { key: 'asr', label_ur: 'نمازِ عصر', icon: 'pi pi-cloud' },
  { key: 'maghrib', label_ur: 'نمازِ مغرب', icon: 'pi pi-moon' },
  { key: 'isha', label_ur: 'نمازِ عشاء', icon: 'pi pi-star' },
  { key: 'hukm', label_ur: 'آج کا حکمِ قرآن', icon: 'pi pi-book' },
  { key: 'azkar', label_ur: 'صبح و شام اذکار', icon: 'pi pi-sparkles' }
]

function loadAmalLog() {
  try {
    const raw = localStorage.getItem(AMAL_KEY)
    if (raw) return JSON.parse(raw)
  } catch {
    // ignore
  }
  return {}
}
const amalLog = ref(loadAmalLog())
const todayKey = todayStr()

const todayAmal = computed(() => amalLog.value[todayKey] || {})
const todayAmalCount = computed(
  () => AMAL_ITEMS.filter((it) => !!todayAmal.value[it.key]).length
)
const todayAmalPct = computed(() => Math.round((todayAmalCount.value / AMAL_ITEMS.length) * 100))

function toggleAmal(key) {
  const curDay = { ...(amalLog.value[todayKey] || {}) }
  curDay[key] = !curDay[key]
  amalLog.value = { ...amalLog.value, [todayKey]: curDay }
  navigator.vibrate?.(12)
  try {
    localStorage.setItem(AMAL_KEY, JSON.stringify(amalLog.value))
  } catch {
    // ignore
  }
}

const last7DaysAmal = computed(() => {
  const days = []
  const now = new Date()
  const urDays = ['اتوار', 'پیر', 'منگل', 'بدھ', 'جمعرات', 'جمعہ', 'ہفتہ']
  for (let i = 6; i >= 0; i--) {
    const dt = new Date(now.getTime() - i * 86400000)
    const k = todayStr(dt)
    const rec = amalLog.value[k] || {}
    const count = AMAL_ITEMS.filter((it) => !!rec[it.key]).length
    days.push({
      key: k,
      dayUr: i === 0 ? 'آج' : urDays[dt.getDay()],
      count,
      pct: Math.round((count / AMAL_ITEMS.length) * 100)
    })
  }
  return days
})

// ---------- 5. LIVE HIJRI CALENDAR (+/-2 DAY ADJUSTMENT) ----------
const hijriOffset = ref(loadHijriOffset())
const hijriToday = computed(() => getHijriDate(new Date(), hijriOffset.value))
const upcomingEvents = computed(() => getUpcomingIslamicEvents(hijriToday.value))

function changeHijriOffset(delta) {
  const next = Math.max(-2, Math.min(2, hijriOffset.value + delta))
  hijriOffset.value = next
  saveHijriOffset(next)
  emit('hijri-changed', next)
}
</script>

<template>
  <!-- MODE A: SUBAH-O-SHAM AZKAR & POCKET MASNOON DUAS -->
  <div v-if="mode === 'azkar'" class="dashboard-grid">
    <div class="sanctuary-panel panel-section">
      <div class="section-heading">
        <h3 class="section-title">
          <i class="pi pi-sun"></i>
          صبح و شام کے مسنون اذکار ({{ azkarDoneCount }}/{{ activeAzkarList.length }})
        </h3>
        <div style="display: flex; gap: 6px">
          <Button
            label="صبح"
            size="small"
            :severity="azkarPeriod === 'morning' ? 'warn' : 'secondary'"
            :outlined="azkarPeriod !== 'morning'"
            @click="azkarPeriod = 'morning'"
          />
          <Button
            label="شام"
            size="small"
            :severity="azkarPeriod === 'evening' ? 'warn' : 'secondary'"
            :outlined="azkarPeriod !== 'evening'"
            @click="azkarPeriod = 'evening'"
          />
        </div>
      </div>

      <div style="margin-bottom: 12px">
        <ProgressBar :value="azkarProgressPct" :showValue="false" style="height: 6px" />
      </div>

      <div style="display: flex; flex-direction: column; gap: 10px">
        <div
          v-for="item in activeAzkarList"
          :key="item.id"
          class="prayer-time-card"
          style="flex-direction: column; align-items: stretch; gap: 8px; cursor: pointer"
          :style="{
            borderColor:
              (azkarCounts[item.id] || 0) >= item.target
                ? 'rgba(52, 211, 153, 0.7)'
                : 'rgba(217, 180, 74, 0.25)'
          }"
          @click="tapAzkar(item)"
        >
          <div style="display: flex; justify-content: space-between; align-items: center; gap: 8px">
            <strong style="color: var(--gold-soft); font-size: 0.96rem">{{ item.title_ur }}</strong>
            <Tag
              :value="
                (azkarCounts[item.id] || 0) >= item.target
                  ? 'مکمل ✓'
                  : `${azkarCounts[item.id] || 0} / ${item.target}`
              "
              :severity="(azkarCounts[item.id] || 0) >= item.target ? 'success' : 'warn'"
              rounded
            />
          </div>
          <p class="worship-arabic-text">{{ item.arabic }}</p>
          <p class="worship-urdu-text">{{ item.urdu }}</p>
          <div style="display: flex; justify-content: space-between; align-items: center; font-size: 0.74rem; color: var(--text-muted)">
            <span>{{ item.ref_ur }}</span>
            <span>{{ (azkarCounts[item.id] || 0) >= item.target ? 'الحمدللہ' : 'گنتی کے لیے کارڈ پر ٹیپ کریں' }}</span>
          </div>
        </div>
      </div>

      <div style="margin-top: 10px; display: flex; justify-content: flex-end">
        <Button label="آج کی گنتی ری سیٹ کریں" icon="pi pi-refresh" size="small" severity="secondary" text @click="resetAzkarPeriod" />
      </div>
    </div>

    <!-- Pocket Masnoon Duas -->
    <div class="sanctuary-panel panel-section">
      <div class="section-heading">
        <h3 class="section-title">
          <i class="pi pi-heart"></i>
          روزمرہ کی مسنون دعائیں ({{ filteredDuas.length }})
        </h3>
      </div>

      <div style="display: flex; gap: 6px; flex-wrap: wrap; margin-bottom: 12px">
        <Button
          v-for="cat in duaCategories"
          :key="cat"
          :label="cat === 'all' ? 'سب دعائیں' : cat"
          size="small"
          :severity="selectedDuaCat === cat ? 'warn' : 'secondary'"
          :outlined="selectedDuaCat !== cat"
          @click="selectedDuaCat = cat"
        />
      </div>

      <div style="display: flex; flex-direction: column; gap: 10px">
        <div
          v-for="dua in filteredDuas"
          :key="dua.id"
          class="prayer-time-card"
          style="flex-direction: column; align-items: stretch; gap: 7px"
        >
          <div style="display: flex; justify-content: space-between; align-items: center; gap: 8px">
            <strong style="color: var(--gold-soft)">{{ dua.title_ur }}</strong>
            <div style="display: flex; align-items: center; gap: 6px">
              <Tag :value="dua.cat_ur" severity="success" rounded />
              <Button
                icon="pi pi-share-alt"
                size="small"
                rounded
                outlined
                severity="warn"
                aria-label="دعا شیئر کریں"
                @click="shareTextCard(dua.title_ur, dua.arabic, dua.urdu, dua.ref_ur)"
              />
            </div>
          </div>
          <p class="worship-arabic-text">{{ dua.arabic }}</p>
          <p class="worship-urdu-text">{{ dua.urdu }}</p>
          <div style="font-size: 0.74rem; color: var(--text-muted)">{{ dua.ref_ur }}</div>
        </div>
      </div>
    </div>
  </div>

  <!-- MODE B: 99 NAMES OF ALLAH (ASMA-UL-HUSNA) -->
  <div v-else-if="mode === 'asma'" class="sanctuary-panel panel-section">
    <div class="section-heading">
      <h3 class="section-title">
        <i class="pi pi-sparkles"></i>
        اسماء الحسنیٰ — اللہ کے 99 خوبصورت نام ({{ filteredAsma.length }})
      </h3>
    </div>

    <div style="margin-bottom: 12px">
      <InputText
        v-model="asmaSearch"
        placeholder="تلاش کریں (مثلاً الرزاق، شفا، الرحمن، 1-99)..."
        size="small"
        style="width: 100%"
      />
    </div>

    <div class="asma-grid">
      <article v-for="n in filteredAsma" :key="n.id" class="asma-card">
        <div style="display: flex; justify-content: space-between; align-items: center; width: 100%">
          <span class="asma-num">#{{ n.id }}</span>
          <div style="display: flex; gap: 4px">
            <button type="button" class="asma-mini-btn" aria-label="تلفظ سنیں" @click="speakAsma(n)">
              <i class="pi pi-volume-up"></i>
            </button>
            <button
              type="button"
              class="asma-mini-btn"
              aria-label="شیئر کریں"
              @click="shareTextCard(`اسمِ الٰہی #${n.id}`, n.ar, n.ur, 'اسماء الحسنیٰ')"
            >
              <i class="pi pi-share-alt"></i>
            </button>
          </div>
        </div>
        <div class="asma-arabic">{{ n.ar }}</div>
        <div class="asma-en">{{ n.en }}</div>
        <div class="asma-urdu">{{ n.ur }}</div>
      </article>
    </div>
  </div>

  <!-- MODE C: DAILY 5-NAMAZ HABIT TRACKER & HIJRI CALENDAR -->
  <div v-else class="dashboard-grid">
    <!-- Daily 5-Namaz & Amal Check-in -->
    <div class="sanctuary-panel panel-section">
      <div class="section-heading">
        <h3 class="section-title">
          <i class="pi pi-check-square"></i>
          آج کا نماز و عمل ٹریکر ({{ todayAmalCount }}/{{ AMAL_ITEMS.length }})
        </h3>
        <Tag :value="`${todayAmalPct}%`" :severity="todayAmalPct >= 80 ? 'success' : 'warn'" rounded />
      </div>

      <div style="margin-bottom: 12px">
        <ProgressBar :value="todayAmalPct" :showValue="false" style="height: 7px" />
      </div>

      <div class="amal-grid">
        <button
          v-for="it in AMAL_ITEMS"
          :key="it.key"
          type="button"
          class="amal-pill"
          :class="{ done: !!todayAmal[it.key] }"
          @click="toggleAmal(it.key)"
        >
          <i :class="todayAmal[it.key] ? 'pi pi-check-circle' : it.icon"></i>
          <span>{{ it.label_ur }}</span>
        </button>
      </div>

      <!-- 7-Day Consistency Chart -->
      <div style="margin-top: 16px">
        <div style="font-size: 0.82rem; color: var(--text-muted); margin-bottom: 8px">
          گزشتہ 7 دنوں کی کارکردگی (مکمل پرائیویٹ — صرف آپ کے فون میں):
        </div>
        <div class="week-bars">
          <div v-for="d in last7DaysAmal" :key="d.key" class="week-bar-col">
            <span class="week-bar-val">{{ d.count }}/7</span>
            <div class="week-bar-track">
              <div class="week-bar-fill" :style="{ height: `${Math.max(10, d.pct)}%` }"></div>
            </div>
            <span class="week-bar-day">{{ d.dayUr }}</span>
          </div>
        </div>
      </div>
    </div>

    <!-- Live Hijri Calendar & Upcoming Islamic Dates -->
    <div class="sanctuary-panel panel-section">
      <div class="section-heading">
        <h3 class="section-title">
          <i class="pi pi-calendar"></i>
          ہجری کیلنڈر اور اسلامی ایام
        </h3>
        <div style="display: flex; align-items: center; gap: 4px">
          <Button icon="pi pi-minus" size="small" rounded outlined severity="secondary" aria-label="ایک دن کم" @click="changeHijriOffset(-1)" />
          <span style="font-size: 0.76rem; color: var(--gold-soft); min-width: 56px; text-align: center">
            چاند: {{ hijriOffset > 0 ? `+${hijriOffset}` : hijriOffset }}
          </span>
          <Button icon="pi pi-plus" size="small" rounded outlined severity="secondary" aria-label="ایک دن زیادہ" @click="changeHijriOffset(1)" />
        </div>
      </div>

      <div class="ramadan-hero" style="margin-bottom: 12px; padding: 14px">
        <div style="font-size: 0.8rem; color: var(--text-muted)">آج کی اسلامی تاریخ</div>
        <div style="font-size: 1.45rem; font-weight: 700; color: var(--gold-soft); margin: 4px 0">
          {{ hijriToday.formattedUr }}
        </div>
        <div v-if="hijriToday.sunnahFastHint" style="font-size: 0.82rem; color: var(--accent-emerald); margin-top: 4px">
          🌙 {{ hijriToday.sunnahFastHint }}
        </div>
      </div>

      <div style="display: flex; flex-direction: column; gap: 8px">
        <div v-for="ev in upcomingEvents.slice(0, 6)" :key="ev.name_ur" class="prayer-time-card">
          <div>
            <div style="font-weight: 700; font-size: 0.92rem; color: var(--text-primary)">{{ ev.name_ur }}</div>
            <div style="font-size: 0.76rem; color: var(--text-muted)">{{ ev.note_ur }}</div>
          </div>
          <div style="text-align: left">
            <Tag :value="ev.dateUr" severity="warn" rounded />
            <div style="font-size: 0.72rem; color: var(--accent-emerald); margin-top: 3px">
              {{ ev.daysApprox === 0 ? 'آج!' : `تقریباً ${ev.daysApprox} دن باقی` }}
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
