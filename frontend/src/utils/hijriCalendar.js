// Offline Hijri (Islamic) Calendar & Sunnah Fasting helper with +/-2 day moon-sighting offset

export const HIJRI_OFFSET_KEY = 'aab_e_hayat_hijri_offset_v1'

export const HIJRI_MONTHS_UR = [
  'محرم الحرام',
  'صفر المظفر',
  'ربیع الاول',
  'ربیع الثانی',
  'جمادی الاول',
  'جمادی الثانی',
  'رجب المرجب',
  'شعبان المعظم',
  'رمضان المبارک',
  'شوال المکرم',
  'ذوالقعدہ',
  'ذوالحجہ'
]

export const ISLAMIC_EVENTS = [
  { month: 1, day: 1, name_ur: 'اسلامی نیا سال (یکم محرم)', note_ur: 'نئے ہجری سال کا آغاز' },
  { month: 1, day: 10, name_ur: 'یومِ عاشورہ (10 محرم)', note_ur: 'نفل روزہ اور دعا' },
  { month: 3, day: 12, name_ur: '12 ربیع الاول', note_ur: 'سیرتِ النبی ﷺ اور کثرتِ درود' },
  { month: 7, day: 27, name_ur: 'شبِ معراج (27 رجب)', note_ur: 'نماز کا تحفہ اور عبادت' },
  { month: 8, day: 15, name_ur: 'شبِ برات (15 شعبان)', note_ur: 'توبہ و استغفار کی رات' },
  { month: 9, day: 1, name_ur: 'آغازِ رمضان المبارک', note_ur: 'فرض روزوں اور قرآن کا مہینہ' },
  { month: 9, day: 27, name_ur: 'شبِ قدر (آخری عشرہ)', note_ur: 'ہزار مہینوں سے بہتر رات' },
  { month: 10, day: 1, name_ur: 'عید الفطر', note_ur: 'شکرانے اور خوشی کا دن' },
  { month: 12, day: 9, name_ur: 'یومِ عرفہ (9 ذوالحجہ)', note_ur: 'غیر حاجی کے لیے مسنون روزہ' },
  { month: 12, day: 10, name_ur: 'عید الاضحیٰ', note_ur: 'قربانی اور سنتِ ابراہیمی' }
]

export function loadHijriOffset() {
  try {
    const val = Number(localStorage.getItem(HIJRI_OFFSET_KEY))
    if (Number.isFinite(val) && val >= -2 && val <= 2) return val
  } catch {
    // ignore
  }
  return 0
}

export function saveHijriOffset(offset) {
  try {
    localStorage.setItem(HIJRI_OFFSET_KEY, String(offset))
  } catch {
    // ignore
  }
}

// Pure astronomical/tabular Hijri fallback (works offline on every Android WebView)
function gregorianToHijriTabular(date) {
  const d = date.getDate()
  const m = date.getMonth() + 1
  const y = date.getFullYear()

  let jd =
    Math.floor((1461 * (y + 4800 + Math.floor((m - 14) / 12))) / 4) +
    Math.floor((367 * (m - 2 - 12 * Math.floor((m - 14) / 12))) / 12) -
    Math.floor((3 * Math.floor((y + 4900 + Math.floor((m - 14) / 12)) / 100)) / 4) +
    d -
    32075

  let l = jd - 1948440 + 10632
  const n = Math.floor((l - 1) / 10631)
  l = l - 10631 * n + 354
  const j =
    Math.floor((10985 - l) / 5316) * Math.floor((50 * l) / 17719) +
    Math.floor(l / 5670) * Math.floor((43 * l) / 15238)
  l =
    l -
    Math.floor((30 - j) / 15) * Math.floor((17719 * j) / 50) -
    Math.floor(j / 16) * Math.floor((15238 * j) / 43) +
    29
  const month = Math.floor((24 * l) / 709)
  const day = l - Math.floor((709 * month) / 24)
  const year = 30 * n + j - 30
  return { day, month, year }
}

export function getHijriDate(baseDate = new Date(), offsetDays = 0) {
  const shifted = new Date(baseDate.getTime() + offsetDays * 86400000)
  let day = 1
  let month = 1
  let year = 1448

  try {
    const fmt = new Intl.DateTimeFormat('en-u-ca-islamic-umalqura-nu-latn', {
      day: 'numeric',
      month: 'numeric',
      year: 'numeric'
    })
    const parts = fmt.formatToParts(shifted)
    const pDay = Number(parts.find((p) => p.type === 'day')?.value)
    const pMonth = Number(parts.find((p) => p.type === 'month')?.value)
    const pYear = Number(parts.find((p) => p.type === 'year')?.value)
    if (pDay >= 1 && pDay <= 30 && pMonth >= 1 && pMonth <= 12 && pYear >= 1400) {
      day = pDay
      month = pMonth
      year = pYear
    } else {
      ({ day, month, year } = gregorianToHijriTabular(shifted))
    }
  } catch {
    ({ day, month, year } = gregorianToHijriTabular(shifted))
  }

  const monthUr = HIJRI_MONTHS_UR[month - 1] || HIJRI_MONTHS_UR[0]
  const weekday = baseDate.getDay() // 0=Sun ... 5=Fri
  const isFriday = weekday === 5
  const isMonThu = weekday === 1 || weekday === 4
  const isAyyamulBeed = day === 13 || day === 14 || day === 15

  const sunnahFastHint = isAyyamulBeed
    ? `ایامِ بیض (${day} ${monthUr}) — مسنون نفل روزے کا دن`
    : isMonThu
      ? weekday === 1
        ? 'پیر کا دن — مسنون نفل روزہ رکھنے کی فضیلت'
        : 'جمعرات کا دن — مسنون نفل روزہ رکھنے کی فضیلت'
      : ''

  return {
    day,
    month,
    year,
    monthUr,
    formattedUr: `${day} ${monthUr} ${year} ہجری`,
    shortUr: `${day} ${monthUr}`,
    isFriday,
    isMonThu,
    isAyyamulBeed,
    sunnahFastHint
  }
}

export function getUpcomingIslamicEvents(hijri) {
  const curOrd = (hijri.month - 1) * 30 + hijri.day
  return ISLAMIC_EVENTS.map((ev) => {
    const evOrd = (ev.month - 1) * 30 + ev.day
    let diff = evOrd - curOrd
    if (diff < 0) diff += 354
    return {
      ...ev,
      dateUr: `${ev.day} ${HIJRI_MONTHS_UR[ev.month - 1]}`,
      daysApprox: diff
    }
  }).sort((a, b) => a.daysApprox - b.daysApprox)
}
