/// <reference types="vitest/config" />
import path from 'node:path'
import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  // Direct-service preview override (web-app-shell spec): VITE_API_ENTRY_URL retargets
  // the /api/v1 proxy. Vite does NOT inject .env files into process.env for this config
  // file itself, so load them explicitly - .env.local (gitignored) then works without a
  // shell export (the former process.env-only read silently kept the :80 default and
  // surfaced as proxy 500s when no nginx entry was listening).
  const env = loadEnv(mode, process.cwd(), 'VITE_')
  return {
  // Backend-first (change frontend-backend-first, user ruling 2026-11-05):
  // no dev-server mock layer exists - /api/v1 always falls through the proxy
  // to the real unified entry (nginx :80) and pages render REAL backend data,
  // failing as-is (transport B0001) when the entry is unreachable. The former
  // VITE_USE_MOCK switch died with the mock plugin it gated.
  plugins: [react()],
  resolve: {
    alias: {
      '@': path.resolve(__dirname, 'src'),
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
  },
  build: {
    rollupOptions: {
      output: {
        // Department route modules are lazy chunks whose source file is
        // `src/pages/<department>/index.tsx`, so Rollup would name them all
        // `index-*.js`. Derive the department folder name into the output path
        // so the build log visibly proves one separate chunk per department
        // (tasks 5.3/5.5 evidence). All other chunks keep the default layout.
        chunkFileNames: (chunk) => {
          const department = /src[/\\]pages[/\\]([^/\\]+)[/\\]/.exec(
            chunk.facadeModuleId ?? '',
          )?.[1]
          return department
            ? `assets/pages/${department}/[name]-[hash].js`
            : 'assets/[name]-[hash].js'
        },
      },
    },
  },
  server: {
    // Default dev-server port 1573 (user request 2026-11-04; vite bumps to
    // the next free port when 1573 is taken). The /api/v1 proxy below is
    // unaffected - it is port-agnostic on the dev-server side.
    port: 1573,
    proxy: {
      // patient-domain 5.1: /api/v1/patient/** belongs to lumen-patient. In
      // production the unified nginx entry path-routes it there; with no local
      // nginx this MORE-SPECIFIC rule (must precede /api/v1) mirrors that
      // routing for the two-service dev reality. Default = the coordination
      // port table's patient row (8082); VITE_PATIENT_ENTRY_URL overrides.
      '/api/v1/patient': {
        target: env.VITE_PATIENT_ENTRY_URL ?? 'http://localhost:8082',
        changeOrigin: true,
      },
      // us-station 2026-11-24: /api/v1/us/** belongs to lumen-us (port-table row
      // 8083) - same no-local-nginx direct-service routing as the patient rule
      // above, now that this machine runs a third backend service.
      // VITE_US_ENTRY_URL overrides.
      '/api/v1/us': {
        target: env.VITE_US_ENTRY_URL ?? 'http://localhost:8083',
        changeOrigin: true,
      },
      // endo-station 2026-12-28: /api/v1/endo/** belongs to lumen-endo (port-table
      // row 8084) - the same no-local-nginx direct-service routing as the patient
      // and us rules above. VITE_ENDO_ENTRY_URL overrides.
      '/api/v1/endo': {
        target: env.VITE_ENDO_ENTRY_URL ?? 'http://localhost:8084',
        changeOrigin: true,
      },
      // Capture/report image bytes ride the framework's anonymous /profile/**
      // static mapping on EACH department host. The bare /profile segment is the
      // org-logo unified-entry rule below (system-owned); the CAPTURES prefix is
      // narrowed to the department host - /profile/<dep>/** is the namespace-split
      // proposal still to come. VITE_PROFILE_CAPTURES_ENTRY_URL overrides.
      '/profile/captures': {
        target: env.VITE_PROFILE_CAPTURES_ENTRY_URL ?? 'http://localhost:8084',
        changeOrigin: true,
      },
      // Unified API entry (design D3): /api/v1 goes to the nginx entry on port 80
      // per openspec/coordination/init-project-skeleton.md's port table - there is
      // no Java gateway. Override the target with VITE_API_ENTRY_URL; no service
      // port is ever hard-coded here.
      '/api/v1': {
        target: env.VITE_API_ENTRY_URL ?? 'http://localhost:80',
        changeOrigin: true,
      },
      // Static upload read-back (org-logo-upload-web, spec `web-app-shell` § Unified
      // API Entry Boundary): /profile/** is the ONE sanctioned segment outside /api/v1
      // - the SAME unified-entry target serves stored upload paths (org logo tiles)
      // same-origin. VITE_API_ENTRY_URL retargets it identically.
      '/profile': {
        target: env.VITE_API_ENTRY_URL ?? 'http://localhost:80',
        changeOrigin: true,
      },
    },
  },
}
})
