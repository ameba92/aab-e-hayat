<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import Button from 'primevue/button'
import Tag from 'primevue/tag'
import ProgressBar from 'primevue/progressbar'
import Select from 'primevue/select'
import Dialog from 'primevue/dialog'
import Textarea from 'primevue/textarea'

const props = defineProps({
  deck: { type: Array, required: true },
  currentId: { type: Number, required: true },
  deckTitle: { type: String, default: 'احکامِ قرآن 100' },
  isFiltered: { type: Boolean, default: false },
  showArabic: { type: Boolean, default: false },
  showEnglish: { type: Boolean, default: false },
  fontScale: { type: Number, default: 1.0 }
})

const emit = defineEmits([
  'update:currentId',
  'toggle-favorite',
  'toggle-practiced',
  'toggle-arabic',
  'toggle-english',
  'cycle-font-scale',
  'save-note',
  'open-share',
  'clear-filter',
  'copy-commandment',
  'mark-read'
])

const dragX = ref(0)
const isDragging = ref(false)
const pointerStartX = ref(0)
const pointerStartY = ref(0)
const isHorizontalLock = ref(null)
const flyOutX = ref(0)
const flyOpacity = ref(1)

const noteDialogVisible = ref(false)
const noteDraft = ref('')
const jumpDialogVisible = ref(false)
const khushuMode = ref(false)
const autoPlayActive = ref(false)
const isSpeaking = ref(false)
let speakTimer = null

function stopAudioRecitation(stopAuto = true) {
  isSpeaking.value = false
  if (stopAuto) autoPlayActive.value = false
  if (speakTimer) {
    clearTimeout(speakTimer)
    speakTimer = null
  }
  try {
    window.AabEHayatNative?.stopSpeaking?.()
    window.speechSynthesis?.cancel?.()
  } catch {
    // ignore
  }
}

function advanceAutoPlayIfActive() {
  if (!autoPlayActive.value) return
  if (currentIndex.value < props.deck.length - 1) {
    goNext()
    speakTimer = setTimeout(() => {
      if (autoPlayActive.value) startCurrentAudio(true)
    }, 650)
  } else {
    autoPlayActive.value = false
    isSpeaking.value = false
  }
}

function startCurrentAudio(isFromAuto = false) {
  if (!currentItem.value) return
  const item = currentItem.value
  const urduSpoken = `${item.text_ur} حوالہ: ${item.reference_ur}`
  isSpeaking.value = true

  if (typeof window.AabEHayatNative?.speakCommandment === 'function') {
    const started = window.AabEHayatNative.speakCommandment(
      item.arabic_ayah || '',
      urduSpoken,
      !!props.showArabic
    )
    if (started) {
      const estMs = Math.max(5500, Math.min(12000, urduSpoken.length * 105))
      speakTimer = setTimeout(() => {
        isSpeaking.value = false
        if (isFromAuto || autoPlayActive.value) advanceAutoPlayIfActive()
      }, estMs)
      return
    }
  }

  if (typeof window.speechSynthesis !== 'undefined') {
    try {
      window.speechSynthesis.cancel()
      if (props.showArabic && item.arabic_ayah) {
        const uAr = new SpeechSynthesisUtterance(item.arabic_ayah)
        uAr.lang = 'ar-SA'
        uAr.rate = 0.88
        window.speechSynthesis.speak(uAr)
      }
      const uUr = new SpeechSynthesisUtterance(urduSpoken)
      uUr.lang = 'ur-PK'
      uUr.rate = 0.92
      uUr.onend = () => {
        isSpeaking.value = false
        if (isFromAuto || autoPlayActive.value) advanceAutoPlayIfActive()
      }
      uUr.onerror = () => {
        isSpeaking.value = false
        autoPlayActive.value = false
      }
      window.speechSynthesis.speak(uUr)
      return
    } catch {
      // fall through
    }
  }
  isSpeaking.value = false
  autoPlayActive.value = false
}

function toggleAudioRecitation() {
  if (!currentItem.value) return
  if (isSpeaking.value) {
    stopAudioRecitation(true)
    return
  }
  startCurrentAudio(false)
}

function toggleAutoPlay() {
  if (autoPlayActive.value) {
    stopAudioRecitation(true)
    return
  }
  autoPlayActive.value = true
  startCurrentAudio(true)
}

const currentIndex = computed(() => {
  const idx = props.deck.findIndex((c) => c.id === props.currentId)
  return idx >= 0 ? idx : 0
})

const currentItem = computed(() => props.deck[currentIndex.value] || null)

const progressValue = computed(() => {
  if (!props.deck.length) return 0
  return Math.round(((currentIndex.value + 1) / props.deck.length) * 100)
})

const jumpOptions = computed(() =>
  props.deck.map((item) => ({
    label: `#${item.id} — ${item.surah_ur}${item.surah_en ? ` (${item.surah_en})` : ''}`,
    searchText: `#${item.id} ${item.text_ur} ${item.text_en || ''} ${item.surah_ur} ${item.surah_en || ''} ${item.reference_ur} ${item.reference_en || ''}`,
    value: item.id
  }))
)

function preloadAdjacent(idx) {
  if (!props.deck.length) return
  const neighbors = [
    props.deck[(idx + 1) % props.deck.length],
    props.deck[(idx - 1 + props.deck.length) % props.deck.length]
  ]
  for (const n of neighbors) {
    if (n?.bg_image) {
      const img = new Image()
      img.src = `/backgrounds/cards/${n.bg_image}`
    }
  }
}

watch(
  () => currentItem.value?.id,
  (id) => {
    stopAudioRecitation()
    if (id) {
      emit('mark-read', id)
      preloadAdjacent(currentIndex.value)
    }
  },
  { immediate: true }
)

function haptic(ms = 10) {
  try {
    navigator.vibrate?.(ms)
  } catch {
    // ignore
  }
}

function animateTransition(direction, callback) {
  haptic(10)
  flyOutX.value = direction === 'next' ? -170 : 170
  flyOpacity.value = 0
  setTimeout(() => {
    callback()
    flyOutX.value = direction === 'next' ? 85 : -85
    requestAnimationFrame(() => {
      flyOutX.value = 0
      flyOpacity.value = 1
    })
  }, 140)
}

function goNext() {
  if (props.deck.length <= 1) return
  const nextIdx = (currentIndex.value + 1) % props.deck.length
  animateTransition('next', () => {
    emit('update:currentId', props.deck[nextIdx].id)
  })
}

function goPrev() {
  if (props.deck.length <= 1) return
  const prevIdx = (currentIndex.value - 1 + props.deck.length) % props.deck.length
  animateTransition('prev', () => {
    emit('update:currentId', props.deck[prevIdx].id)
  })
}

function goRandom() {
  if (props.deck.length <= 1) return
  let nextIdx = currentIndex.value
  while (nextIdx === currentIndex.value) {
    nextIdx = Math.floor(Math.random() * props.deck.length)
  }
  animateTransition('next', () => {
    emit('update:currentId', props.deck[nextIdx].id)
  })
}

function openNoteDialog() {
  if (!currentItem.value) return
  noteDraft.value = currentItem.value.note || ''
  noteDialogVisible.value = true
}

function submitNote() {
  if (!currentItem.value) return
  emit('save-note', { id: currentItem.value.id, note: noteDraft.value })
  noteDialogVisible.value = false
}

function onPointerDown(e) {
  if (e.target.closest('button') || e.target.closest('.p-select')) return
  isDragging.value = true
  pointerStartX.value = e.clientX
  pointerStartY.value = e.clientY
  isHorizontalLock.value = null
  dragX.value = 0
  e.currentTarget.setPointerCapture?.(e.pointerId)
}

function onPointerMove(e) {
  if (!isDragging.value) return
  const dx = e.clientX - pointerStartX.value
  const dy = e.clientY - pointerStartY.value

  if (isHorizontalLock.value === null && (Math.abs(dx) > 6 || Math.abs(dy) > 6)) {
    isHorizontalLock.value = Math.abs(dx) >= Math.abs(dy)
  }
  if (isHorizontalLock.value) {
    dragX.value = Math.max(-220, Math.min(220, dx))
  }
}

function onPointerUp() {
  if (!isDragging.value) return
  const finalDx = dragX.value
  isDragging.value = false
  dragX.value = 0
  isHorizontalLock.value = null

  if (finalDx < -55) {
    goNext()
  } else if (finalDx > 55) {
    goPrev()
  }
}

const cardStyle = computed(() => {
  const offset = isDragging.value ? dragX.value : flyOutX.value
  const tilt = (offset / 220) * 6
  return {
    transform: `translate3d(${offset}px, 0, 0) rotate(${tilt}deg)`,
    opacity: isDragging.value ? Math.max(0.65, 1 - Math.abs(offset) / 480) : flyOpacity.value
  }
})

function onKeyDown(e) {
  if (noteDialogVisible.value || ['INPUT', 'TEXTAREA'].includes(document.activeElement?.tagName)) return
  if (e.key === 'ArrowLeft') {
    e.preventDefault()
    goNext()
  } else if (e.key === 'ArrowRight') {
    e.preventDefault()
    goPrev()
  } else if (e.key.toLowerCase() === 'f' && currentItem.value) {
    emit('toggle-favorite', currentItem.value.id)
  } else if (e.key.toLowerCase() === 'r') {
    goRandom()
  }
}

onMounted(() => window.addEventListener('keydown', onKeyDown))
onUnmounted(() => {
  stopAudioRecitation()
  window.removeEventListener('keydown', onKeyDown)
})
</script>

<template>
  <section class="swipe-stage" aria-label="احکامِ قرآن">
    <!-- Design A: Clean Locked Single-Row Header Bar (Zero wrapping from #1 to #100!) -->
    <div class="swipe-header-bar design-a-bar">
      <div class="deck-status" style="flex-shrink: 0; gap: 5px">
        <span class="design-a-pill">{{ deckTitle }}</span>
        <span class="design-a-counter">{{ currentIndex + 1 }}/{{ deck.length }}</span>
        <button
          v-if="isFiltered"
          type="button"
          class="design-a-btn"
          aria-label="فلٹر ہٹائیں"
          @click="emit('clear-filter')"
        >
          <i class="pi pi-times"></i>
        </button>
      </div>

      <div class="deck-mini-tools" style="flex-shrink: 0; gap: 4px">
        <button
          type="button"
          class="design-a-btn"
          :class="{ active: showArabic }"
          @click="emit('toggle-arabic')"
        >
          عربی
        </button>
        <button
          type="button"
          class="design-a-btn"
          :class="{ active: showEnglish }"
          aria-label="انگریزی ترجمہ آن یا آف کریں"
          title="English Translation"
          @click="emit('toggle-english')"
        >
          EN
        </button>
        <button
          type="button"
          class="design-a-btn"
          :class="{ active: autoPlayActive }"
          :aria-label="autoPlayActive ? 'آٹو پلے روکیں' : 'آٹو پلے تلاوت'"
          title="آٹو پلے"
          @click="toggleAutoPlay"
        >
          <i :class="autoPlayActive ? 'pi pi-stop' : 'pi pi-play'"></i>
        </button>
        <button
          type="button"
          class="design-a-btn"
          :class="{ active: khushuMode }"
          aria-label="خشوع فل اسکرین موڈ"
          title="خشوع موڈ"
          @click="khushuMode = true"
        >
          <i class="pi pi-eye"></i>
        </button>
        <button
          type="button"
          class="design-a-btn"
          :class="{ active: fontScale > 1.05 }"
          aria-label="اردو خط کا سائز"
          title="خط کا سائز"
          @click="emit('cycle-font-scale')"
        >
          خط
        </button>
        <button
          type="button"
          class="design-a-btn jump-pill"
          aria-label="حکم نمبر منتخب کریں"
          @click="jumpDialogVisible = true"
        >
          #{{ currentItem?.id || 1 }} ▾
        </button>
      </div>
    </div>

    <!-- Clean Jump-to-Commandment Dialog -->
    <Dialog
      v-model:visible="jumpDialogVisible"
      modal
      header="حکم نمبر منتخب کریں"
      :style="{ width: 'min(92vw, 380px)' }"
    >
      <div style="display: flex; flex-direction: column; gap: 12px">
        <Select
          :modelValue="currentItem?.id"
          :options="jumpOptions"
          optionLabel="label"
          optionValue="value"
          :filterFields="['label', 'searchText']"
          filter
          placeholder="حکم نمبر، اردو، English یا سورۃ تلاش کریں..."
          style="width: 100%"
          @update:modelValue="(val) => { if (val) { emit('update:currentId', val); jumpDialogVisible = false } }"
        />
        <Button
          label="کوئی بھی بے ترتیب حکم کھولیں"
          icon="pi pi-sparkles"
          severity="warn"
          outlined
          @click="goRandom(); jumpDialogVisible = false"
        />
      </div>
    </Dialog>

    <!-- Distraction-Free Khushu Full-Screen Reading Mode -->
    <div v-if="khushuMode && currentItem" class="khushu-overlay" @click.self="khushuMode = false">
      <div class="khushu-top-bar">
        <span class="design-a-pill">حکم {{ currentItem.id }} / {{ deck.length }}</span>
        <div style="display: flex; gap: 6px">
          <button type="button" class="design-a-btn" :class="{ active: showArabic }" @click="emit('toggle-arabic')">عربی</button>
          <button type="button" class="design-a-btn" :class="{ active: showEnglish }" @click="emit('toggle-english')">EN</button>
          <button type="button" class="design-a-btn" :class="{ active: autoPlayActive }" @click="toggleAutoPlay">
            <i :class="autoPlayActive ? 'pi pi-stop' : 'pi pi-play'"></i>
          </button>
          <button type="button" class="design-a-btn" @click="emit('cycle-font-scale')">خط</button>
          <button type="button" class="design-a-btn jump-pill" @click="khushuMode = false">
            بند کریں ✕
          </button>
        </div>
      </div>

      <div class="khushu-body">
        <div class="bismillah-accent" style="margin-bottom: 12px">بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ</div>
        <p v-if="showArabic && currentItem.arabic_ayah" class="arabic-ayah-highlight">
          ﴿ {{ currentItem.arabic_ayah }} ﴾
        </p>
        <h1 class="commandment-urdu" style="margin: 12px 0">{{ currentItem.text_ur }}</h1>
        <div v-if="showEnglish && currentItem.text_en" class="commandment-en-box" style="margin-bottom: 12px">
          <p class="commandment-en-text">{{ currentItem.text_en }}</p>
        </div>
        <div class="reference-ribbon">
          <i class="pi pi-book"></i>
          <span>{{ currentItem.reference_ur }}</span>
        </div>
      </div>

      <div class="khushu-nav-bar">
        <Button label="پچھلا" icon="pi pi-arrow-right" severity="secondary" outlined size="small" :disabled="currentIndex === 0" @click="goPrev" />
        <Button label="اگلا حکم" icon="pi pi-arrow-left" iconPos="right" severity="warn" size="small" :disabled="currentIndex >= deck.length - 1" @click="goNext" />
      </div>
    </div>

    <!-- Thin Gold Progress Bar -->
    <div class="progress-wrap">
      <ProgressBar :value="progressValue" :showValue="false" style="height: 5px" />
    </div>

    <!-- Luminous Transparent Card Viewport (shows unique background artwork vividly!) -->
    <div v-if="currentItem" class="deck-stack-viewport">
      <article
        class="commandment-card"
        :class="{ 'is-dragging': isDragging }"
        :style="cardStyle"
        @pointerdown="onPointerDown"
        @pointermove="onPointerMove"
        @pointerup="onPointerUp"
        @pointercancel="onPointerUp"
      >
        <!-- Geometric Corner Ornaments -->
        <svg class="corner-ornament tl" viewBox="0 0 60 60" fill="none" aria-hidden="true">
          <path d="M4 56V14C4 8.5 8.5 4 14 4H56" stroke="currentColor" stroke-width="1.6" />
          <circle cx="14" cy="14" r="2.5" fill="currentColor" />
        </svg>
        <svg class="corner-ornament tr" viewBox="0 0 60 60" fill="none" aria-hidden="true">
          <path d="M4 56V14C4 8.5 8.5 4 14 4H56" stroke="currentColor" stroke-width="1.6" />
          <circle cx="14" cy="14" r="2.5" fill="currentColor" />
        </svg>
        <svg class="corner-ornament bl" viewBox="0 0 60 60" fill="none" aria-hidden="true">
          <path d="M4 56V14C4 8.5 8.5 4 14 4H56" stroke="currentColor" stroke-width="1.6" />
          <circle cx="14" cy="14" r="2.5" fill="currentColor" />
        </svg>
        <svg class="corner-ornament br" viewBox="0 0 60 60" fill="none" aria-hidden="true">
          <path d="M4 56V14C4 8.5 8.5 4 14 4H56" stroke="currentColor" stroke-width="1.6" />
          <circle cx="14" cy="14" r="2.5" fill="currentColor" />
        </svg>

        <!-- Live Swipe Direction Badges -->
        <div v-if="isDragging && dragX < -28" class="swipe-indicator-badge next">
          <i class="pi pi-arrow-left"></i> اگلا حکم
        </div>
        <div v-if="isDragging && dragX > 28" class="swipe-indicator-badge prev">
          پچھلا حکم <i class="pi pi-arrow-right"></i>
        </div>

        <!-- Card Top Meta (Number + Category + Quick Share & Heart) -->
        <div class="card-meta-row">
          <div class="number-medallion">
            <i class="pi pi-bookmark-fill" style="font-size: 0.78rem"></i>
            <span>حکم {{ currentItem.id }}</span>
          </div>

          <div style="display: flex; align-items: center; gap: 6px">
            <Tag :value="currentItem.category_ur" severity="success" rounded />
            <Button
              :icon="isSpeaking ? 'pi pi-stop-circle' : 'pi pi-volume-up'"
              rounded
              outlined
              :severity="isSpeaking ? 'success' : 'info'"
              size="small"
              style="position: relative; z-index: 8"
              :aria-label="isSpeaking ? 'آواز روکیں' : 'تلاوت اور اردو سنیں'"
              @pointerdown.stop
              @pointerup.stop
              @click.stop="toggleAudioRecitation"
            />
            <Button
              icon="pi pi-share-alt"
              rounded
              outlined
              severity="warn"
              size="small"
              style="position: relative; z-index: 8"
              aria-label="شیئر کریں"
              @pointerdown.stop
              @pointerup.stop
              @click.stop="emit('open-share', currentItem)"
            />
            <Button
              :icon="currentItem.is_favorite ? 'pi pi-heart-fill' : 'pi pi-heart'"
              rounded
              outlined
              size="small"
              class="fav-heart-btn"
              :class="{ 'is-fav': currentItem.is_favorite }"
              style="position: relative; z-index: 8"
              aria-label="پسندیدہ"
              @pointerdown.stop
              @pointerup.stop
              @click.stop="emit('toggle-favorite', currentItem.id)"
            />
          </div>
        </div>

        <!-- Center Calligraphic Commandment -->
        <div class="card-center-body">
          <div class="bismillah-accent">بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ</div>

          <p v-if="showArabic && currentItem.arabic_ayah" class="arabic-ayah-highlight">
            ﴿ {{ currentItem.arabic_ayah }} ﴾
          </p>

          <h1 class="commandment-urdu">{{ currentItem.text_ur }}</h1>

          <div v-if="showEnglish && currentItem.text_en" class="commandment-en-box">
            <p class="commandment-en-text">{{ currentItem.text_en }}</p>
          </div>

          <div class="reference-ribbon">
            <i class="pi pi-book"></i>
            <span>{{ currentItem.reference_ur }}</span>
          </div>

          <button
            v-if="currentItem.note"
            type="button"
            class="note-preview-pill"
            @pointerdown.stop
            @click.stop="openNoteDialog"
          >
            <i class="pi pi-pencil"></i>
            <span>{{ currentItem.note }}</span>
          </button>
        </div>

        <!-- Card Footer -->
        <div class="card-meta-row card-footer-meta" style="font-size: 0.76rem; color: var(--text-secondary)">
          <span>
            <i
              :class="currentItem.is_practiced ? 'pi pi-verified' : 'pi pi-check-circle'"
              :style="{ color: currentItem.is_practiced ? 'var(--gold-soft)' : 'var(--accent-emerald)', marginLeft: '4px' }"
            ></i>
            {{ currentItem.is_practiced ? 'آج عمل کیا ✓' : 'مطالعہ میں شامل' }}
          </span>
          <span>بائیں یا دائیں سوائپ کریں</span>
        </div>
      </article>
    </div>

    <div v-else class="sanctuary-panel empty-sanctuary" style="max-width: 640px; width: 100%">
      <i class="pi pi-heart" style="font-size: 2rem; color: var(--gold-soft)"></i>
      <p style="margin: 0; font-size: 1rem">اس فہرست میں فی الحال کوئی حکم موجود نہیں ہے۔</p>
      <Button label="تمام 100 احکام دیکھیں" icon="pi pi-book" @click="emit('clear-filter')" />
    </div>

    <!-- ALWAYS-VISIBLE Mobile-First Controls Stack (Above Bottom Nav!) -->
    <div v-if="currentItem" class="reader-bottom-controls">
      <!-- Quick Actions Row: Favorite, Practice, Note, Share -->
      <div class="reader-action-grid">
        <button
          type="button"
          class="action-pill-btn"
          :class="{ 'is-fav': currentItem.is_favorite }"
          @click="emit('toggle-favorite', currentItem.id)"
        >
          <i :class="currentItem.is_favorite ? 'pi pi-heart-fill' : 'pi pi-heart'"></i>
          <span>{{ currentItem.is_favorite ? 'پسندیدہ' : 'پسند' }}</span>
        </button>

        <button
          type="button"
          class="action-pill-btn"
          :class="{ 'is-practiced': currentItem.is_practiced }"
          @click="emit('toggle-practiced', currentItem.id)"
        >
          <i :class="currentItem.is_practiced ? 'pi pi-verified' : 'pi pi-check'"></i>
          <span>{{ currentItem.is_practiced ? 'عمل کیا' : 'عمل' }}</span>
        </button>

        <button
          type="button"
          class="action-pill-btn"
          :class="{ 'has-note': !!currentItem.note }"
          @click="openNoteDialog"
        >
          <i class="pi pi-pencil"></i>
          <span>{{ currentItem.note ? 'نوٹ ✓' : 'نوٹ' }}</span>
        </button>

        <button
          type="button"
          class="action-pill-btn is-share"
          @click="emit('open-share', currentItem)"
        >
          <i class="pi pi-share-alt"></i>
          <span>شیئر</span>
        </button>
      </div>

      <!-- Primary Prev / Next Row (Always Visible!) -->
      <div class="prev-next-row">
        <Button
          label="پچھلا حکم"
          icon="pi pi-chevron-right"
          severity="secondary"
          outlined
          class="nav-step-btn"
          @click="goPrev"
        />
        <Button
          label="اگلا حکم"
          icon="pi pi-chevron-left"
          iconPos="right"
          class="nav-step-btn"
          @click="goNext"
        />
      </div>
    </div>

    <!-- Private Reflection Note Dialog -->
    <Dialog
      v-model:visible="noteDialogVisible"
      modal
      :style="{ width: 'min(92vw, 480px)' }"
      :header="`ذاتی تدبر و نوٹ — حکم نمبر ${currentItem?.id || ''}`"
    >
      <div v-if="currentItem" style="display: flex; flex-direction: column; gap: 14px">
        <p style="margin: 0; color: var(--gold-soft); font-family: var(--font-urdu); font-size: 1.15rem; line-height: 2">
          {{ currentItem.text_ur }}
        </p>
        <Textarea
          v-model="noteDraft"
          rows="4"
          autoResize
          placeholder="اس حکم پر عمل کرنے کا اپنا ذاتی عہد یا تدبر لکھیں..."
          style="width: 100%; font-family: var(--font-ui)"
        />
        <div style="display: flex; justify-content: flex-end; gap: 8px">
          <Button label="منسوخ" severity="secondary" text @click="noteDialogVisible = false" />
          <Button label="نوٹ محفوظ کریں" icon="pi pi-save" @click="submitNote" />
        </div>
      </div>
    </Dialog>
  </section>
</template>
