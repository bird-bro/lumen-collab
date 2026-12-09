/*
 * print-renderer.js - the single-source print pipeline layout script (design D1;
 * report-print-pipeline spec). Ported from docs/prototypes/print-template-settings.html
 * (the user-approved reference implementation): three-layer page model (repeating
 * header / flowing body / bottom pendant), block-measured greedy pagination, image
 * grid 1-4 per row auto, measure tables 1-3 inline groups (column order
 * 名称/测量值/参考范围/单位), patient-strip field flow with row breaks, condensed
 * continuation header, signature pendant, three-segment footer.
 *
 * The layout core below is PURE ES5.1 (no DOM, no ES6) so the Java golden test
 * drives it through Nashorn; the DOM wiring at the bottom runs only in a browser.
 * Everything reads the payload defensively - a missing knob degrades to the
 * built-in default, an empty value renders NOTHING (the no-data-no-display rule).
 */
var __PRINT_ROOT__ = typeof window !== 'undefined' ? window : this;

(function () {
  'use strict';

  var MM_TO_PX = 3.7795;
  var PAGE_HEIGHT_MM = 296.5;

  /* ===== the fixed patient-strip field set (spec exam-setting) ===== */
  var FIELD_LABELS = {
    name: '姓名', genderAge: '性别年龄', imgno: '影像号', accno: '检查号',
    room: '检查室', device: '设备', applydoc: '申请医生', diag: '临床诊断',
    examitem: '检查项目'
  };

  /* ===== defensive readers ===== */
  function str(v) {
    if (v === null || v === undefined) { return ''; }
    if (typeof v === 'string') { return v; }
    if (typeof v === 'number' && isFinite(v)) { return String(v); }
    if (typeof v === 'boolean') { return String(v); }
    return '';
  }
  function num(v, d) {
    var n = typeof v === 'number' ? v : parseFloat(v);
    return (typeof n === 'number' && isFinite(n)) ? n : d;
  }
  function clampNum(v, min, max, d) {
    var n = num(v, d);
    return Math.max(min, Math.min(max, n));
  }
  function bool(v, d) { return typeof v === 'boolean' ? v : d; }
  function obj(v) { return (v && typeof v === 'object') ? v : {}; }
  function arr(v) { return (v && typeof v.length === 'number') ? v : []; }
  function align(v, d) {
    return (v === 'left' || v === 'center' || v === 'right') ? v : d;
  }
  function esc(s) {
    s = str(s);
    return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  }
  function escAttr(s) { return esc(s).replace(/"/g, '&quot;'); }

  function isFieldKey(k) {
    for (var key in FIELD_LABELS) { if (FIELD_LABELS.hasOwnProperty(key) && key === k) { return true; } }
    return false;
  }

  /* The built-in strip flow: identity rows, context rows, the exam-item row. */
  function defaultFlow() {
    var flow = [];
    function f(k) { flow.push({ key: k, show: true }); }
    function b() { flow.push({ break: true }); }
    f('name'); f('genderAge'); f('imgno'); f('accno'); b();
    f('room'); f('device'); f('applydoc'); f('diag'); b();
    f('examitem');
    return flow;
  }

  /* Sanitizes a stored flow: fixed-set field entries + break markers only. */
  function sanitizeFlow(fields) {
    var src = arr(fields);
    if (!src.length) { return defaultFlow(); }
    var out = [];
    for (var i = 0; i < src.length; i++) {
      var e = obj(src[i]);
      if (e.break === true) { out.push({ break: true }); }
      else if (isFieldKey(str(e.key))) {
        out.push({ key: str(e.key), show: e.show !== false });
      }
    }
    var hasField = false;
    for (var j = 0; j < out.length; j++) { if (out[j].key) { hasField = true; } }
    return hasField ? out : defaultFlow();
  }

  /* ===== effective config: every knob resolved to a usable value ===== */
  function effCfg(cfg) {
    cfg = obj(cfg);
    var page = obj(cfg.page), header = obj(cfg.header), sections = obj(cfg.sections);
    var strip = obj(cfg.strip), image = obj(cfg.image), measure = obj(cfg.measure);
    var fonts = obj(cfg.fonts), footer = obj(cfg.footer);
    var margins = arr(page.margins);
    if (margins.length !== 4) { margins = [15, 15, 15, 18]; }
    return {
      title: str(header.title),
      titleAlign: align(header.titleAlign, 'center'),
      hosp: str(header.hospitalName),
      qr: bool(header.qr, true),
      margins: [clampNum(margins[0], 0, 50, 15), clampNum(margins[1], 0, 50, 15),
                clampNum(margins[2], 0, 50, 15), clampNum(margins[3], 0, 50, 18)],
      sec: {
        strip: bool(sections.strip, true), imgs: bool(sections.imgs, true),
        measure: bool(sections.measure, true), finding: bool(sections.finding, true),
        impression: bool(sections.impression, true), crit: bool(sections.crit, true),
        sign: bool(sections.sign, true), condensed: bool(sections.condensed, true)
      },
      stripFontSize: clampNum(strip.fontSize, 9, 24, 14),
      stripAlign: align(strip.align, 'left'),
      flow: sanitizeFlow(strip.fields),
      singleImgW: clampNum(image.singleWidthPct, 40, 100, 60),
      imgAlign: align(image.align, 'center'),
      groups: clampNum(measure.groupCount, 1, 3, 2),
      fs: {
        imgs: clampNum(fonts.imgs, 9, 24, 14),
        measure: clampNum(fonts.measure, 9, 24, 13),
        finding: clampNum(fonts.finding, 9, 24, 14),
        impression: clampNum(fonts.impression, 9, 24, 14),
        sign: clampNum(fonts.sign, 9, 24, 13)
      },
      findingAlign: align(fonts.findingAlign, 'left'),
      impressionAlign: align(fonts.impressionAlign, 'left'),
      note: str(footer.note)
    };
  }

  function contentWidthPx(eff) {
    return Math.max(80, Math.floor((210 - eff.margins[0] - eff.margins[2]) * MM_TO_PX));
  }
  function pageHeightPx() { return Math.floor(PAGE_HEIGHT_MM * MM_TO_PX); }

  /* ===== patient strip: the field flow renders as segment rows ===== */
  function fieldHtml(key, ps) {
    if (key === 'genderAge') {
      var parts = [];
      if (str(ps.gender)) { parts.push('<strong>性别：</strong>' + esc(str(ps.gender))); }
      if (str(ps.age)) { parts.push('<strong>年龄：</strong>' + esc(str(ps.age))); }
      return parts.join('　');
    }
    var v = str(ps[key]);
    return v ? '<strong>' + FIELD_LABELS[key] + '：</strong>' + esc(v) : '';
  }

  /* Segment rows: breaks split the flow; a segment with no visible field renders no row. */
  function stripRows(eff, ps) {
    var rows = [], cur = [];
    function flush() { if (cur.length) { rows.push(cur.join('　')); cur = []; } }
    for (var i = 0; i < eff.flow.length; i++) {
      var it = eff.flow[i];
      if (it.break) { flush(); }
      else {
        var html = fieldHtml(it.key, ps);
        if (html) { cur.push(html); }
      }
    }
    flush();
    return rows;
  }

  /* ===== image grid: rows of at most 4, cells divide evenly, single = configured width ===== */
  function imageRowBlocks(eff, images) {
    var imgs = arr(images);
    var blocks = [];
    var i = 0, seq = 0;
    var contentW = contentWidthPx(eff);
    while (i < imgs.length) {
      var n = Math.min(4, imgs.length - i);
      var cells = '';
      for (var c = 0; c < n; c++) {
        seq++;
        var im = obj(imgs[i + c]);
        var src = str(im.dataUri) || str(im.url);
        var style = n === 1
          ? 'width:' + eff.singleImgW + '%;flex:0 0 auto;'
          : 'width:' + (100 / n) + '%;';
        cells += '<div class="pp-img" style="' + style + '"><span class="no">图 ' + seq
          + '</span>' + (src ? '<img src="' + escAttr(src) + '"/>' : '') + '</div>';
      }
      blocks.push({ kind: 'imgs', images: n, est: imgsEst(eff, contentW, n),
        html: '<div class="pp-imgs" style="justify-content:' + eff.imgAlign + '">'
          + cells + '</div>' });
      i += n;
    }
    return blocks;
  }

  /* ===== measure table: FIXED column order 名称/测量值/参考范围/单位, unit LAST ===== */
  function measureTableHtml(groups, measures) {
    var g = clampNum(groups, 1, 3, 2);
    var head = '';
    for (var h = 0; h < g; h++) {
      head += '<th>名称</th><th>测量值</th><th>参考范围</th><th>单位</th>';
    }
    var body = '';
    for (var i = 0; i < measures.length; i += g) {
      var count = Math.min(g, measures.length - i);
      var row = '';
      for (var c = 0; c < count; c++) {
        var m = obj(measures[i + c]);
        row += '<td>' + esc(str(m.name) || str(m.code)) + '</td>'
          + '<td class="' + (m.overRange ? 'pp-red' : '') + '">' + esc(str(m.value)) + '</td>'
          + '<td>' + esc(str(m.normal)) + '</td>'
          + '<td>' + esc(str(m.unit)) + '</td>';
      }
      for (var p = count; p < g; p++) { row += '<td></td><td></td><td></td><td></td>'; }
      body += '<tr>' + row + '</tr>';
    }
    return '<table class="pp-tb"><tr>' + head + '</tr>' + body + '</table>';
  }

  /* ===== estimators: the pure block-height heuristic (DOM measurement overrides) ===== */
  function charsPerLine(contentW, fontSize) {
    return Math.max(6, Math.floor(contentW / fontSize));
  }

  function stripEst(rows, fontSize) {
    return rows.length * Math.ceil(fontSize * 1.5) + 16;
  }
  function imgsEst(eff, contentW, countInRow) {
    var cellW = countInRow === 1
      ? contentW * eff.singleImgW / 100
      : contentW / countInRow;
    return Math.floor(cellW * 0.75) + 5;
  }
  function measureEst(dataRows) {
    return 12 + 19 + (dataRows + 1) * 21 + 2;
  }
  function textEst(text, fontSize, contentW) {
    var lineH = Math.ceil(fontSize * 1.7);
    var cpl = charsPerLine(contentW, fontSize);
    var lines = Math.ceil((str(text).length + 7) / cpl);
    return lines * lineH + 20;
  }

  /* Long prose splits across pages line-wise so text continues mid-paragraph
     and nothing clips (pipeline spec: block = a paragraph LINE). */
  function textBlocks(kind, label, text, eff, contentW, budget) {
    if (!str(text)) { return []; }
    var fontSize = kind === 'finding' ? eff.fs.finding : eff.fs.impression;
    var alignCss = kind === 'finding' ? eff.findingAlign : eff.impressionAlign;
    var style = 'text-align:' + alignCss + ';font-size:' + fontSize + 'px;';
    var lineH = Math.ceil(fontSize * 1.7);
    var cpl = charsPerLine(contentW, fontSize);
    var whole = textBlocksWhole(kind, label, str(text), style, fontSize, contentW);
    if (!budget || whole.est <= budget) { return [whole]; }
    var charsPerChunk = Math.max(1, Math.floor(budget / lineH)) * cpl;
    var out = [];
    var rest = str(text);
    var first = true;
    while (rest.length > 0) {
      var take = first ? Math.max(1, charsPerChunk - 7) : charsPerChunk;
      var chunk = rest.slice(0, take);
      rest = rest.slice(take);
      var html = '<div class="pp-sec pp-body-txt" style="' + style + '">'
        + (first ? '<b>' + label + '</b>' : '') + esc(chunk) + '</div>';
      out.push({ kind: kind, est: Math.ceil(chunk.length / cpl) * lineH + 8, html: html });
      first = false;
    }
    return out;
  }

  function textBlocksWhole(kind, label, text, style, fontSize, contentW) {
    var html = '<div class="pp-sec pp-body-txt" style="' + style + '"><b>' + label
      + '</b>' + esc(text) + '</div>';
    return { kind: kind, est: textEst(text, fontSize, contentW), html: html };
  }

  /* ===== the block stream: strip → image rows → measure sections → finding →
           impression → critical-value mark (the fixed skeleton order) ===== */
  function buildBlocks(eff, report, budget) {
    var contentW = contentWidthPx(eff);
    var ps = obj(report.patientStrip);
    var content = obj(report.content);
    var blocks = [];

    if (eff.sec.strip) {
      var rows = stripRows(eff, ps);
      if (rows.length) {
        blocks.push({ kind: 'strip', est: stripEst(rows, eff.stripFontSize),
          html: '<div class="pp-strip" style="text-align:' + eff.stripAlign
            + ';font-size:' + eff.stripFontSize + 'px">'
            + rows.map(function (r) { return '<div class="pp-strip-row">' + r + '</div>'; }).join('')
            + '</div>' });
      }
    }
    if (eff.sec.imgs) {
      blocks = blocks.concat(imageRowBlocks(eff, arr(report.images)));
    }
    if (eff.sec.measure) {
      var secs = arr(content.sections);
      for (var i = 0; i < secs.length; i++) {
        var sec = obj(secs[i]);
        var ms = arr(sec.measures);
        if (!ms.length) { continue; }
        blocks.push({ kind: 'measure', est: measureEst(Math.ceil(ms.length / eff.groups)),
          html: '<div class="pp-sec" style="font-size:' + eff.fs.measure + 'px">'
            + '<div class="pp-seccap">' + esc(str(sec.name)) + '</div>'
            + measureTableHtml(eff.groups, ms) + '</div>' });
      }
    }
    if (eff.sec.finding) {
      blocks = blocks.concat(textBlocks('finding', '影像学所见：', str(content.findings),
        eff, contentW, budget));
    }
    if (eff.sec.impression) {
      blocks = blocks.concat(textBlocks('impression', '影像学意见：', str(content.impression),
        eff, contentW, budget));
    }
    if (eff.sec.crit && str(report.critical)) {
      blocks.push({ kind: 'crit', est: 39,
        html: '<div class="pp-crit">' + esc(str(report.critical)) + '</div>' });
    }
    return blocks;
  }

  /* ===== greedy pagination: a block moves whole when it does not fit ===== */
  function packPages(blocks, budget) {
    var limit = num(budget, 600);
    if (!(limit > 0)) { limit = 600; }
    var pages = [], cur = [], used = 0;
    for (var i = 0; i < blocks.length; i++) {
      var b = blocks[i];
      var h = num(b.hgt, 0) || num(b.est, 0);
      if (used + h > limit && cur.length) { pages.push(cur); cur = []; used = 0; }
      cur.push(b);
      used += h;
    }
    if (cur.length) { pages.push(cur); }
    return pages;
  }

  /* ===== headers ===== */
  function firstHeaderHtml(eff) {
    var qr = eff.qr ? '<div class="pp-qr">二维码</div>' : '';
    return '<div class="pp-head"><div style="text-align:' + eff.titleAlign + ';flex:1">'
      + '<div class="pp-title">' + esc(eff.title) + '</div>'
      + (eff.hosp ? '<div class="pp-hosp">' + esc(eff.hosp) + '</div>' : '')
      + '</div>' + qr + '</div>';
  }

  /* The condensed continuation line: EXACTLY five fixed fields, config-independent. */
  function condensedHeaderHtml(eff, ps) {
    var line = '';
    if (eff.sec.condensed) {
      var parts = [];
      var add = function (label, v) {
        if (str(v)) { parts.push('<strong>' + label + '：</strong>' + esc(str(v))); }
      };
      add('姓名', ps.name); add('性别', ps.gender); add('年龄', ps.age);
      add('影像号', ps.imgno); add('检查号', ps.accno);
      line = parts.length ? '<div class="pp-cond-line">' + parts.join('　') + '</div>' : '';
    }
    return '<div class="pp-cond-head"><div class="pp-cond-title" style="text-align:'
      + eff.titleAlign + '">' + esc(eff.title) + '</div>' + line + '</div>';
  }

  /* ===== pendants ===== */
  function signHtml(eff, report) {
    var sign = obj(report.signing);
    var parts = [];
    if (str(sign.reportDoctor)) { parts.push('<span>报告医师：' + esc(str(sign.reportDoctor)) + '</span>'); }
    if (str(sign.recordDoctor)) { parts.push('<span>记录医生：' + esc(str(sign.recordDoctor)) + '</span>'); }
    if (str(sign.reportTime)) { parts.push('<span>报告时间：' + esc(str(sign.reportTime)) + '</span>'); }
    return parts.length ? '<div class="pp-sign" style="font-size:' + eff.fs.sign + 'px">'
      + parts.join('') + '</div>' : '';
  }

  function footerHtml(eff, report, index, pageCount) {
    var t = str(report.printTime);
    return '<div class="pp-foot"><span class="l">'
      + (t ? '打印时间 ' + esc(t) : '')
      + '</span><span class="c">第 ' + index + ' 页 / 共 ' + pageCount + ' 页</span>'
      + '<span class="r">' + esc(eff.note) + '</span></div>';
  }

  /* ===== the pure model (Nashorn-testable; stringify-safe) ===== */
  function renderModel(cfg, report, budget) {
    var eff = effCfg(cfg);
    report = obj(report);
    var ps = obj(report.patientStrip);
    var blocks = buildBlocks(eff, report, budget);
    var pages = packPages(blocks, budget);
    var total = pages.length || 1;
    var firstHeader = firstHeaderHtml(eff);
    var out = [];
    for (var i = 0; i < total; i++) {
      var pg = pages[i] || [];
      out.push({
        index: i + 1,
        pageCount: total,
        headerKind: i === 0 ? 'first' : 'condensed',
        headerHtml: i === 0 ? firstHeader : condensedHeaderHtml(eff, ps),
        bodyHtml: pg.map(function (b) { return b.html; }).join(''),
        signHtml: eff.sec.sign ? signHtml(eff, report) : '',
        footerHtml: footerHtml(eff, report, i + 1, total)
      });
    }
    return { pageCount: total, pages: out };
  }

  /* ===== DOM wiring (browsers only - the Nashorn golden test never reaches here) ===== */
  function pageHtml(eff, pg, i, total, ps, report) {
    var header = i === 0 ? firstHeaderHtml(eff) : condensedHeaderHtml(eff, ps);
    var body = pg.map(function (b) { return b.html; }).join('');
    return '<div class="pp-page" style="padding:' + eff.margins[1] + 'mm ' + eff.margins[2]
      + 'mm ' + eff.margins[3] + 'mm ' + eff.margins[0] + 'mm">' + header
      + '<div class="pp-body">' + body + '</div>'
      + '<div class="pp-pendant">'
      + (eff.sec.sign ? signHtml(eff, report) : '')
      + footerHtml(eff, report, i + 1, total)
      + '</div></div>';
  }

  function renderDom(data) {
    var eff = effCfg(obj(data && data.config));
    var report = obj(data && data.report);
    var ps = obj(report.patientStrip);
    var root = document.getElementById('print-root');
    if (!root) { return; }

    var contentW = contentWidthPx(eff);
    var meas = document.createElement('div');
    meas.style.cssText = 'position:absolute;left:-9999px;top:0;width:' + contentW
      + 'px;visibility:hidden';
    document.body.appendChild(meas);
    function measure(html) {
      meas.innerHTML = html;
      return meas.firstChild ? meas.firstChild.offsetHeight : 0;
    }

    var headerH = measure(firstHeaderHtml(eff)) + 2;
    var pendantH = measure('<div class="pp-pendant">' + (eff.sec.sign ? signHtml(eff, report) : '')
      + footerHtml(eff, report, 1, 1) + '</div>');
    var budget = Math.max(120, pageHeightPx()
      - Math.floor(eff.margins[1] * MM_TO_PX) - Math.floor(eff.margins[3] * MM_TO_PX)
      - headerH - pendantH - 8);

    var blocks = buildBlocks(eff, report, budget);
    for (var i = 0; i < blocks.length; i++) {
      var real = measure(blocks[i].html);
      blocks[i].hgt = real > 0 ? real : blocks[i].est;
    }
    var pages = packPages(blocks, budget);
    var total = pages.length || 1;
    var html = '';
    for (var p = 0; p < total; p++) {
      html += pageHtml(eff, pages[p] || [], p, total, ps, report);
    }
    root.innerHTML = html;
    meas.parentNode.removeChild(meas);
  }

  function boot() {
    if (typeof window === 'undefined' || !window.__PRINT_DATA__) { return; }
    renderDom(window.__PRINT_DATA__);
  }

  __PRINT_ROOT__.PrintRenderer = {
    version: 1,
    FIELD_LABELS: FIELD_LABELS,
    defaultFlow: defaultFlow,
    effCfg: effCfg,
    stripRows: stripRows,
    imageRowBlocks: imageRowBlocks,
    measureTableHtml: measureTableHtml,
    buildBlocks: buildBlocks,
    packPages: packPages,
    renderModel: renderModel,
    render: renderDom
  };

  if (typeof document !== 'undefined' && document.getElementById
      && typeof window !== 'undefined' && window.addEventListener) {
    boot();
    window.addEventListener('message', function (e) {
      var d = e && e.data;
      if (d && d.type === 'lumen:print-data') { renderDom(d); }
    });
  }
})();
