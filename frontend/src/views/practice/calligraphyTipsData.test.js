import { describe, expect, it } from 'vitest'
import { CALLIGRAPHY_TIPS_MAP, resolveCalligraphyTips } from './calligraphyTipsData'

describe('calligraphyTipsData', () => {
  it('contains 100 characters for Ouyang Xun and 100 for Wang Xizhi', () => {
    expect(Object.keys(CALLIGRAPHY_TIPS_MAP.ouyang_xun_regular_100_beta)).toHaveLength(100)
    expect(Object.keys(CALLIGRAPHY_TIPS_MAP.wang_xizhi_running_100_beta)).toHaveLength(100)
    expect(Object.keys(CALLIGRAPHY_TIPS_MAP.common).length).toBeGreaterThanOrEqual(10)
  })

  it('resolves tailored tips for Ouyang Xun regular script characters', () => {
    const tipsWan = resolveCalligraphyTips({
      courseId: 'ouyang_xun_regular_100_beta',
      targetChar: '万',
    })
    expect(tipsWan).toHaveLength(3)
    expect(tipsWan[0]).toContain('横')

    const tipsShang = resolveCalligraphyTips({
      styleId: 'ouyang_xun_regular_calli_tongji_beta',
      targetChar: '上',
    })
    expect(tipsShang).toHaveLength(3)
  })

  it('resolves tailored tips for Wang Xizhi running script characters', () => {
    const tipsYu = resolveCalligraphyTips({
      courseId: 'wang_xizhi_running_100_beta',
      targetChar: '与',
    })
    expect(tipsYu).toHaveLength(3)
    expect(tipsYu[0] + tipsYu[1] + tipsYu[2]).toContain('王')
  })

  it('resolves common characters fallback', () => {
    const tipsYong = resolveCalligraphyTips({ targetChar: '永' })
    expect(tipsYong).toHaveLength(3)
  })

  it('returns null for empty target char or unknown character', () => {
    expect(resolveCalligraphyTips({})).toBeNull()
    expect(resolveCalligraphyTips({ targetChar: '🤖' })).toBeNull()
  })
})
