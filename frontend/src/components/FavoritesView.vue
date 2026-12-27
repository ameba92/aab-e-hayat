<script setup>
import { computed, ref } from 'vue'
import Button from 'primevue/button'
import Tag from 'primevue/tag'
import InputText from 'primevue/inputtext'

const props = defineProps({
  commandments: { type: Array, required: true }
})

const emit = defineEmits([
  'open-in-swipe',
  'start-favorites-swipe',
  'toggle-favorite',
  'open-share',
  'copy-commandment',
  'go-explore'
])

const searchQuery = ref('')

const allFavorites = computed(() => props.commandments.filter((c) => c.is_favorite))

const favorites = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  if (!q) return allFavorites.value
  return allFavorites.value.filter(
    (c) =>
      c.text_ur.toLowerCase().includes(q) ||
      (c.text_en || '').toLowerCase().includes(q) ||
      (c.surah_en || '').toLowerCase().includes(q) ||
      c.reference_ur.toLowerCase().includes(q) ||
      (c.reference_en || '').toLowerCase().includes(q) ||
      String(c.id) === q
  )
})
</script>

<template>
  <section class="dashboard-grid" aria-label="پسندیدہ قرآنی احکام">
    <!-- Clean Favorites Header + Quick Navigation -->
    <div class="sanctuary-panel panel-section fav-header-box">
      <div style="display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap">
        <div>
          <h2 class="section-title" style="font-size: 1.2rem">
            <i class="pi pi-heart-fill" style="color: var(--accent-rose)"></i>
            پسندیدہ احکام ({{ allFavorites.length }})
          </h2>
          <p style="margin: 4px 0 0; color: var(--text-secondary); font-size: 0.84rem">
            محفوظ شدہ قرآنی احکام کا مجموعہ
          </p>
        </div>

        <div style="display: flex; gap: 8px; flex-wrap: wrap">
          <Button
            v-if="allFavorites.length > 0"
            label="پسندیدہ سوائپ"
            icon="pi pi-play"
            size="small"
            @click="emit('start-favorites-swipe')"
          />
          <Button
            label="تمام احکام"
            icon="pi pi-book"
            size="small"
            severity="secondary"
            outlined
            @click="emit('go-explore')"
          />
        </div>
      </div>

      <InputText
        v-if="allFavorites.length > 2"
        v-model="searchQuery"
        placeholder="اردو، English یا سورۃ سے تلاش کریں..."
        size="small"
        style="width: 100%; margin-top: 12px"
      />
    </div>

    <!-- Favorites Cards (Each visibly showcases its own unique commandment background!) -->
    <div v-if="favorites.length > 0" class="favorites-grid">
      <article
        v-for="item in favorites"
        :key="item.id"
        class="fav-card card-with-bg"
        :style="{ '--card-bg': `url(/backgrounds/cards/${item.bg_image})` }"
      >
        <div style="display: flex; align-items: center; justify-content: space-between; gap: 8px">
          <Tag :value="`حکم #${item.id}`" severity="warn" rounded />
          <Tag :value="item.category_ur" severity="success" rounded />
        </div>

        <p class="fav-card-text" @click="emit('open-in-swipe', item.id)">{{ item.text_ur }}</p>

        <div style="color: var(--gold-soft); font-size: 0.88rem; font-weight: 600">
          <i class="pi pi-book" style="margin-left: 6px"></i>
          {{ item.reference_ur }}
        </div>

        <div class="fav-card-actions">
          <Button
            label="پڑھیں"
            icon="pi pi-book"
            size="small"
            outlined
            @click="emit('open-in-swipe', item.id)"
          />
          <Button
            label="شیئر"
            icon="pi pi-share-alt"
            size="small"
            severity="warn"
            outlined
            @click="emit('open-share', item)"
          />
          <Button
            label="ہٹائیں"
            icon="pi pi-trash"
            size="small"
            severity="danger"
            text
            @click="emit('toggle-favorite', item.id)"
          />
        </div>
      </article>
    </div>

    <div v-else class="sanctuary-panel empty-sanctuary">
      <div class="kpi-icon-box" style="width: 60px; height: 60px; font-size: 1.5rem">
        <i class="pi pi-heart"></i>
      </div>
      <h3 style="margin: 0; font-size: 1.18rem; color: var(--gold-soft)">
        {{ allFavorites.length ? 'تلاش کے مطابق کوئی حکم نہیں ملا' : 'ابھی کوئی حکم پسندیدہ نہیں بنایا گیا' }}
      </h3>
      <p style="margin: 0; color: var(--text-secondary); max-width: 38ch; font-size: 0.9rem">
        کسی بھی حکم پر دل (Heart) کے بٹن کو دبا کر اسے یہاں محفوظ کریں۔
      </p>
      <Button label="احکام کا مطالعہ کریں" icon="pi pi-book" @click="emit('go-explore')" />
    </div>
  </section>
</template>
