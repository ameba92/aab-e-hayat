<script setup>
import { computed, ref } from 'vue'
import Dialog from 'primevue/dialog'
import Button from 'primevue/button'
import Select from 'primevue/select'
import { CITIES } from '../utils/prayerTimes'

const props = defineProps({
  visible: { type: Boolean, default: false },
  location: { type: Object, required: true },
  fontScale: { type: Number, default: 1.0 },
  uiTheme: { type: String, default: 'primevue' }
})

const emit = defineEmits([
  'update:visible',
  'update-location',
  'detect-gps',
  'update-font-scale',
  'update-ui-theme',
  'finish'
])

const step = ref(1)
const notifRequested = ref(false)

const cityOptions = computed(() =>
  CITIES.map((c) => ({ label: `${c.label_ur} (${c.name})`, value: c.name }))
)

const fontOptions = [
  { label: 'چھوٹا', value: 0.88 },
  { label: 'درمیانہ (تجویز کردہ)', value: 1.0 },
  { label: 'بڑا', value: 1.16 },
  { label: 'بہت بڑا (بزرگوں کے لیے)', value: 1.32 }
]

function onPickCity(cityName) {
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

async function enableAlertsNow() {
  notifRequested.value = true
  try {
    if (typeof window.AabEHayatNative?.requestNotificationPermission === 'function') {
      window.AabEHayatNative.requestNotificationPermission()
    } else if (typeof Notification !== 'undefined' && Notification.permission === 'default') {
      await Notification.requestPermission()
    }
  } catch {
    // ignore
  }
}

function finishOnboarding() {
  emit('finish')
  emit('update:visible', false)
}
</script>

<template>
  <Dialog
    :visible="visible"
    modal
    :closable="false"
    :draggable="false"
    :style="{ width: 'min(94vw, 430px)' }"
    @update:visible="(v) => emit('update:visible', v)"
  >
    <template #header>
      <div style="display: flex; align-items: center; justify-content: space-between; width: 100%; gap: 8px">
        <div style="display: flex; align-items: center; gap: 8px">
          <img src="/app-icon.png" alt="آبِ حیات" style="width: 30px; height: 30px; border-radius: 8px" />
          <strong style="color: var(--gold-soft); font-size: 1.05rem">آبِ حیات میں خوش آمدید</strong>
        </div>
        <Button label="اسکپ" size="small" severity="secondary" text @click="finishOnboarding" />
      </div>
    </template>

    <!-- Progress Dots -->
    <div style="display: flex; justify-content: center; gap: 8px; margin-bottom: 14px">
      <span
        v-for="n in 3"
        :key="n"
        :style="{
          width: step === n ? '26px' : '9px',
          height: '9px',
          borderRadius: '999px',
          background: step >= n ? '#f3d77d' : 'rgba(255,255,255,0.18)',
          transition: 'all 0.2s ease'
        }"
      ></span>
    </div>

    <!-- Step 1: Location for Namaz & Qibla -->
    <div v-if="step === 1" style="display: flex; flex-direction: column; gap: 12px">
      <div style="text-align: center">
        <i class="pi pi-map-marker" style="font-size: 2rem; color: #34d399; margin-bottom: 6px"></i>
        <h3 style="margin: 0 0 4px; color: var(--text-primary)">1. اپنا شہر منتخب کریں</h3>
        <p style="margin: 0; font-size: 0.84rem; color: var(--text-muted)">
          درست اوقاتِ نماز اور قبلہ کی سمت کے لیے اپنا شہر چنیں یا GPS استعمال کریں۔
        </p>
      </div>

      <Select
        :modelValue="location.mode === 'city' ? location.name : null"
        :options="cityOptions"
        optionLabel="label"
        optionValue="value"
        filter
        placeholder="شہر تلاش کریں (مثلاً کراچی، لاہور، اسلام آباد)..."
        style="width: 100%"
        @update:modelValue="onPickCity"
      />

      <Button label="موجودہ GPS مقام خودکار تلاش کریں" icon="pi pi-compass" severity="success" outlined @click="emit('detect-gps')" />
      <div style="font-size: 0.78rem; color: var(--gold-soft); text-align: center">
        منتخب مقام: {{ location.label_ur }}
      </div>
    </div>

    <!-- Step 2: Notifications & Azan Permission -->
    <div v-else-if="step === 2" style="display: flex; flex-direction: column; gap: 12px; text-align: center">
      <i class="pi pi-bell" style="font-size: 2rem; color: var(--gold-soft)"></i>
      <h3 style="margin: 0; color: var(--text-primary)">2. اذان اور روزانہ یاددہانی فعال کریں</h3>
      <p style="margin: 0; font-size: 0.84rem; color: var(--text-muted); line-height: 1.8">
        اوقاتِ نماز کی اذان، 10 منٹ قبل تیاری اور روزانہ حکمِ قرآن کے پیغامات بروقت حاصل کرنے کے لیے نوٹیفکیشن کی اجازت دیں۔
      </p>
      <Button
        :label="notifRequested ? 'نوٹیفکیشن کی اجازت مانگ لی گئی ✓' : 'نوٹیفکیشن کی اجازت دیں'"
        :icon="notifRequested ? 'pi pi-check' : 'pi pi-bell'"
        :severity="notifRequested ? 'success' : 'warn'"
        @click="enableAlertsNow"
      />
    </div>

    <!-- Step 3: Comfortable Urdu Font Size -->
    <div v-else style="display: flex; flex-direction: column; gap: 12px">
      <div style="text-align: center">
        <i class="pi pi-search-plus" style="font-size: 2rem; color: var(--accent-emerald)"></i>
        <h3 style="margin: 4px 0; color: var(--text-primary)">3. اردو خط کا آرام دہ سائز چنیں</h3>
        <p style="margin: 0; font-size: 0.84rem; color: var(--text-muted)">
          آپ اسے کسی بھی وقت پڑھتے ہوئے تبدیل کر سکتے ہیں۔
        </p>
      </div>

      <div style="display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px">
        <Button
          v-for="opt in fontOptions"
          :key="opt.value"
          :label="opt.label"
          size="small"
          :severity="Math.abs(fontScale - opt.value) < 0.05 ? 'warn' : 'secondary'"
          :outlined="Math.abs(fontScale - opt.value) >= 0.05"
          @click="emit('update-font-scale', opt.value)"
        />
      </div>

      <div style="display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px">
        <Button
          label="زمرد محراب (ڈارک)"
          icon="pi pi-moon"
          size="small"
          :severity="uiTheme !== 'midone' ? 'warn' : 'secondary'"
          :outlined="uiTheme === 'midone'"
          @click="emit('update-ui-theme', 'primevue')"
        />
        <Button
          label="میڈون کلین (روشن)"
          icon="pi pi-sun"
          size="small"
          :severity="uiTheme === 'midone' ? 'warn' : 'secondary'"
          :outlined="uiTheme !== 'midone'"
          @click="emit('update-ui-theme', 'midone')"
        />
      </div>

      <div class="prayer-time-card" style="justify-content: center; text-align: center; padding: 14px">
        <span class="worship-urdu-text" style="color: var(--text-primary); font-weight: 700">
          لوگوں سے اچھی بات کہو — (سورۃ البقرۃ، آیت 83)
        </span>
      </div>
    </div>

    <template #footer>
      <div style="display: flex; justify-content: space-between; width: 100%; gap: 8px">
        <Button v-if="step > 1" label="پچھلا" icon="pi pi-arrow-right" severity="secondary" outlined @click="step--" />
        <span v-else></span>
        <Button v-if="step < 3" label="اگلا" icon="pi pi-arrow-left" iconPos="right" severity="warn" @click="step++" />
        <Button v-else label="آبِ حیات شروع کریں" icon="pi pi-check" severity="success" @click="finishOnboarding" />
      </div>
    </template>
  </Dialog>
</template>
