// Backend reference (ES module; adapt to your stack).  repeat ALL frontend rules. Never trust the client. Inputs must be strings; do not trim or coerce.
// Format checks only; they do not prove account existence or ownership (Finance verifies separately).
const CBE = /^1000\d{9}$/
const PHONE = { ETHIO_TELECOM: /^09\d{8}$/, SAFARICOM: /^07\d{8}$/ }
function validateRegistration({ network, phone, bankAccountNumber }) {
  if (!Object.prototype.hasOwnProperty.call(PHONE, network)) return { status: 422, code: 'NETWORK_INVALID' }
  if (typeof phone !== 'string' || !PHONE[network].test(phone)) return { status: 422, code: 'PHONE_INVALID' }
  if (typeof bankAccountNumber !== 'string' || !CBE.test(bankAccountNumber)) return { status: 422, code: 'BANK_INVALID' }
  return null // valid: persist phone and bankAccountNumber as strings (e.g. VARCHAR/TEXT), never integers
}
export { validateRegistration }
