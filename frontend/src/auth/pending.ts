// In-memory only: never in the URL, router state, storage, or cookies. Lost on reload by design. Holds no OTP.
interface Pending { universityId: string; maskedEmail?: string; expiresInSeconds: number; resendAfterSeconds: number }
let p: Pending | null = null
export const pending = { set: (v: Pending) => { p = v }, get: () => p, clear: () => { p = null } }
