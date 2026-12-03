// Fails if fictional mock data/demo OTP ships in a production (VITE_USE_MOCK=false) build.
import { execSync } from 'node:child_process'; import { readdirSync, readFileSync, rmSync } from 'node:fs'
rmSync('dist', { recursive: true, force: true })
execSync('npx vite build', { stdio: 'ignore', env: { ...process.env, VITE_USE_MOCK: 'false', VITE_API_BASE_URL: 'https://api.example.edu/api/v1' } })
const bad = ['DBU1400001', 'Sample Student', 'mock-session', '"123456"', "'123456'", 'sample-1']; let hit = false
for (const f of readdirSync('dist/assets').filter(f => f.endsWith('.js'))) { const s = readFileSync('dist/assets/' + f, 'utf8'); for (const b of bad) if (s.includes(b)) { console.error(`FAIL: "${b}" found in ${f}`); hit = true } }
if (hit) process.exit(1); console.log('PASS: no mock data in production bundle'); rmSync('dist', { recursive: true, force: true })
