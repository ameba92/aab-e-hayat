<script setup>
import { computed, ref } from 'vue'
import Button from 'primevue/button'
import InputText from 'primevue/inputtext'
import InputNumber from 'primevue/inputnumber'
import Select from 'primevue/select'
import Tag from 'primevue/tag'

const emit = defineEmits(['notify'])

// ---------- 1. PERSONAL DUA JOURNAL ----------
const DUA_JOURNAL_KEY = 'aab_e_hayat_personal_duas_v1'
const DUA_TAGS = ['تہجد', 'افطار', 'جمعہ', 'والدین', 'رزق', 'شفا', 'عمومی']

function loadPersonalDuas() {
  try {
    const raw = localStorage.getItem(DUA_JOURNAL_KEY)
    if (raw) return JSON.parse(raw)
  } catch {
    // ignore
  }
  return [
    {
      id: 'sample-1',
      text: 'یا اللہ! میرے والدین کو صحت، لمبی عمر اور عافیت عطا فرما۔',
      tag: 'والدین',
      prayed: false
    }
  ]
}
const personalDuas = ref(loadPersonalDuas())
const newDuaText = ref('')
const newDuaTag = ref('تہجد')
const activeTagFilter = ref('سب')

function savePersonalDuas() {
  try {
    localStorage.setItem(DUA_JOURNAL_KEY, JSON.stringify(personalDuas.value))
  } catch {
    // ignore
  }
}

function addPersonalDua() {
  const txt = newDuaText.value.trim()
  if (!txt) return
  personalDuas.value = [
    { id: `dua_${Date.now()}`, text: txt, tag: newDuaTag.value, prayed: false },
    ...personalDuas.value
  ]
  newDuaText.value = ''
  savePersonalDuas()
  emit('notify', { severity: 'success', summary: 'ذاتی دعا محفوظ ہو گئی', detail: 'یہ صرف آپ کے موبائل میں محفوظ ہے۔' })
}

function toggleDuaPrayed(id) {
  personalDuas.value = personalDuas.value.map((d) =>
    d.id === id ? { ...d, prayed: !d.prayed } : d
  )
  navigator.vibrate?.(12)
  savePersonalDuas()
}

function removePersonalDua(id) {
  personalDuas.value = personalDuas.value.filter((d) => d.id !== id)
  savePersonalDuas()
}

const filteredPersonalDuas = computed(() =>
  activeTagFilter.value === 'سب'
    ? personalDuas.value
    : personalDuas.value.filter((d) => d.tag === activeTagFilter.value)
)

// ---------- 2. PRIVATE OFFLINE ZAKAT CALCULATOR ----------
const currency = ref('PKR')
const currencyOptions = [
  { label: 'پاکستانی روپیہ (PKR)', value: 'PKR' },
  { label: 'امریکی ڈالر (USD)', value: 'USD' },
  { label: 'سعودی ریال (SAR)', value: 'SAR' },
  { label: 'برطانوی پاؤنڈ (GBP)', value: 'GBP' }
]
const goldUnit = ref('tola')
const goldUnitOptions = [
  { label: 'تولہ (11.664g)', value: 'tola' },
  { label: 'گرام (g)', value: 'gram' }
]

const cashAndBank = ref(0)
const goldQty = ref(0)
const goldRatePerUnit = ref(280000)
const silverQty = ref(0)
const silverRatePerUnit = ref(3400)
const businessAssets = ref(0)
const debts = ref(0)

const totalGoldValue = computed(() => (Number(goldQty.value) || 0) * (Number(goldRatePerUnit.value) || 0))
const totalSilverValue = computed(() => (Number(silverQty.value) || 0) * (Number(silverRatePerUnit.value) || 0))

const netZakatableWealth = computed(() => {
  const gross =
    (Number(cashAndBank.value) || 0) +
    totalGoldValue.value +
    totalSilverValue.value +
    (Number(businessAssets.value) || 0)
  return Math.max(0, gross - (Number(debts.value) || 0))
})

// Standard Silver Nisab: 52.5 tola = 612.36 grams
const silverNisabValue = computed(() => {
  const rate = Number(silverRatePerUnit.value) || 0
  return goldUnit.value === 'tola' ? 52.5 * rate : 612.36 * rate
})

const isZakatDue = computed(
  () => netZakatableWealth.value > 0 && netZakatableWealth.value >= silverNisabValue.value
)

const zakatAmount = computed(() => (isZakatDue.value ? Math.round(netZakatableWealth.value * 0.025) : 0))

function fmtMoney(n) {
  return `${Math.round(Number(n) || 0).toLocaleString()} ${currency.value}`
}
</script>

<template>
  <div class="dashboard-grid">
    <!-- PERSONAL DUA JOURNAL -->
    <div class="sanctuary-panel panel-section">
      <div class="section-heading">
        <h3 class="section-title">
          <i class="pi pi-book" style="color: var(--gold-soft)"></i>
          میری ذاتی دعائیں ({{ personalDuas.length }})
        </h3>
        <Tag value="100% پرائیویٹ" severity="success" rounded />
      </div>

      <p style="margin: 0 0 10px; font-size: 0.8rem; color: var(--text-muted)">
        تہجد، افطار اور جمعہ کی قبولیت کی گھڑیوں میں مانگنے کے لیے اپنی خاص دعائیں یہاں محفوظ کریں۔
      </p>

      <div style="display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 10px">
        <InputText
          v-model="newDuaText"
          placeholder="اپنی ذاتی دعا لکھیں..."
          size="small"
          style="flex: 1; min-width: 180px"
          @keyup.enter="addPersonalDua"
        />
        <Select v-model="newDuaTag" :options="DUA_TAGS" size="small" style="min-width: 110px" />
        <Button label="شامل کریں" icon="pi pi-plus" size="small" severity="warn" @click="addPersonalDua" />
      </div>

      <div style="display: flex; gap: 6px; flex-wrap: wrap; margin-bottom: 12px">
        <Button
          v-for="t in ['سب', ...DUA_TAGS]"
          :key="t"
          :label="t"
          size="small"
          :severity="activeTagFilter === t ? 'warn' : 'secondary'"
          :outlined="activeTagFilter !== t"
          @click="activeTagFilter = t"
        />
      </div>

      <div v-if="filteredPersonalDuas.length > 0" style="display: flex; flex-direction: column; gap: 8px">
        <div
          v-for="d in filteredPersonalDuas"
          :key="d.id"
          class="prayer-time-card"
          :style="{
            borderColor: d.prayed ? 'rgba(52, 211, 153, 0.65)' : 'rgba(255,255,255,0.12)'
          }"
        >
          <div style="display: flex; align-items: flex-start; gap: 10px; flex: 1">
            <button
              type="button"
              class="asma-mini-btn"
              style="margin-top: 2px; flex-shrink: 0"
              :aria-label="d.prayed ? 'مانگی جا چکی' : 'نشان لگائیں'"
              @click="toggleDuaPrayed(d.id)"
            >
              <i :class="d.prayed ? 'pi pi-check' : 'pi pi-circle'"></i>
            </button>
            <div>
              <div class="worship-urdu-text" :style="{ textDecoration: d.prayed ? 'line-through' : 'none', opacity: d.prayed ? 0.72 : 1 }">
                {{ d.text }}
              </div>
              <Tag :value="d.tag" severity="info" rounded style="margin-top: 4px; font-size: 0.7rem" />
            </div>
          </div>
          <Button icon="pi pi-trash" size="small" severity="danger" text rounded aria-label="حذف کریں" @click="removePersonalDua(d.id)" />
        </div>
      </div>
      <p v-else style="margin: 0; font-size: 0.84rem; color: var(--text-muted)">اس زمرے میں ابھی کوئی ذاتی دعا موجود نہیں۔</p>
    </div>

    <!-- PRIVATE OFFLINE ZAKAT CALCULATOR -->
    <div class="sanctuary-panel panel-section">
      <div class="section-heading">
        <h3 class="section-title">
          <i class="pi pi-calculator" style="color: var(--gold-soft)"></i>
          زکوٰۃ کیلکولیٹر (آف لائن • 2.5%)
        </h3>
        <Tag :value="isZakatDue ? 'زکوٰۃ واجب ہے' : 'نصاب سے کم'" :severity="isZakatDue ? 'warn' : 'secondary'" rounded />
      </div>

      <div class="namaz-settings-grid" style="margin-bottom: 12px">
        <div class="setting-field">
          <label>کرنسی</label>
          <Select v-model="currency" :options="currencyOptions" optionLabel="label" optionValue="value" style="width: 100%" />
        </div>
        <div class="setting-field">
          <label>سونا / چاندی کی اکائی</label>
          <Select v-model="goldUnit" :options="goldUnitOptions" optionLabel="label" optionValue="value" style="width: 100%" />
        </div>
        <div class="setting-field">
          <label>نقدی اور بینک بیلنس</label>
          <InputNumber v-model="cashAndBank" :min="0" fluid />
        </div>
        <div class="setting-field">
          <label>تجارتی سامان / بچت</label>
          <InputNumber v-model="businessAssets" :min="0" fluid />
        </div>
        <div class="setting-field">
          <label>سونا ({{ goldUnit === 'tola' ? 'تولہ' : 'گرام' }})</label>
          <InputNumber v-model="goldQty" :min="0" :maxFractionDigits="2" fluid />
        </div>
        <div class="setting-field">
          <label>فی {{ goldUnit === 'tola' ? 'تولہ' : 'گرام' }} سونے کا ریٹ</label>
          <InputNumber v-model="goldRatePerUnit" :min="0" fluid />
        </div>
        <div class="setting-field">
          <label>چاندی ({{ goldUnit === 'tola' ? 'تولہ' : 'گرام' }})</label>
          <InputNumber v-model="silverQty" :min="0" :maxFractionDigits="2" fluid />
        </div>
        <div class="setting-field">
          <label>فی {{ goldUnit === 'tola' ? 'تولہ' : 'گرام' }} چاندی کا ریٹ</label>
          <InputNumber v-model="silverRatePerUnit" :min="0" fluid />
        </div>
        <div class="setting-field">
          <label>واجب الادا قرض (منہا کریں)</label>
          <InputNumber v-model="debts" :min="0" fluid />
        </div>
      </div>

      <div class="ramadan-hero" style="padding: 14px; text-align: center">
        <div style="font-size: 0.82rem; color: var(--text-muted)">قابلِ زکوٰۃ کل مالیت: {{ fmtMoney(netZakatableWealth) }}</div>
        <div style="font-size: 0.76rem; color: var(--text-muted); margin-bottom: 6px">
          نصاب (52.5 تولہ چاندی): {{ fmtMoney(silverNisabValue) }}
        </div>
        <div style="font-size: 1.5rem; font-weight: 700; color: var(--gold-soft)">
          واجب الادا زکوٰۃ: {{ fmtMoney(zakatAmount) }}
        </div>
      </div>
    </div>
  </div>
</template>
