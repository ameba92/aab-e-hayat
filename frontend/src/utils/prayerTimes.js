// Offline Astronomical Prayer Times & Qibla Calculation Engine for Aab-e-Hayat
// Based on standard solar position equations (NOAA / PrayTimes.org)

const D2R = Math.PI / 180
const R2D = 180 / Math.PI

const KAABA_LAT = 21.422487
const KAABA_LNG = 39.826206

export const CALC_METHODS = [
  { key: 'karachi', label_ur: 'کراچی (جامعۃ العلوم الاسلامیہ)', fajr: 18, isha: 18 },
  { key: 'mwl', label_ur: 'رابطہ عالمِ اسلامی (MWL)', fajr: 18, isha: 17 },
  { key: 'makkah', label_ur: 'ام القریٰ (مکہ مکرمہ)', fajr: 18.5, ishaMin: 90 },
  { key: 'isna', label_ur: 'اسنا (شمالی امریکہ)', fajr: 15, isha: 15 },
  { key: 'egypt', label_ur: 'مصری اتھارٹی', fajr: 19.5, isha: 17.5 }
]

export const ASR_JURISTICS = [
  { key: 'hanafi', label_ur: 'حنفی (دو مثل سایہ)', factor: 2 },
  { key: 'standard', label_ur: 'شافعی / جمہور (ایک مثل)', factor: 1 }
]

export const CITIES = [
  { name: 'Karachi', label_ur: 'کراچی، پاکستان', lat: 24.8607, lng: 67.0011, tz: 5 },
  { name: 'Lahore', label_ur: 'لاہور، پاکستان', lat: 31.5204, lng: 74.3587, tz: 5 },
  { name: 'Islamabad', label_ur: 'اسلام آباد، پاکستان', lat: 33.6844, lng: 73.0479, tz: 5 },
  { name: 'Rawalpindi', label_ur: 'راولپنڈی، پاکستان', lat: 33.5651, lng: 73.0169, tz: 5 },
  { name: 'Faisalabad', label_ur: 'فیصل آباد، پاکستان', lat: 31.4504, lng: 73.135, tz: 5 },
  { name: 'Multan', label_ur: 'ملتان، پاکستان', lat: 30.1575, lng: 71.5249, tz: 5 },
  { name: 'Peshawar', label_ur: 'پشاور، پاکستان', lat: 34.0151, lng: 71.5249, tz: 5 },
  { name: 'Quetta', label_ur: 'کوئٹہ، پاکستان', lat: 30.1798, lng: 66.975, tz: 5 },
  { name: 'Gujranwala', label_ur: 'گوجرانوالہ، پاکستان', lat: 32.1877, lng: 74.1945, tz: 5 },
  { name: 'Sialkot', label_ur: 'سیالکوٹ، پاکستان', lat: 32.4945, lng: 74.5229, tz: 5 },
  { name: 'Hyderabad PK', label_ur: 'حیدرآباد، پاکستان', lat: 25.396, lng: 68.3578, tz: 5 },
  { name: 'Bahawalpur', label_ur: 'بہاولپور، پاکستان', lat: 29.3956, lng: 71.6836, tz: 5 },
  { name: 'Sargodha', label_ur: 'سرگودھا، پاکستان', lat: 32.0836, lng: 72.6711, tz: 5 },
  { name: 'Abbottabad', label_ur: 'ایبٹ آباد، پاکستان', lat: 34.1688, lng: 73.2215, tz: 5 },
  { name: 'Muzaffarabad', label_ur: 'مظفرآباد، آزاد کشمیر', lat: 34.37, lng: 73.4711, tz: 5 },
  { name: 'Delhi', label_ur: 'دہلی، بھارت', lat: 28.6139, lng: 77.209, tz: 5.5 },
  { name: 'Mumbai', label_ur: 'ممبئی، بھارت', lat: 19.076, lng: 72.8777, tz: 5.5 },
  { name: 'Lucknow', label_ur: 'لکھنؤ، بھارت', lat: 26.8467, lng: 80.9462, tz: 5.5 },
  { name: 'Hyderabad IN', label_ur: 'حیدرآباد دکن، بھارت', lat: 17.385, lng: 78.4867, tz: 5.5 },
  { name: 'Patna', label_ur: 'پٹنہ، بہار', lat: 25.5941, lng: 85.1376, tz: 5.5 },
  { name: 'Nawada', label_ur: 'نوادہ، بہار', lat: 24.8868, lng: 85.5435, tz: 5.5 },
  { name: 'Kolkata', label_ur: 'کولکتہ، بھارت', lat: 22.5726, lng: 88.3639, tz: 5.5 },
  { name: 'Bengaluru', label_ur: 'بنگلورو، بھارت', lat: 12.9716, lng: 77.5946, tz: 5.5 },
  { name: 'Dhaka', label_ur: 'ڈھاکہ، بنگلہ دیش', lat: 23.8103, lng: 90.4125, tz: 6 },
  { name: 'Makkah', label_ur: 'مکہ مکرمہ، سعودی عرب', lat: 21.4225, lng: 39.8262, tz: 3 },
  { name: 'Madinah', label_ur: 'مدینہ منورہ، سعودی عرب', lat: 24.5247, lng: 39.5692, tz: 3 },
  { name: 'Riyadh', label_ur: 'ریاض، سعودی عرب', lat: 24.7136, lng: 46.6753, tz: 3 },
  { name: 'Jeddah', label_ur: 'جدہ، سعودی عرب', lat: 21.4858, lng: 39.1925, tz: 3 },
  { name: 'Dubai', label_ur: 'دبئی، متحدہ عرب امارات', lat: 25.2048, lng: 55.2708, tz: 4 },
  { name: 'Abu Dhabi', label_ur: 'ابوظہبی، متحدہ عرب امارات', lat: 24.4539, lng: 54.3773, tz: 4 },
  { name: 'Doha', label_ur: 'دوحہ، قطر', lat: 25.2854, lng: 51.531, tz: 3 },
  { name: 'Kuwait City', label_ur: 'کویت سٹی، کویت', lat: 29.3759, lng: 47.9774, tz: 3 },
  { name: 'Muscat', label_ur: 'مسقط، عمان', lat: 23.588, lng: 58.3829, tz: 4 },
  { name: 'Istanbul', label_ur: 'استنبول، ترکیہ', lat: 41.0082, lng: 28.9784, tz: 3 },
  { name: 'Cairo', label_ur: 'قاہرہ، مصر', lat: 30.0444, lng: 31.2357, tz: 2 },
  { name: 'Kuala Lumpur', label_ur: 'کوالالمپور، ملائیشیا', lat: 3.139, lng: 101.6869, tz: 8 },
  { name: 'Jakarta', label_ur: 'جکارتہ، انڈونیشیا', lat: -6.2088, lng: 106.8456, tz: 7 },
  { name: 'London', label_ur: 'لندن، برطانیہ', lat: 51.5072, lng: -0.1276, tz: 0 },
  { name: 'Birmingham', label_ur: 'برمنگھم، برطانیہ', lat: 52.4862, lng: -1.8904, tz: 0 },
  { name: 'Manchester', label_ur: 'مانچسٹر، برطانیہ', lat: 53.4808, lng: -2.2426, tz: 0 },
  { name: 'New York', label_ur: 'نیویارک، امریکہ', lat: 40.7128, lng: -74.006, tz: -5 },
  { name: 'Chicago', label_ur: 'شکاگو، امریکہ', lat: 41.8781, lng: -87.6298, tz: -6 },
  { name: 'Houston', label_ur: 'ہیوسٹن، امریکہ', lat: 29.7604, lng: -95.3698, tz: -6 },
  { name: 'Toronto', label_ur: 'ٹورنٹو، کینیڈا', lat: 43.6532, lng: -79.3832, tz: -5 },
  { name: 'Sydney', label_ur: 'سڈنی، آسٹریلیا', lat: -33.8688, lng: 151.2093, tz: 10 }
]

export function calculateQibla(lat, lng) {
  const phi1 = lat * D2R
  const phi2 = KAABA_LAT * D2R
  const dLambda = (KAABA_LNG - lng) * D2R

  const y = Math.sin(dLambda)
  const x = Math.cos(phi1) * Math.tan(phi2) - Math.sin(phi1) * Math.cos(dLambda)
  let bearing = Math.atan2(y, x) * R2D
  bearing = (bearing + 360) % 360

  // Haversine distance to Kaaba in km
  const dPhi = (KAABA_LAT - lat) * D2R
  const a =
    Math.sin(dPhi / 2) ** 2 +
    Math.cos(phi1) * Math.cos(phi2) * Math.sin(dLambda / 2) ** 2
  const distanceKm = Math.round(6371 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)))

  return {
    bearing: Math.round(bearing * 10) / 10,
    distanceKm
  }
}

// Live Solar Azimuth & Altitude for real-world visual compass verification against the Sun
export function calculateSunPosition(date, lat, lng) {
  const jd = date.getTime() / 86400000 + 2440587.5
  const D = jd - 2451545.0
  const g = fixAngle(357.529 + 0.98560028 * D)
  const q = fixAngle(280.459 + 0.98564736 * D)
  const L = fixAngle(q + 1.915 * Math.sin(g * D2R) + 0.02 * Math.sin(2 * g * D2R))
  const e = 23.439 - 0.00000036 * D
  const RA = Math.atan2(Math.cos(e * D2R) * Math.sin(L * D2R), Math.cos(L * D2R)) * R2D
  const decl = Math.asin(Math.sin(e * D2R) * Math.sin(L * D2R)) * R2D

  const gmst = fixAngle(280.46061837 + 360.98564736629 * D)
  const lst = fixAngle(gmst + lng)
  let ha = lst - fixAngle(RA)
  if (ha < -180) ha += 360
  if (ha > 180) ha -= 360

  const phi = lat * D2R
  const decR = decl * D2R
  const haR = ha * D2R

  const sinAlt = Math.sin(phi) * Math.sin(decR) + Math.cos(phi) * Math.cos(decR) * Math.cos(haR)
  const alt = Math.asin(Math.max(-1, Math.min(1, sinAlt))) * R2D

  const y = -Math.sin(haR) * Math.cos(decR)
  const x = Math.cos(phi) * Math.sin(decR) - Math.sin(phi) * Math.cos(decR) * Math.cos(haR)
  const azimuth = (Math.atan2(y, x) * R2D + 360) % 360

  return {
    azimuth: Math.round(azimuth * 10) / 10,
    altitude: Math.round(alt * 10) / 10,
    isDaylight: alt > 1
  }
}

function fixAngle(a) {
  let r = a - 360 * Math.floor(a / 360)
  return r < 0 ? r + 360 : r
}

function fixHour(h) {
  let r = h - 24 * Math.floor(h / 24)
  return r < 0 ? r + 24 : r
}

function julianDate(year, month, day) {
  if (month <= 2) {
    year -= 1
    month += 12
  }
  const A = Math.floor(year / 100)
  const B = 2 - A + Math.floor(A / 4)
  return (
    Math.floor(365.25 * (year + 4716)) +
    Math.floor(30.6001 * (month + 1)) +
    day +
    B -
    1524.5
  )
}

function sunPosition(jd) {
  const D = jd - 2451545.0
  const g = fixAngle(357.529 + 0.98560028 * D)
  const q = fixAngle(280.459 + 0.98564736 * D)
  const L = fixAngle(q + 1.915 * Math.sin(g * D2R) + 0.02 * Math.sin(2 * g * D2R))
  const e = 23.439 - 0.00000036 * D
  const RA = (Math.atan2(Math.cos(e * D2R) * Math.sin(L * D2R), Math.cos(L * D2R)) * R2D) / 15
  const decl = Math.asin(Math.sin(e * D2R) * Math.sin(L * D2R)) * R2D
  const eqt = q / 15 - fixHour(RA)
  return { decl, eqt }
}

function midDay(jd, t) {
  const { eqt } = sunPosition(jd + t)
  return fixHour(12 - eqt)
}

function sunAngleTime(jd, lat, angle, t, direction) {
  const { decl } = sunPosition(jd + t)
  const noon = midDay(jd, t)
  const num = -Math.sin(angle * D2R) - Math.sin(decl * D2R) * Math.sin(lat * D2R)
  const den = Math.cos(decl * D2R) * Math.cos(lat * D2R)
  const cosVal = Math.max(-1, Math.min(1, num / den))
  const delta = (Math.acos(cosVal) * R2D) / 15
  return noon + (direction === 'ccw' ? -delta : delta)
}

function asrTime(jd, lat, factor, t) {
  const { decl } = sunPosition(jd + t)
  const angle = -Math.atan(1 / (factor + Math.tan(Math.abs(lat - decl) * D2R))) * R2D
  return sunAngleTime(jd, lat, angle, t, 'cw')
}

export function formatTime12h(hoursFloat) {
  const totalMins = Math.round(fixHour(hoursFloat) * 60) % (24 * 60)
  const h24 = Math.floor(totalMins / 60)
  const m = totalMins % 60
  const period = h24 >= 12 ? 'PM' : 'AM'
  const h12 = h24 % 12 === 0 ? 12 : h24 % 12
  return {
    h24,
    minute: m,
    formatted: `${String(h12).padStart(2, '0')}:${String(m).padStart(2, '0')} ${period}`,
    formatted24: `${String(h24).padStart(2, '0')}:${String(m).padStart(2, '0')}`
  }
}

export function calculatePrayerTimes({
  date = new Date(),
  lat,
  lng,
  tzOffsetHours,
  methodKey = 'karachi',
  asrKey = 'hanafi'
}) {
  const method = CALC_METHODS.find((m) => m.key === methodKey) || CALC_METHODS[0]
  const asr = ASR_JURISTICS.find((a) => a.key === asrKey) || ASR_JURISTICS[0]

  const tz =
    typeof tzOffsetHours === 'number' && !Number.isNaN(tzOffsetHours)
      ? tzOffsetHours
      : -date.getTimezoneOffset() / 60

  const jd = julianDate(date.getFullYear(), date.getMonth() + 1, date.getDate()) - lng / (15 * 24)

  let fajr = sunAngleTime(jd, lat, method.fajr, 5 / 24, 'ccw')
  let sunrise = sunAngleTime(jd, lat, 0.833, 6 / 24, 'ccw')
  let dhuhr = midDay(jd, 12 / 24)
  let asrT = asrTime(jd, lat, asr.factor, 13 / 24)
  let maghrib = sunAngleTime(jd, lat, 0.833, 18 / 24, 'cw')
  let isha = method.ishaMin
    ? maghrib + method.ishaMin / 60
    : sunAngleTime(jd, lat, method.isha, 18 / 24, 'cw')

  // Second pass refinement
  fajr = sunAngleTime(jd, lat, method.fajr, fajr / 24, 'ccw')
  sunrise = sunAngleTime(jd, lat, 0.833, sunrise / 24, 'ccw')
  dhuhr = midDay(jd, dhuhr / 24)
  asrT = asrTime(jd, lat, asr.factor, asrT / 24)
  maghrib = sunAngleTime(jd, lat, 0.833, maghrib / 24, 'cw')
  isha = method.ishaMin
    ? maghrib + method.ishaMin / 60
    : sunAngleTime(jd, lat, method.isha, isha / 24, 'cw')

  const shift = tz - lng / 15
  const raw = {
    fajr: fajr + shift,
    sunrise: sunrise + shift,
    dhuhr: dhuhr + shift + 2 / 60, // +2 min precaution after zawal
    asr: asrT + shift,
    maghrib: maghrib + shift + 1 / 60,
    isha: isha + shift
  }

  return [
    { key: 'fajr', name_ur: 'فجر', name_en: 'Fajr', icon: 'pi pi-moon', alertable: true, ...formatTime12h(raw.fajr) },
    { key: 'sunrise', name_ur: 'طلوعِ آفتاب', name_en: 'Sunrise', icon: 'pi pi-sun', alertable: false, ...formatTime12h(raw.sunrise) },
    { key: 'dhuhr', name_ur: 'ظہر', name_en: 'Dhuhr', icon: 'pi pi-sun', alertable: true, ...formatTime12h(raw.dhuhr) },
    { key: 'asr', name_ur: 'عصر', name_en: 'Asr', icon: 'pi pi-cloud', alertable: true, ...formatTime12h(raw.asr) },
    { key: 'maghrib', name_ur: 'مغرب', name_en: 'Maghrib', icon: 'pi pi-sparkles', alertable: true, ...formatTime12h(raw.maghrib) },
    { key: 'isha', name_ur: 'عشاء', name_en: 'Isha', icon: 'pi pi-star', alertable: true, ...formatTime12h(raw.isha) }
  ]
}

// Offline Last-Third of the Night (Tahajjud) window between Maghrib and Fajr
export function calculateTahajjudWindow(prayersList) {
  const fajr = prayersList.find((p) => p.key === 'fajr')
  const maghrib = prayersList.find((p) => p.key === 'maghrib')
  if (!fajr || !maghrib) return null

  const maghribMins = maghrib.h24 * 60 + maghrib.minute
  const fajrMins = fajr.h24 * 60 + fajr.minute
  const nightMins = (24 * 60 - maghribMins) + fajrMins
  const tahajjudStartMins = (maghribMins + Math.round((nightMins * 2) / 3)) % (24 * 60)

  const start = formatTime12h(tahajjudStartMins / 60)
  return {
    startFormatted: start.formatted,
    endFormatted: fajr.formatted,
    nightHours: (nightMins / 60).toFixed(1)
  }
}
