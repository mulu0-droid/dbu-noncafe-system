import { describe, expect, it } from 'vitest'
import { cbeAccountError as cbe, phoneError as ph } from '../src/validation'
describe('CBE account (format only)', () => {
  it.each([['1000123456789', null], ['1000000000000', null], ['', 'val.cbe.required'], ['100012345678', 'val.cbe.length'], ['10001234567890', 'val.cbe.length'], ['2000123456789', 'val.cbe.prefix'], ['1000 23456789', 'val.cbe.digits'], ['1000-23456789', 'val.cbe.digits'], ['１０００１２３４５６７８９', 'val.cbe.digits']])('%s -> %s', (v, r) => expect(cbe(v)).toBe(r)) })
describe('phone by network', () => {
  it.each([['0911223344', 'ETHIO_TELECOM', null], ['0711223344', 'SAFARICOM', null], ['0711223344', 'ETHIO_TELECOM', 'val.phone.prefix.ETHIO_TELECOM'], ['0911223344', 'SAFARICOM', 'val.phone.prefix.SAFARICOM'],
    ['091122334', 'ETHIO_TELECOM', 'val.phone.length'], ['09112233445', 'ETHIO_TELECOM', 'val.phone.length'], ['+251911223344', 'ETHIO_TELECOM', 'val.phone.digits'], ['', 'ETHIO_TELECOM', 'val.phone.required'], ['0811223344', '', 'val.phone.prefixAny'], ['0911223344', '', null]] as const)('%s on %s -> %s', (v, n, r) => expect(ph(v, n as any)).toBe(r)) })
