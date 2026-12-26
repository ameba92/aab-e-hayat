<script setup>
import { computed, ref } from 'vue'
import Button from 'primevue/button'
import ProgressBar from 'primevue/progressbar'
import Tag from 'primevue/tag'
import { getHijriDate, loadHijriOffset } from '../utils/hijriCalendar'

const props = defineProps({
  stats: { type: Object, required: true }
})

const emit = defineEmits(['notify'])
const sharingCert = ref(false)

const MILESTONES = [
  { target: 10, title_ur: 'پہلا قدم', icon: '🌱' },
  { target: 25, title_ur: 'استقامت', icon: '🌿' },
  { target: 50, title_ur: 'نصف سفر', icon: '🌙' },
  { target: 75, title_ur: 'قربِ قرآن', icon: '✨' },
  { target: 100, title_ur: 'مکمل آبِ حیات', icon: '🏆' }
]

const scoreCount = computed(() =>
  Math.max(Number(props.stats.practiced_count || 0), Number(props.stats.read_count || 0))
)
const challengePct = computed(() => Math.min(100, Math.round((scoreCount.value / 100) * 100)))

const currentRank = computed(() => {
  let unlocked = { target: 1, title_ur: 'آغازِ سفر', icon: '📖' }
  for (const m of MILESTONES) {
    if (scoreCount.value >= m.target) unlocked = m
  }
  return unlocked
})

async function shareMilestoneCertificate() {
  if (sharingCert.value) return
  sharingCert.value = true
  try {
    const canvas = document.createElement('canvas')
    canvas.width = 1080
    canvas.height = 1080
    const ctx = canvas.getContext('2d')

    const grad = ctx.createLinearGradient(0, 0, 1080, 1080)
    grad.addColorStop(0, '#031a15')
    grad.addColorStop(0.5, '#073429')
    grad.addColorStop(1, '#02120f')
    ctx.fillStyle = grad
    ctx.fillRect(0, 0, 1080, 1080)

    // Gold decorative border
    ctx.strokeStyle = 'rgba(243, 215, 125, 0.72)'
    ctx.lineWidth = 6
    ctx.strokeRect(42, 42, 996, 996)
    ctx.strokeStyle = 'rgba(16, 185, 129, 0.45)'
    ctx.lineWidth = 2
    ctx.strokeRect(60, 60, 960, 960)

    const hijri = getHijriDate(new Date(), loadHijriOffset())

    ctx.textAlign = 'center'
    ctx.direction = 'rtl'
    ctx.fillStyle = '#f3d77d'
    ctx.font = '700 44px "Noto Nastaliq Urdu", serif'
    ctx.fillText('بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ', 540, 150)

    ctx.fillStyle = '#6ee7b7'
    ctx.font = '700 46px "Noto Nastaliq Urdu", serif'
    ctx.fillText('100 دن کا قرآنی چیلنج — اعزازی کارڈ', 540, 260)

    ctx.font = '96px serif'
    ctx.fillText(currentRank.value.icon, 540, 405)

    ctx.fillStyle = '#ffffff'
    ctx.font = '700 72px "Noto Nastaliq Urdu", serif'
    ctx.fillText(currentRank.value.title_ur, 540, 520)

    ctx.fillStyle = '#f3d77d'
    ctx.font = '700 58px sans-serif'
    ctx.fillText(`${scoreCount.value} / 100`, 540, 635)

    ctx.fillStyle = '#d1fae5'
    ctx.font = '600 34px "Noto Nastaliq Urdu", serif'
    ctx.fillText(
      `مطالعہ: ${props.stats.read_count || 0}  •  عمل: ${props.stats.practiced_count || 0}  •  پسندیدہ: ${props.stats.favorites_count || 0}`,
      540,
      740
    )

    ctx.fillStyle = 'rgba(243, 215, 125, 0.88)'
    ctx.font = '600 30px "Noto Nastaliq Urdu", serif'
    ctx.fillText(hijri.formattedUr, 540, 840)

    // Bottom-left watermark
    ctx.textAlign = 'left'
    ctx.direction = 'ltr'
    ctx.fillStyle = 'rgba(243, 215, 125, 0.85)'
    ctx.font = '700 30px sans-serif'
    ctx.fillText('Aab-e-Hayat', 88, 992)

    ctx.textAlign = 'right'
    ctx.direction = 'rtl'
    ctx.fillStyle = '#9bc0b4'
    ctx.font = '600 28px "Noto Nastaliq Urdu", serif'
    ctx.fillText('آبِ حیات — احکامِ قرآن', 992, 992)

    const dataUrl = canvas.toDataURL('image/png')
    const shareText = `الحمدللہ! میں نے آبِ حیات 100 دن کے قرآنی چیلنج میں ${scoreCount.value}/100 احکامِ قرآن کا سنگِ میل (${currentRank.value.title_ur}) حاصل کر لیا۔\n${hijri.formattedUr}\nhttps://ameba92.github.io/aab-e-hayat/`

    if (typeof window.AabEHayatNative?.sharePoster === 'function') {
      const base64 = dataUrl.split(',')[1]
      window.AabEHayatNative.sharePoster(base64, shareText, '', 'aab_e_hayat_milestone.png')
    } else {
      const link = document.createElement('a')
      link.href = dataUrl
      link.download = 'aab-e-hayat-milestone.png'
      link.click()
      emit('notify', {
        severity: 'success',
        summary: 'اعزازی پوسٹر محفوظ ہو گیا',
        detail: 'اب آپ اسے WhatsApp Status پر شیئر کر سکتے ہیں۔'
      })
    }
  } finally {
    sharingCert.value = false
  }
}
</script>

<template>
  <div class="sanctuary-panel panel-section">
    <div class="section-heading">
      <h3 class="section-title">
        <i class="pi pi-trophy" style="color: var(--gold-soft)"></i>
        100 دن کا قرآنی چیلنج ({{ scoreCount }}/100)
      </h3>
      <Tag :value="`${currentRank.icon} ${currentRank.title_ur}`" severity="warn" rounded />
    </div>

    <div style="margin-bottom: 12px">
      <ProgressBar :value="challengePct" :showValue="false" style="height: 8px" />
    </div>

    <div class="milestone-row">
      <div
        v-for="m in MILESTONES"
        :key="m.target"
        class="milestone-chip"
        :class="{ unlocked: scoreCount >= m.target }"
      >
        <span class="milestone-ico">{{ m.icon }}</span>
        <strong>{{ m.target }}</strong>
        <span>{{ m.title_ur }}</span>
      </div>
    </div>

    <div style="margin-top: 12px; display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px">
      <span style="font-size: 0.78rem; color: var(--text-muted)">
        روزانہ کم از کم ایک قرآنی حکم پڑھیں اور اس پر عمل کریں
      </span>
      <Button
        :label="sharingCert ? 'تیار ہو رہا ہے...' : 'اعزازی پوسٹر شیئر کریں'"
        icon="pi pi-share-alt"
        size="small"
        severity="warn"
        outlined
        :loading="sharingCert"
        @click="shareMilestoneCertificate"
      />
    </div>
  </div>
</template>
