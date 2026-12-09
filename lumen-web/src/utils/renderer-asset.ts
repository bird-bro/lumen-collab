/**
 * The backend renderer asset's session cache (report-print-template batch 6):
 * the asset is fetched ONCE per session and cached module-level (the
 * configurator drawer's cache promoted to a shared helper - the print view
 * route and the settings page consume the same single source). Lives OUTSIDE
 * `src/api/` on purpose: page tests mock the api module seam, and a helper
 * there would be auto-mocked away with it.
 */
import { rendererAsset } from '@/api/print-template';

let cache: string | null = null;

/** The cached asset (null before the first successful fetch). */
export function cachedPrintRenderer(): string | null {
  return cache;
}

/** Resolves the asset through the module cache (one transport call per session). */
export function loadPrintRenderer(): Promise<string> {
  if (cache) return Promise.resolve(cache);
  return rendererAsset().then((html) => {
    cache = html;
    return html;
  });
}
