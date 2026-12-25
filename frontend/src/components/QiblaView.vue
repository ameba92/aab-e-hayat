<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import Button from 'primevue/button'
import Select from 'primevue/select'
import Tag from 'primevue/tag'
import { CITIES, calculateQibla } from '../utils/prayerTimes'

const props = defineProps({
  location: { type: Object, required: true }
})

const emit = defineEmits(['update-location', 'detect-gps', 'notify'])

const deviceHeading = ref(null)
const sensorActive = ref(false)
const sensorError = ref('')
const manualDialAngle = ref(0)
let lastAlignedState = false

const qibla = computed(() => calculateQibla(props.location.lat, props.location.lng))

const effectiveHeading = computed(() =>
  sensorActive.value && deviceHeading.value !== null ? deviceHeading.value : manualDialAngle.value
)

// Angle the Kaaba pointer should point relative to the top of the phone
const kaabaPointerAngle = computed(() => {
  return (qibla.value.bearing - effectiveHeading.value + 360) % 360
})

const alignmentDiff = computed(() => {
  const diff = Math.abs(kaabaPointerAngle.value)
  return Math.min(diff, 360 - diff)
})

const isAligned = computed(() => sensorActive.value && alignmentDiff.value <= 6)

const directionLabelUr = computed(() => {
  const b = qibla.value.bearing
  if (b >= 337.5 || b < 22.5) return 'شمال (North)'
  if (b < 67.5) return 'شمال مشرق (NE)'
  if (b < 112.5) return 'مشرق (East)'
  if (b < 157.5) return 'جنوب مشرق (SE)'
  if (b < 202.5) return 'جنوب (South)'
  if (b < 247.5) return 'جنوب مغرب (SW)'
  if (b < 292.5) return 'مغرب (West)'
  return 'شمال مغرب (NW)'
})

function handleOrientation(e) {
  let heading = null
  if (typeof e.webkitCompassHeading === 'number' && !Number.isNaN(e.webkitCompassHeading)) {
    heading = e.webkitCompassHeading
  } else if (typeof e.alpha === 'number' && !Number.isNaN(e.alpha)) {
    heading = (360 - e.alpha) % 360
  }
  if (heading !== null) {
    sensorActive.value = true
    deviceHeading.value = Math.round(heading * 10) / 10
    const diff = Math.min(
      Math.abs((qibla.value.bearing - heading + 360) % 360),
      360 - Math.abs((qibla.value.bearing - heading + 360) % 360)
    )
    if (diff <= 6 && !lastAlignedState) {
      lastAlignedState = true
      try {
        navigator.vibrate?.([25, 40, 25])
      } catch {
        // ignore
      }
    } else if (diff > 10) {
      lastAlignedState = false
    }
  }
}

async function enableCompassSensor() {
  sensorError.value = ''
  try {
    if (typeof DeviceOrientationEvent !== 'undefined' && typeof DeviceOrientationEvent.requestPermission === 'function') {
      const res = await DeviceOrientationEvent.requestPermission()
      if (res !== 'granted') {
        sensorError.value = 'کمپاس سینسر کی اجازت نہیں ملی۔'
        return
      }
    }
    window.addEventListener('deviceorientationabsolute', handleOrientation, true)
    window.addEventListener('deviceorientation', handleOrientation, true)
    emit('notify', {
      severity: 'info',
      summary: 'کمپاس فعال ہو گیا',
      detail: 'فون کو ہموار رکھیں اور ہلکا سا 8 کی شکل میں گھما کر کیلیبریٹ کریں۔'
    })
  } catch {
    sensorError.value = 'اس ڈیوائس پر لائیو کمپاس دستیاب نہیں، نیچے دیا گیا زاویہ استعمال کریں۔'
  }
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

onMounted(() => {
  window.addEventListener('deviceorientationabsolute', handleOrientation, true)
  window.addEventListener('deviceorientation', handleOrientation, true)
})

onUnmounted(() => {
  window.removeEventListener('deviceorientationabsolute', handleOrientation, true)
  window.removeEventListener('deviceorientation', handleOrientation, true)
})
</script>

<template>
  <section class="dashboard-grid" aria-label="قبلہ نما">
    <!-- Location Header -->
    <div class="sanctuary-panel panel-section" style="display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 12px">
      <div>
        <h2 class="section-title" style="font-size: 1.25rem">
          <i class="pi pi-compass"></i>
          قبلہ نما — Qibla Direction Finder
        </h2>
        <p style="margin: 4px 0 0; color: var(--text-muted); font-size: 0.88rem">
          موجودہ مقام: <strong style="color: var(--gold-soft)">{{ location.label_ur }}</strong>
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
          style="min-width: 210px"
          @update:modelValue="onSelectCity"
        />
        <Button
          label="آٹو GPS"
          icon="pi pi-map-marker"
          size="small"
          severity="warn"
          outlined
          @click="emit('detect-gps')"
        />
      </div>
    </div>

    <!-- Main Illuminated Qibla Compass Card -->
    <div class="sanctuary-panel qibla-stage" :class="{ aligned: isAligned }">
      <div class="qibla-status-row">
        <Tag
          :value="isAligned ? 'قبلہ رخ بالکل درست ہے ✓' : sensorActive ? 'فون کو گھما کر کعبہ کا نشان اوپر لائیں' : 'مقناطیسی کمپاس یا زاویہ دیکھیں'"
          :severity="isAligned ? 'success' : 'warn'"
          rounded
        />
        <Button
          v-if="!sensorActive"
          label="لائیو کمپاس آن کریں"
          icon="pi pi-sync"
          size="small"
          outlined
          @click="enableCompassSensor"
        />
      </div>

      <!-- Compass Dial -->
      <div class="compass-outer">
        <!-- Fixed Top Alignment Marker -->
        <div class="compass-top-notch" :class="{ aligned: isAligned }"></div>

        <!-- Rotating Cardinal Ring -->
        <div
          class="compass-ring"
          :style="{ transform: `rotate(${-effectiveHeading}deg)` }"
        >
          <span class="cardinal n">N</span>
          <span class="cardinal e">E</span>
          <span class="cardinal s">S</span>
          <span class="cardinal w">W</span>
          <div class="compass-ticks"></div>
        </div>

        <!-- Kaaba Pointer Needle -->
        <div
          class="qibla-needle-wrap"
          :style="{ transform: `rotate(${kaabaPointerAngle}deg)` }"
        >
          <div class="qibla-kaaba-badge">
            <svg viewBox="0 0 36 36" width="26" height="26" aria-hidden="true">
              <rect x="6" y="7" width="24" height="22" rx="3" fill="#111827" stroke="#f3d77d" stroke-width="2" />
              <rect x="6" y="12" width="24" height="3.5" fill="#e5c158" />
              <rect x="19" y="18" width="5" height="9" rx="1" fill="#d9b44a" />
            </svg>
          </div>
          <div class="qibla-needle-shaft"></div>
        </div>

        <!-- Center Readout -->
        <div class="compass-center-hub">
          <div style="font-size: 1.55rem; font-weight: 700; color: var(--gold-soft)">
            {{ qibla.bearing }}°
          </div>
          <div style="font-size: 0.74rem; color: var(--text-secondary)">قبلہ کا زاویہ</div>
        </div>
      </div>

      <!-- Metrics Strip -->
      <div class="qibla-metrics">
        <div class="qibla-metric-box">
          <span class="kpi-label">سمت (Direction)</span>
          <strong style="color: var(--gold-soft)">{{ directionLabelUr }}</strong>
        </div>
        <div class="qibla-metric-box">
          <span class="kpi-label">بیت اللہ سے فاصلہ</span>
          <strong style="color: #6ee7b7">{{ qibla.distanceKm.toLocaleString() }} km</strong>
        </div>
        <div class="qibla-metric-box">
          <span class="kpi-label">سینسر اسٹیٹس</span>
          <strong>{{ sensorActive ? `لائیو (${effectiveHeading}°)` : 'دستی / اسٹیک' }}</strong>
        </div>
      </div>

      <p v-if="sensorError" style="margin: 0; color: #fda4af; font-size: 0.85rem">{{ sensorError }}</p>
      <p style="margin: 0; color: var(--text-muted); font-size: 0.82rem; text-align: center">
        بہترین نتیجے کے لیے فون کو مقناطیس یا دھاتی کور سے دور اور زمین کے متوازی رکھیں۔
      </p>
    </div>
  </section>
</template>
