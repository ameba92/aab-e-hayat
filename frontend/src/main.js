import { createApp } from 'vue'
import PrimeVue from 'primevue/config'
import ToastService from 'primevue/toastservice'
import Tooltip from 'primevue/tooltip'
import Aura from '@primeuix/themes/aura'
import { definePreset } from '@primeuix/themes'
import 'primeicons/primeicons.css'
import './styles/fonts.css'
import './styles/app.css'
import App from './App.vue'

const AhkamPreset = definePreset(Aura, {
  semantic: {
    primary: {
      50: '#ecfdf5',
      100: '#d1fae5',
      200: '#a7f3d0',
      300: '#6ee7b7',
      400: '#34d399',
      500: '#d4af37',
      600: '#b89225',
      700: '#047857',
      800: '#065f46',
      900: '#064e3b',
      950: '#022c22'
    },
    colorScheme: {
      dark: {
        surface: {
          0: '#ffffff',
          50: '#e2ece8',
          100: '#c7dbd4',
          200: '#9cbab0',
          300: '#6d9689',
          400: '#477265',
          500: '#2e5449',
          600: '#1f3e35',
          700: '#152e27',
          800: '#0e221d',
          900: '#081613',
          950: '#040d0b'
        },
        primary: {
          color: '#e5c158',
          contrastColor: '#071512',
          hoverColor: '#f1d37a',
          activeColor: '#c9a233'
        }
      }
    }
  }
})

const app = createApp(App)

app.use(PrimeVue, {
  ripple: true,
  theme: {
    preset: AhkamPreset,
    options: {
      darkModeSelector: '.dark-mode'
    }
  }
})
app.use(ToastService)
app.directive('tooltip', Tooltip)

app.mount('#app')
