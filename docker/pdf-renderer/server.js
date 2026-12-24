// Renderer sidecar (report-print-template design D2): one route, one job -
// a fully self-contained HTML document in, PDF bytes out. No auth, no envelope:
// it is a local render worker bounded by its own timeout.
const express = require('express');
const puppeteer = require('puppeteer-core');

const app = express();
app.use(express.text({ type: 'text/html', limit: '64mb' }));
const PORT = 8765;
const TIMEOUT = parseInt(process.env.RENDER_TIMEOUT_MS || '120000', 10);

app.get('/health', (_req, res) => res.json({ ok: true }));

app.post('/render', async (req, res) => {
  if (typeof req.body !== 'string' || !req.body.trim()) {
    return res.status(400).json({ error: 'empty html body' });
  }
  let browser;
  try {
    /* puppeteer-core does NOT read the PUPPETEER_EXECUTABLE_PATH env var -
       the executable path rides explicitly (the Dockerfile pins /usr/bin/chromium) */
    browser = await puppeteer.launch({
      executablePath: process.env.PUPPETEER_EXECUTABLE_PATH || '/usr/bin/chromium',
      args: ['--no-sandbox', '--disable-dev-shm-usage'],
    });
    const page = await browser.newPage();
    page.setDefaultTimeout(TIMEOUT);
    await page.setContent(req.body, { waitUntil: 'networkidle0', timeout: TIMEOUT });
    const pdf = await page.pdf({ preferCSSPageSize: true, printBackground: true });
    res.set('Content-Type', 'application/pdf');
    res.send(pdf);
  } catch (e) {
    res.status(500).json({ error: String((e && e.message) || e) });
  } finally {
    if (browser) await browser.close();
  }
});

app.listen(PORT, () => console.log(`lumen-pdf-renderer listening on ${PORT}`));
