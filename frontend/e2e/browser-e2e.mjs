// Optional real-browser check against `npm run build && npm run preview -- --port 4173` (mock mode).
// Needs: npm i --no-save puppeteer-core @sparticuz/chromium (any Chromium works via executablePath).
import chromium from '@sparticuz/chromium'; import puppeteer from 'puppeteer-core'
const BASE = 'http://localhost:4173'; const out = []; const log = (n, ok, d = '') => { out.push({ n, ok }); console.log(`${ok ? 'PASS' : 'FAIL'}  ${n}${d ? '  — ' + d : ''}`) }
const b = await puppeteer.launch({ args: chromium.args, executablePath: await chromium.executablePath(), headless: 'shell' })
const sleep = ms => new Promise(r => setTimeout(r, ms))
const fonts = []
async function page(w, h = 900) { const p = await b.newPage(); await p.setViewport({ width: w, height: h }); p.on('response', r => { if (/ethiopic.*woff2?/.test(r.url())) fonts.push(r.url().split('/').pop()) }); return p }
const txt = (p, t) => p.waitForFunction(s => document.body.innerText.includes(s), { timeout: 8000 }, t)
const click = async (p, label) => { const h = await p.evaluateHandle(l => [...document.querySelectorAll('button,a')].find(e => e.innerText.trim() === l && !e.disabled && e.offsetParent !== null), label); if (!h.asElement()) throw new Error('no button ' + label); await h.asElement().click() }
const fillId = async (p, id) => { await p.waitForSelector('input[autocomplete=off]'); await p.type('input[autocomplete=off]', id) }

// ---- Real-browser login flow (production build, mock mode) ----
{ const p = await page(1280); const paths = []; p.on('framenavigated', f => { if (f === p.mainFrame()) paths.push(new URL(f.url()).pathname) })
  await p.goto(BASE + '/identify'); await fillId(p, 'DBU1400001'); await click(p, 'Continue'); await p.waitForSelector('#otp'); await p.type('#otp', '123456'); await click(p, 'Verify')
  await txt(p, 'Eligibility check'); await sleep(1500)
  log('E1 verify -> eligibility, no bounce (real Chromium, prod build)', new URL(p.url()).pathname === '/eligibility', 'path trail: ' + [...new Set(paths)].join(' -> '))
  await p.reload(); await txt(p, 'Eligibility check'); log('E2 refresh /eligibility keeps session', new URL(p.url()).pathname === '/eligibility')
  await p.goBack().catch(() => {}); await sleep(600); log('E3 back button does not expose ID form to signed-in student', !(await p.evaluate(() => !!document.querySelector('input[autocomplete=off]'))))
  await p.goto(BASE + '/apply'); await txt(p, 'Non-cafe application'); log('E4 deep link /apply while signed in', true)
  await click(p, 'Sign out'); await sleep(800)
  await p.goto(BASE + '/dashboard'); await sleep(800); log('E5 after sign out, /dashboard is protected', new URL(p.url()).pathname === '/identify'); await p.close() }

// ---- Amharic layout across widths ----
async function overflowReport(p, label) {
  const r = await p.evaluate(() => { const bad = []; const de = document.documentElement
    if (de.scrollWidth > de.clientWidth + 1) bad.push(`PAGE scrolls horizontally (${de.scrollWidth}>${de.clientWidth})`)
    for (const e of document.querySelectorAll('button,a,label,h1,h2,h3,p,li,dd,dt,input,span')) { const cs = getComputedStyle(e); if (cs.display === 'none' || cs.visibility === 'hidden') continue
      const r = e.getBoundingClientRect(); if (!r.width) continue
      if (r.right > innerWidth + 1 || r.left < -1) bad.push(`${e.tagName} off-screen: "${(e.innerText || '').slice(0, 30)}"`)
      if (e.matches('button,a') && e.scrollWidth > e.clientWidth + 1 && cs.overflow !== 'visible') bad.push(`${e.tagName} text clipped: "${e.innerText.slice(0, 30)}"`)
      if (e.matches('button') && e.scrollHeight > e.clientHeight + 2) bad.push(`BUTTON content taller than box: "${e.innerText.slice(0, 30)}"`) }
    return bad })
  log(`L ${label}: no overflow/clipping`, r.length === 0, r.slice(0, 4).join(' | ')) }
for (const w of [375, 768, 1280]) {
  const p = await page(w, w < 500 ? 800 : 900); await p.goto(BASE + '/'); await p.evaluate(() => localStorage.setItem('dbu:lang', 'am')); await p.reload(); await txt(p, 'ምዝገባ ጀምር')
  await p.screenshot({ path: `am-landing-${w}.png`, fullPage: true }); await overflowReport(p, `AM landing @${w}`)
  await p.goto(BASE + '/identify'); await txt(p, 'ማንነትዎን ያረጋግጡ'); await fillId(p, 'DBU1400001'); await click(p, 'ቀጥል'); await p.waitForSelector('#otp'); await p.screenshot({ path: `am-otp-${w}.png` }); await overflowReport(p, `AM otp @${w}`)
  await p.type('#otp', '123456'); await click(p, 'አረጋግጥ'); await txt(p, 'የብቁነት ምርመራ'); await p.screenshot({ path: `am-elig-${w}.png` }); await overflowReport(p, `AM eligibility @${w}`)
  await click(p, 'ወደ ማመልከቻ ቀጥል'); await txt(p, 'የኖን-ካፌ ማመልከቻ'); await p.screenshot({ path: `am-apply-${w}.png`, fullPage: true }); await overflowReport(p, `AM apply form @${w}`)
  await p.click('input[type=radio][value=ETHIO_TELECOM]'); await p.type('#phone', '0911223344'); await p.type('#bankAccountNumber', '1000123456789')
  await (await p.$('#docs')).uploadFile(new URL('./doc.pdf', import.meta.url).pathname); await sleep(300); await click(p, 'ማመልከቻውን ገምግም'); await txt(p, 'ሁሉንም ነገር ያረጋግጡ'); await p.screenshot({ path: `am-review-${w}.png`, fullPage: true }); await overflowReport(p, `AM review @${w}`)
  await sleep(500); await click(p, 'ደንቦችንና ሁኔታዎችን አንብብ'); await txt(p, '1. ዓላማ'); await p.screenshot({ path: `am-terms-${w}.png` }); await overflowReport(p, `AM terms dialog @${w}`)
  if (w === 375) { const ok = await p.evaluate(async () => { await document.fonts.ready; return document.fonts.check('16px "Noto Sans Ethiopic"', 'አማርኛ') }); log('F Noto Sans Ethiopic loaded & used for Amharic', ok && fonts.length > 0, 'font files fetched: ' + [...new Set(fonts)].length) }
  await p.close() }
// English sanity at the narrowest width
{ const p = await page(375, 800); await p.goto(BASE + '/'); await txt(p, 'Start registration'); await overflowReport(p, 'EN landing @375'); await p.close() }
await b.close(); process.exit(out.some(x => !x.ok) ? 1 : 0)
