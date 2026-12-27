<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import Dialog from 'primevue/dialog'
import Button from 'primevue/button'
import SelectButton from 'primevue/selectbutton'
import Tag from 'primevue/tag'
import { getHijriDate, loadHijriOffset } from '../utils/hijriCalendar'

const props = defineProps({
  visible: { type: Boolean, default: false },
  commandment: { type: Object, default: null },
  bgUrl: { type: String, required: true },
  showArabic: { type: Boolean, default: true },
  showEnglish: { type: Boolean, default: false }
})

const emit = defineEmits(['update:visible', 'notify'])

const format = ref('story') // 'story' (1080x1920) | 'square' (1080x1080)
const formatOptions = [
  { label: 'اسٹوری (9:16)', value: 'story' },
  { label: 'پوسٹ (1:1)', value: 'square' }
]
const shareLang = ref('ur') // 'ur' | 'en' | 'both'
const shareLangOptions = [
  { label: 'اردو', value: 'ur' },
  { label: 'EN', value: 'en' },
  { label: 'اردو + EN', value: 'both' }
]
const previewUrl = ref('')
const renderedBlob = ref(null)
const renderedDataUrl = ref('')

watch(
  () => props.visible,
  (v) => {
    if (v && props.showEnglish && shareLang.value === 'ur') {
      shareLang.value = 'both'
    }
  }
)

const hijriStr = computed(() => getHijriDate(new Date(), loadHijriOffset()).formattedUr)

// Includes Arabic Ayah + selected Urdu/English Commandment + Hijri Date + Reference + App Watermark
const shareText = computed(() => {
  if (!props.commandment) return ''
  const lines = [
    `✨ آبِ حیات (Aab-e-Hayat) — حکم #${props.commandment.id} • ${hijriStr.value}`
  ]
  if (props.commandment.arabic_ayah) {
    lines.push(`\n﴿ ${props.commandment.arabic_ayah} ﴾`)
  }
  if (shareLang.value === 'ur' || shareLang.value === 'both') {
    lines.push(`\n"${props.commandment.text_ur}"`)
  }
  if ((shareLang.value === 'en' || shareLang.value === 'both') && props.commandment.text_en) {
    lines.push(`\n"${props.commandment.text_en}"`)
  }
  const refLine =
    shareLang.value === 'en' && props.commandment.reference_en
      ? `📖 Reference: ${props.commandment.reference_en}`
      : `📖 حوالہ: ${props.commandment.reference_ur}`
  lines.push(`\n${refLine}`)
  lines.push(`\n— Aab-e-Hayat | آبِ حیات • https://ameba92.github.io/aab-e-hayat/`)
  return lines.join('')
})

function loadImage(src) {
  return new Promise((resolve, reject) => {
    const img = new Image()
    img.crossOrigin = 'anonymous'
    img.onload = () => resolve(img)
    img.onerror = reject
    img.src = src
  })
}

function wrapText(ctx, text, maxWidth) {
  const words = text.split(/\s+/)
  const lines = []
  let current = ''
  for (const w of words) {
    const test = current ? `${current} ${w}` : w
    if (ctx.measureText(test).width > maxWidth && current) {
      lines.push(current)
      current = w
    } else {
      current = test
    }
  }
  if (current) lines.push(current)
  return lines
}

async function renderPoster() {
  if (!props.commandment || !props.visible) return
  try {
    await document.fonts?.ready
    const isStory = format.value === 'story'
    const W = 1080
    const H = isStory ? 1920 : 1080
    const canvas = document.createElement('canvas')
    canvas.width = W
    canvas.height = H
    const ctx = canvas.getContext('2d')

    // 1. Unique Commandment Background Artwork
    ctx.fillStyle = '#04120f'
    ctx.fillRect(0, 0, W, H)
    try {
      const bg = await loadImage(props.bgUrl)
      const scale = Math.max(W / bg.width, H / bg.height)
      const dw = bg.width * scale
      const dh = bg.height * scale
      ctx.drawImage(bg, (W - dw) / 2, (H - dh) / 2, dw, dh)
    } catch {
      // solid deep emerald fallback
    }

    // 2. Luxury radial vignette for ultra-crisp calligraphy contrast
    const grad = ctx.createRadialGradient(W / 2, H / 2, W * 0.08, W / 2, H / 2, H * 0.72)
    grad.addColorStop(0, 'rgba(5, 22, 18, 0.56)')
    grad.addColorStop(1, 'rgba(3, 12, 10, 0.86)')
    ctx.fillStyle = grad
    ctx.fillRect(0, 0, W, H)

    // 3. Double antique gold frame
    const pad = 52
    ctx.strokeStyle = 'rgba(243, 215, 125, 0.68)'
    ctx.lineWidth = 3
    ctx.strokeRect(pad, pad, W - pad * 2, H - pad * 2)
    ctx.strokeStyle = 'rgba(243, 215, 125, 0.26)'
    ctx.lineWidth = 1.5
    ctx.strokeRect(pad + 18, pad + 18, W - (pad + 18) * 2, H - (pad + 18) * 2)

    ctx.textAlign = 'center'
    ctx.textBaseline = 'middle'
    ctx.direction = 'rtl'

    // 4. Header Number + Hijri Date Stamp + Bismillah
    const topY = isStory ? 182 : 124
    ctx.fillStyle = '#f3d77d'
    ctx.font = '700 34px "Noto Naskh Arabic", serif'
    ctx.fillText(`حکم نمبر ${props.commandment.id}  •  ${props.commandment.category_ur}`, W / 2, topY)

    ctx.fillStyle = '#6ee7b7'
    ctx.font = '600 26px "Noto Naskh Arabic", serif'
    ctx.fillText(hijriStr.value, W / 2, topY + (isStory ? 54 : 42))

    ctx.fillStyle = 'rgba(243, 215, 125, 0.86)'
    ctx.font = '400 42px "Amiri", serif'
    ctx.fillText('بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ', W / 2, topY + (isStory ? 132 : 94))

    // 5. Arabic Quranic Ayah (always rendered on shared poster)
    const isBoth = shareLang.value === 'both' && !!props.commandment.text_en
    const isEnOnly = shareLang.value === 'en' && !!props.commandment.text_en
    let cursorY = isStory ? (isBoth ? 540 : 620) : (isBoth ? 320 : 370)
    if (props.commandment.arabic_ayah) {
      ctx.fillStyle = '#f3d77d'
      ctx.font = `700 ${isStory ? (isBoth ? 44 : 50) : (isBoth ? 34 : 40)}px "Amiri", serif`
      const arLines = wrapText(ctx, `﴿ ${props.commandment.arabic_ayah} ﴾`, W - 200)
      for (const line of arLines) {
        ctx.fillText(line, W / 2, cursorY)
        cursorY += isStory ? (isBoth ? 70 : 82) : (isBoth ? 50 : 62)
      }
      cursorY += isStory ? (isBoth ? 42 : 56) : (isBoth ? 24 : 36)
    }

    // 6. Main Urdu and/or English Commandment
    ctx.shadowColor = 'rgba(0, 0, 0, 0.6)'
    ctx.shadowBlur = 18
    if (!isEnOnly) {
      ctx.direction = 'rtl'
      ctx.fillStyle = '#fcfaf2'
      ctx.font = `600 ${isStory ? (isBoth ? 52 : 60) : (isBoth ? 40 : 48)}px "Noto Nastaliq Urdu", "Noto Naskh Arabic", serif`
      const urLines = wrapText(ctx, props.commandment.text_ur, W - 210)
      const lineStep = isStory ? (isBoth ? 106 : 128) : (isBoth ? 78 : 98)
      for (const line of urLines) {
        ctx.fillText(line, W / 2, cursorY)
        cursorY += lineStep
      }
    }

    if ((isEnOnly || isBoth) && props.commandment.text_en) {
      if (isBoth) cursorY += isStory ? 24 : 14
      ctx.direction = 'ltr'
      ctx.fillStyle = isEnOnly ? '#fcfaf2' : '#a7f3d0'
      ctx.font = `700 ${isStory ? (isEnOnly ? 52 : 38) : (isEnOnly ? 42 : 30)}px "Plus Jakarta Sans", "Inter", sans-serif`
      const enLines = wrapText(ctx, props.commandment.text_en, W - 200)
      const enStep = isStory ? (isEnOnly ? 72 : 54) : (isEnOnly ? 58 : 42)
      for (const line of enLines) {
        ctx.fillText(line, W / 2, cursorY)
        cursorY += enStep
      }
    }
    ctx.shadowBlur = 0

    // 7. Golden Reference Pill (Always single reference — no duplicate!)
    const refText =
      isEnOnly && props.commandment.reference_en
        ? props.commandment.reference_en
        : props.commandment.reference_ur
    ctx.direction = isEnOnly ? 'ltr' : 'rtl'
    const refY = Math.min(H - (isStory ? 290 : 195), cursorY + (isStory ? 56 : 34))
    ctx.font = `600 ${isStory ? 34 : 28}px "Noto Naskh Arabic", "Plus Jakarta Sans", serif`
    const refW = Math.min(W - 150, ctx.measureText(refText).width + 88)
    const refH = isStory ? 72 : 60
    ctx.fillStyle = 'rgba(217, 180, 74, 0.22)'
    ctx.strokeStyle = 'rgba(243, 215, 125, 0.68)'
    ctx.lineWidth = 2
    ctx.beginPath()
    ctx.roundRect((W - refW) / 2, refY - refH / 2, refW, refH, 38)
    ctx.fill()
    ctx.stroke()

    ctx.fillStyle = '#f3d77d'
    ctx.fillText(refText, W / 2, refY + 2)

    // 8. BOTTOM-LEFT App Watermark (Explicit user requirement)
    const wmX = pad + 42
    const wmY = H - pad - 54
    ctx.save()
    ctx.direction = 'ltr'
    ctx.textAlign = 'left'
    ctx.textBaseline = 'middle'

    // Subtle frosted badge behind bottom-left watermark
    ctx.fillStyle = 'rgba(5, 22, 18, 0.72)'
    ctx.strokeStyle = 'rgba(243, 215, 125, 0.48)'
    ctx.lineWidth = 1.5
    ctx.beginPath()
    ctx.roundRect(wmX - 16, wmY - 34, 440, 68, 16)
    ctx.fill()
    ctx.stroke()

    // Draw app icon thumbnail on left of watermark if available
    let textStartX = wmX
    try {
      const iconImg = await loadImage('/app-icon.png')
      ctx.drawImage(iconImg, wmX - 4, wmY - 22, 44, 44)
      textStartX = wmX + 54
    } catch {
      // skip icon if unavailable
    }

    ctx.fillStyle = '#f3d77d'
    ctx.font = '700 26px "Plus Jakarta Sans", sans-serif'
    ctx.fillText('Aab-e-Hayat', textStartX, wmY - 10)

    ctx.fillStyle = 'rgba(247, 244, 235, 0.88)'
    ctx.font = '600 20px "Noto Naskh Arabic", sans-serif'
    ctx.fillText('آبِ حیات • احکامِ قرآن 100', textStartX, wmY + 15)
    ctx.restore()

    renderedDataUrl.value = canvas.toDataURL('image/png', 0.95)
    const blob = await new Promise((resolve) => canvas.toBlob(resolve, 'image/png', 0.95))
    renderedBlob.value = blob
    if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
    previewUrl.value = URL.createObjectURL(blob)
  } catch (err) {
    emit('notify', { severity: 'error', summary: 'پوسٹر تیار کرنے میں خرابی', detail: String(err) })
  }
}

watch(
  () => [props.visible, props.commandment?.id, format.value, shareLang.value, props.bgUrl],
  () => {
    if (props.visible) nextTick(() => renderPoster())
  }
)

function downloadPoster() {
  if (!previewUrl.value || !props.commandment) return
  const a = document.createElement('a')
  a.href = previewUrl.value
  a.download = `Aab-e-Hayat-Hukm-${props.commandment.id}-${format.value}.png`
  document.body.appendChild(a)
  a.click()
  a.remove()
  emit('notify', { severity: 'success', summary: 'پوسٹر محفوظ ہو گیا', detail: 'گیلری / ڈاؤن لوڈز میں محفوظ کر دیا گیا' })
}

// Primary unified share: shares BOTH Poster Image + Urdu & Arabic text!
async function sharePosterWithPlatform(targetPackage = '', fallbackWebUrl = '') {
  if (!props.commandment) return
  const base64 = renderedDataUrl.value.split(',')[1] || ''

  // 1. Android Native Bridge (Shares PNG Poster + Urdu & Arabic caption natively to WhatsApp/IG/FB/Telegram/X!)
  if (typeof window !== 'undefined' && typeof window.AabEHayatNative?.sharePoster === 'function' && base64) {
    try {
      window.AabEHayatNative.sharePoster(
        base64,
        shareText.value,
        targetPackage,
        `Aab-e-Hayat-Hukm-${props.commandment.id}.png`
      )
      return
    } catch {
      // fall through
    }
  }

  // 2. Web Share API Level 2 (supports files + text on mobile Chrome/Edge/Safari)
  if (renderedBlob.value) {
    const file = new File(
      [renderedBlob.value],
      `Aab-e-Hayat-Hukm-${props.commandment.id}.png`,
      { type: 'image/png' }
    )
    if (navigator.canShare && navigator.canShare({ files: [file] })) {
      try {
        await navigator.share({
          title: `Aab-e-Hayat — حکم نمبر ${props.commandment.id}`,
          text: shareText.value,
          files: [file]
        })
        return
      } catch (e) {
        if (e?.name === 'AbortError') return
      }
    }
  }

  // 3. Desktop Web fallback: download poster + open platform share / copy Urdu+Arabic text
  downloadPoster()
  try {
    await navigator.clipboard.writeText(shareText.value)
  } catch {
    // ignore
  }
  if (fallbackWebUrl) {
    window.open(fallbackWebUrl, '_blank', 'noopener')
  }
  emit('notify', {
    severity: 'info',
    summary: 'پوسٹر محفوظ اور اردو/عربی متن کاپی ہو گیا',
    detail: 'تصویر اٹیچ کریں اور اردو/عربی پیغام پیسٹ کریں۔'
  })
}

function shareNativeChooser() {
  sharePosterWithPlatform('')
}
function shareWhatsApp() {
  sharePosterWithPlatform('com.whatsapp', `https://wa.me/?text=${encodeURIComponent(shareText.value)}`)
}
function shareInstagram() {
  sharePosterWithPlatform('com.instagram.android')
}
function shareFacebook() {
  sharePosterWithPlatform(
    'com.facebook.katana',
    `https://www.facebook.com/sharer/sharer.php?quote=${encodeURIComponent(shareText.value)}&u=${encodeURIComponent('https://quran.com')}`
  )
}
function shareTelegram() {
  sharePosterWithPlatform(
    'org.telegram.messenger',
    `https://t.me/share/url?url=${encodeURIComponent('https://quran.com')}&text=${encodeURIComponent(shareText.value)}`
  )
}
function shareX() {
  sharePosterWithPlatform(
    'com.twitter.android',
    `https://twitter.com/intent/tweet?text=${encodeURIComponent(shareText.value)}`
  )
}

async function copyFormatted() {
  try {
    await navigator.clipboard.writeText(shareText.value)
    emit('notify', { severity: 'success', summary: 'اردو اور عربی متن کاپی ہو گیا', detail: props.commandment?.reference_ur })
  } catch {
    emit('notify', { severity: 'warn', summary: 'کاپی دستیاب نہیں', detail: props.commandment?.reference_ur })
  }
}
</script>

<template>
  <Dialog
    :visible="visible"
    modal
    :style="{ width: 'min(94vw, 540px)' }"
    header="شیئر اسٹوڈیو — Aab-e-Hayat"
    @update:visible="(v) => emit('update:visible', v)"
  >
    <div v-if="commandment" class="share-studio-body">
      <div style="display: flex; align-items: center; justify-content: space-between; gap: 8px; flex-wrap: wrap">
        <SelectButton
          v-model="shareLang"
          :options="shareLangOptions"
          optionLabel="label"
          optionValue="value"
          size="small"
          :allowEmpty="false"
        />
        <SelectButton
          v-model="format"
          :options="formatOptions"
          optionLabel="label"
          optionValue="value"
          size="small"
          :allowEmpty="false"
        />
      </div>

      <!-- Live Poster Preview (with bottom-left Aab-e-Hayat watermark) -->
      <div class="poster-preview-frame">
        <img
          v-if="previewUrl"
          :src="previewUrl"
          :alt="commandment.text_ur"
          class="poster-preview-img"
          :class="{ square: format === 'square' }"
        />
        <div v-else style="padding: 40px; color: var(--text-muted)">پوسٹر تیار ہو رہا ہے...</div>
      </div>

      <!-- Primary Native Share (Poster Image + Urdu & Arabic Text together!) -->
      <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 10px">
        <Button
          label="پوسٹر + متن شیئر کریں"
          icon="pi pi-share-alt"
          @click="shareNativeChooser"
        />
        <Button
          label="پوسٹر محفوظ کریں"
          icon="pi pi-download"
          severity="secondary"
          outlined
          @click="downloadPoster"
        />
      </div>

      <!-- Social Platforms Grid (Each shares Poster + Urdu & Arabic Text!) -->
      <div class="social-grid">
        <button type="button" class="social-btn wa" @click="shareWhatsApp">
          <i class="pi pi-whatsapp"></i>
          <span>WhatsApp</span>
        </button>
        <button type="button" class="social-btn ig" @click="shareInstagram">
          <i class="pi pi-instagram"></i>
          <span>Instagram</span>
        </button>
        <button type="button" class="social-btn fb" @click="shareFacebook">
          <i class="pi pi-facebook"></i>
          <span>Facebook</span>
        </button>
        <button type="button" class="social-btn tg" @click="shareTelegram">
          <i class="pi pi-send"></i>
          <span>Telegram</span>
        </button>
        <button type="button" class="social-btn tw" @click="shareX">
          <i class="pi pi-twitter"></i>
          <span>X / Twitter</span>
        </button>
        <button type="button" class="social-btn cp" @click="copyFormatted">
          <i class="pi pi-copy"></i>
          <span>متن کاپی</span>
        </button>
      </div>
    </div>
  </Dialog>
</template>
