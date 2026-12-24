/**
 * The status hue → chip color pair (the 2026-12-02 RCP look, 字体默认黑): the
 * background carries the hue and the label ink stays the default black.
 * Rounds 3+4 settled EVERY hue one step down at the `*BgHover` pastel — the
 * solid fills read too dark under the black label — with the solid hue token
 * kept as the pair's accent half for the check-glyph/border ink. Mirrors the
 * registration/worklist local copies (they migrate to this module later).
 */
export function hueChipColors(hue: string | null | undefined, token: {
  colorPrimaryBgHover: string; colorPrimary: string; colorSuccessBgHover: string; colorSuccess: string;
  colorWarningBgHover: string; colorWarning: string; colorErrorBgHover: string; colorError: string;
  colorFillSecondary: string; colorTextTertiary: string;
}) {
  if (hue === 'blue') return { background: token.colorPrimaryBgHover, color: token.colorPrimary }
  if (hue === 'green') return { background: token.colorSuccessBgHover, color: token.colorSuccess }
  if (hue === 'amber') return { background: token.colorWarningBgHover, color: token.colorWarning }
  if (hue === 'red') return { background: token.colorErrorBgHover, color: token.colorError }
  return { background: token.colorFillSecondary, color: token.colorTextTertiary }
}
