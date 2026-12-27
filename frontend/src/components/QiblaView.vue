<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import Button from 'primevue/button'
import Select from 'primevue/select'
import Tag from 'primevue/tag'
import { CITIES, calculateQibla, calculateSunPosition } from '../utils/prayerTimes'

const props = defineProps({
  location: { type: Object, required: true }
})

const emit = defineEmits(['update-location', 'detect-gps', 'notify'])

const deviceHeading = ref(null)
const smoothRingAngle = ref(0)
const smoothKaabaAngle = ref(0)
const sensorActive = ref(false)
const sensorSource = ref('none') // 'native' | 'webkit' | 'absolute_web' | 'none'
const calibrationAccuracy = ref(3) // 0=unreliable, 1=low, 2=medium, 3=high
const declinationDeg = ref(0)
const sensorError = ref('')
const now = ref(new Date())
let clockTimer = null
let lastAlignedState = false

const qibla = computed(() => calculateQibla(props.location.lat, props.location.lng))
const sunPos = computed(() => calculateSunPosition(now.value, props.location.lat, props.location.lng))

const effectiveHeading = computed(() =>
  sensorActive.value && deviceHeading.value !== null ? deviceHeading.value : 0
)

// Shortest-path angular interpolation so dial never whips 360° across 0°/359°
function shortestStep(current, target) {
  const curNorm = ((current % 360) + 360) % 360
  let delta = ((target - curNorm + 540) % 360) - 180
  return current + delta
}

function applyHeading(trueNorthHeading, accuracy = 3, decl = 0, src = 'native') {
  sensorActive.value = true
  sensorSource.value = src
  calibrationAccuracy.value = accuracy
  declinationDeg.value = Math.round(decl * 10) / 10
  deviceHeading.value = Math.round(trueNorthHeading * 10) / 10

  const targetRing = -trueNorthHeading
  const targetKaaba = (qibla.value.bearing - trueNorthHeading + 360) % 360
  smoothRingAngle.value = shortestStep(smoothRingAngle.value, targetRing)
  smoothKaabaAngle.value = shortestStep(smoothKaabaAngle.value, targetKaaba)

  const diff = Math.min(targetKaaba, 360 - targetKaaba)
  if (diff <= 5 && !lastAlignedState) {
    lastAlignedState = true
    try {
      navigator.vibrate?.([30, 45, 30])
    } catch {
      // ignore
    }
  } else if (diff > 9) {
    lastAlignedState = false
  }
}

const alignmentDiff = computed(() => {
  const rel = (qibla.value.bearing - effectiveHeading.value + 360) % 360
  return Math.round(Math.min(rel, 360 - rel))
})

const isAligned = computed(() => sensorActive.value && alignmentDiff.value <= 5)

const turnGuidanceUr = computed(() => {
  if (!sensorActive.value) return 'کمپاس سینسر شروع ہو رہا ہے...'
  if (isAligned.value) return 'قبلہ رخ بالکل درست ہے ✓'
  const rel = (qibla.value.bearing - effectiveHeading.value + 360) % 360
  if (rel <= 180) {
    return `دائیں جانب ${Math.round(rel)}° گھمائیں →`
  }
  return `← بائیں جانب ${Math.round(360 - rel)}° گھمائیں`
})

const accuracyLabelUr = computed(() => {
  if (!sensorActive.value) return 'غیر فعال'
  if (calibrationAccuracy.value >= 3) return 'بہترین (True North) ✓'
  if (calibrationAccuracy.value === 2) return 'درمیانی'
  return 'کمزور — 8 کی شکل میں گھمائیں'
})

const directionLabelUr = computed(() => {
  const b = qibla.value.bearing
  if (b >= 337.5 || b < 22.5) return 'شمال (N)'
  if (b < 67.5) return 'شمال مشرق (NE)'
  if (b < 112.5) return 'مشرق (E)'
  if (b < 157.5) return 'جنوب مشرق (SE)'
  if (b < 202.5) return 'جنوب (S)'
  if (b < 247.5) return 'جنوب مغرب (SW)'
  if (b < 292.5) return 'مغرب (W)'
  return 'شمال مغرب (NW)'
})

// Sun marker angle relative to phone top (for visual sky cross-check!)
const sunMarkerAngle = computed(() => {
  return (sunPos.value.azimuth - effectiveHeading.value + 360) % 360
})

// ONLY accept genuine True/Magnetic North web events — NEVER relative `deviceorientation`!
function handleWebAbsoluteOrientation(e) {
  if (sensorSource.value === 'native') return
  if (typeof e.webkitCompassHeading === 'number' && !Number.isNaN(e.webkitCompassHeading)) {
    applyHeading(e.webkitCompassHeading, 3, 0, 'webkit')
    return
  }
  if (e.absolute === true && typeof e.alpha === 'number' && !Number.isNaN(e.alpha)) {
    const heading = (360 - e.alpha) % 360
    applyHeading(heading, 2, 0, 'absolute_web')
  }
}

function startCompassSensors() {
  sensorError.value = ''
  // 1. Prefer Native Android SensorManager (TYPE_ROTATION_VECTOR + GeomagneticField True North!)
  if (typeof window.AabEHayatNative?.startCompass === 'function') {
    window.__onNativeCompass = (heading, accuracy, decl) => {
      applyHeading(heading, accuracy, decl, 'native')
    }
    window.AabEHayatNative.startCompass(props.location.lat, props.location.lng)
    return
  }

  // 2. Fallback for iOS Safari / Desktop Mobile Web (strictly absolute-only)
  if (typeof DeviceOrientationEvent !== 'undefined' && typeof DeviceOrientationEvent.requestPermission === 'function') {
    DeviceOrientationEvent.requestPermission()
      .then((res) => {
        if (res === 'granted') {
          window.addEventListener('deviceorientation', handleWebAbsoluteOrientation, true)
        } else {
          sensorError.value = 'کمپاس سینسر کی اجازت نہیں ملی۔'
        }
      })
      .catch(() => {
        sensorError.value = 'کمپاس سینسر شروع نہیں ہو سکا۔'
      })
  } else {
    window.addEventListener('deviceorientationabsolute', handleWebAbsoluteOrientation, true)
  }
}

function stopCompassSensors() {
  if (typeof window.AabEHayatNative?.stopCompass === 'function') {
    window.AabEHayatNative.stopCompass()
  }
  delete window.__onNativeCompass
  window.removeEventListener('deviceorientationabsolute', handleWebAbsoluteOrientation, true)
  window.removeEventListener('deviceorientation', handleWebAbsoluteOrientation, true)
}

function openQiblaMapVerify() {
  // Opens Google Maps pointing from current location toward Kaaba coordinates for landmark verification
  const url = `https://qiblafinder.withgoogle.com/`
  window.open(url, '_blank', 'noopener')
}

const cityOptions = computed(() =>
  CITIES.map((c) => ({ label: `${c.label_ur} (${c.name})`, value: c.name }))
)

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

watch(
  () => [props.location.lat, props.location.lng],
  () => {
    smoothKaabaAngle.value = qibla.value.bearing
    if (typeof window.AabEHayatNative?.startCompass === 'function') {
      window.AabEHayatNative.startCompass(props.location.lat, props.location.lng)
    }
  }
)

onMounted(() => {
  smoothKaabaAngle.value = qibla.value.bearing
  startCompassSensors()
  clockTimer = setInterval(() => {
    now.value = new Date()
  }, 30000)
})

onUnmounted(() => {
  stopCompassSensors()
  if (clockTimer) clearInterval(clockTimer)
})
</script>

<template>
  <section class="dashboard-grid" aria-label="قبلہ نما">
    <!-- Location Header -->
    <div class="sanctuary-panel panel-section" style="display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 10px">
      <div>
        <h2 class="section-title" style="font-size: 1.18rem">
          <i class="pi pi-compass"></i>
          قبلہ نما — True North Compass
        </h2>
        <p style="margin: 4px 0 0; color: var(--text-secondary); font-size: 0.84rem">
          مقام: <strong style="color: var(--gold-soft)">{{ location.label_ur }}</strong>
          ({{ location.lat.toFixed(2) }}°, {{ location.lng.toFixed(2) }}°)
        </p>
      </div>

      <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap">
        <Select
          :modelValue="location.mode === 'city' ? location.name : null"
          :options="cityOptions"
          optionLabel="label"
          optionValue="value"
          filter
          placeholder="شہر منتخب کریں"
          size="small"
          style="min-width: 195px"
          @update:modelValue="onSelectCity"
        />
        <Button label="آٹو GPS" icon="pi pi-map-marker" size="small" severity="warn" outlined @click="emit('detect-gps')" />
      </div>
    </div>

    <!-- Calibration Warning Banner when Magnetic Interference is Detected -->
    <div
      v-if="sensorActive && calibrationAccuracy <= 1"
      class="sanctuary-panel"
      style="padding: 12px 16px; border-color: rgba(251, 113, 133, 0.7); background: rgba(127, 29, 29, 0.45); display: flex; align-items: center; gap: 10px"
    >
      <i class="pi pi-exclamation-triangle" style="color: #fda4af; font-size: 1.2rem"></i>
      <span style="font-size: 0.84rem; color: #ffe4e6">
        مقناطیسی خلل کی وجہ سے کمپاس کی دقت کم ہے۔ فون کو دھاتی کور/مقناطیس سے دور کر کے ہوا میں <strong>8</strong> کی شکل میں گھمائیں۔
      </span>
    </div>

    <!-- Main Illuminated Qibla Compass Card -->
    <div class="sanctuary-panel qibla-stage" :class="{ aligned: isAligned }">
      <div class="qibla-status-row">
        <Tag
          :value="turnGuidanceUr"
          :severity="isAligned ? 'success' : 'warn'"
          rounded
          style="font-size: 0.92rem; padding: 6px 14px"
        />
      </div>

      <!-- True-North Compass Dial -->
      <div class="compass-outer" dir="ltr">
        <div class="compass-top-notch" :class="{ aligned: isAligned }"></div>

        <!-- Rotating Cardinal Ring (True North) -->
        <div class="compass-ring" :style="{ transform: `rotate(${smoothRingAngle}deg)` }">
          <span class="cardinal n">N</span>
          <span class="cardinal e">E</span>
          <span class="cardinal s">S</span>
          <span class="cardinal w">W</span>
        </div>

        <!-- Live Daytime Sun Marker (for instant real-sky cross-check!) -->
        <div
          v-if="sunPos.isDaylight"
          class="sun-marker-wrap"
          :style="{ transform: `rotate(${sunMarkerAngle}deg)` }"
          title="موجودہ سورج کی سمت"
        >
          <span class="sun-dot" aria-label="سورج کی سمت">☀</span>
        </div>

        <!-- Kaaba Pointer Needle -->
        <div class="qibla-needle-wrap" :style="{ transform: `rotate(${smoothKaabaAngle}deg)` }">
          <div class="qibla-kaaba-badge">
            <svg viewBox="0 0 36 36" width="24" height="24" aria-hidden="true">
              <rect x="6" y="7" width="24" height="22" rx="3" fill="#111827" stroke="#f3d77d" stroke-width="2" />
              <rect x="6" y="12" width="24" height="3.5" fill="#e5c158" />
              <rect x="19" y="18" width="5" height="9" rx="1" fill="#d9b44a" />
            </svg>
          </div>
          <div class="qibla-needle-shaft"></div>
        </div>

        <!-- Center Readout -->
        <div class="compass-center-hub">
          <div style="font-size: 1.48rem; font-weight: 700; color: var(--gold-soft)">
            {{ qibla.bearing }}°
          </div>
          <div style="font-size: 0.72rem; color: var(--text-secondary)">
            {{ sensorActive ? `آپ کا رخ: ${effectiveHeading}°` : 'قبلہ کا زاویہ' }}
          </div>
        </div>
      </div>

      <!-- Verification Metrics -->
      <div class="qibla-metrics">
        <div class="qibla-metric-box">
          <span class="kpi-label">سمت (True North)</span>
          <strong style="color: var(--gold-soft)">{{ directionLabelUr }}</strong>
        </div>
        <div class="qibla-metric-box">
          <span class="kpi-label">بیت اللہ سے فاصلہ</span>
          <strong style="color: var(--accent-emerald)">{{ qibla.distanceKm.toLocaleString() }} km</strong>
        </div>
        <div class="qibla-metric-box">
          <span class="kpi-label">کمپاس دقت</span>
          <strong :style="{ color: calibrationAccuracy >= 2 ? 'var(--accent-emerald)' : 'var(--accent-rose)' }">
            {{ accuracyLabelUr }}
          </strong>
        </div>
      </div>

      <!-- Visual Sun Cross-Check & Map Verification -->
      <div style="display: flex; align-items: center; justify-content: center; gap: 10px; flex-wrap: wrap; text-align: center">
        <Tag
          v-if="sunPos.isDaylight"
          :value="`سورج کا زاویہ (تصدیق): ${sunPos.azimuth}° ☀`"
          severity="info"
          rounded
        />
        <Button
          label="Google Qibla AR تصدیق"
          icon="pi pi-external-link"
          size="small"
          severity="secondary"
          outlined
          @click="openQiblaMapVerify"
        />
      </div>

      <p v-if="sensorError" style="margin: 0; color: var(--accent-rose); font-size: 0.84rem">{{ sensorError }}</p>
      <p style="margin: 0; color: var(--text-muted); font-size: 0.78rem; text-align: center">
        نوٹ: درست نتیجے کے لیے اپنا شہر یا GPS لازمی منتخب کریں اور فون کو ہموار رکھ کر ہلکا سا 8 کی شکل میں کیلیبریٹ کریں۔
      </p>
    </div>
  </section>
</template>
