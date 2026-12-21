import { describe, expect, it } from 'vitest'
import { actionTone, formatDate, formatNumber } from './format'

describe('formatDate', () => {
  it('formats ISO dates as local calendar dates', () => {
    expect(formatDate('2026-11-05')).toBe('05 Nov 2026')
  })
  it('shows a dash for missing values', () => {
    expect(formatDate(null)).toBe('—')
  })
})

describe('formatNumber', () => {
  it('keeps integers and trims trailing zeros', () => {
    expect(formatNumber(412)).toBe('412')
    expect(formatNumber(9.0, 2)).toBe('9')
    expect(formatNumber(8.96, 2)).toBe('8.96')
  })
  it('shows a dash for null', () => {
    expect(formatNumber(null)).toBe('—')
  })
})

describe('actionTone', () => {
  it('maps protocol actions to visual tones', () => {
    expect(actionTone('START_OR_INCREASE')).toBe('up')
    expect(actionTone('REDUCE_BY_0_25')).toBe('down')
    expect(actionTone('SWITCH_TO_CALCITRIOL')).toBe('stop')
    expect(actionTone('MAINTAIN')).toBe('same')
  })
})
