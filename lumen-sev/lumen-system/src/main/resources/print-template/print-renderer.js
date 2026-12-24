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
    cardno: '就诊卡号', admissionBed: '住院号/床号',
    refunit: '申请科室', dept: '科室', reportTime: '报告时间',
    examTime: '检查时间',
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
  /* the HEAD zone line's justify-content (the config's left/center/right/
     between; absent = the built-in two-end spread) */
  function headJustify(v) {
    return v === 'left' ? 'flex-start' : v === 'center' ? 'center'
      : v === 'right' ? 'flex-end' : 'space-between';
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

  /* The 签名条 candidates (the configurator's fixed set; the doctor keys render
     name + signature image together). */
  var SIGN_FIELD_LABELS = {
    reportDoctor: '报告医生', recordDoctor: '记录医生', examDoctor: '检查医生',
    auditDoctor: '审核医生', reportTime: '报告时间', examTime: '检查时间',
    auditTime: '审核时间'
  };
  var SIGN_DEFAULT_FIELDS = ['reportDoctor', 'recordDoctor', 'reportTime'];

  /* Sanitizes the selected sign flow: candidate entries only ({key, show} -
     the 检查单信息 flow shape), selection order kept, duplicates dropped,
     hidden (show:false) entries out of the effective flow; absent/emptied =
     the built-in trio. */
  function sanitizeSignFields(list) {
    var src = arr(list), out = [];
    for (var i = 0; i < src.length; i++) {
      var e = obj(src[i]);
      var k = str(e.key);
      if (SIGN_FIELD_LABELS[k] && e.show !== false && out.indexOf(k) < 0) { out.push(k); }
    }
    return out.length ? out : SIGN_DEFAULT_FIELDS;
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

  /* Sanitizes a stored flow: fixed-set field entries + break markers only.
     Keys CLAIMED by the head/tail zone flows drop out of the grid flow. */
  function sanitizeFlow(fields, claimed) {
    claimed = claimed || {};
    var src = arr(fields);
    if (!src.length) { return defaultFlow(); }
    var out = [];
    for (var i = 0; i < src.length; i++) {
      var e = obj(src[i]);
      if (e.break === true) { out.push({ break: true }); }
      else if (isFieldKey(str(e.key)) && !claimed[str(e.key)]) {
        var fld = { key: str(e.key), show: e.show !== false };
        var w = num(e.width, 0);
        if (w >= 1 && w <= 100) { fld.width = Math.floor(w); }
        out.push(fld);
      }
    }
    var hasField = false;
    for (var j = 0; j < out.length; j++) { if (out[j].key) { hasField = true; } }
    return hasField ? out : defaultFlow();
  }

  /* The head/tail zone flows: FIELD entries only (breaks/lines are meaningless
     on a single line) - defaults carry 申请科室|检查号 / 检查项目. */
  function zoneFlow(list, def) {
    var src = arr(list);
    var out = [];
    for (var i = 0; i < src.length; i++) {
      var e = obj(src[i]);
      if (isFieldKey(str(e.key))) {
        out.push({ key: str(e.key), show: e.show !== false });
      }
    }
    return out.length ? out : def;
  }

  function zoneKeys(headList, tailList) {
    var claimed = {};
    var lists = [arr(headList), arr(tailList)];
    for (var i = 0; i < lists.length; i++) {
      for (var j = 0; j < lists[i].length; j++) {
        var k = str(obj(lists[i][j]).key);
        if (k) { claimed[k] = 1; }
      }
    }
    return claimed;
  }

  /* ===== effective config: every knob resolved to a usable value ===== */
  function effCfg(cfg) {
    cfg = obj(cfg);
    var page = obj(cfg.page), header = obj(cfg.header), sections = obj(cfg.sections);
    var strip = obj(cfg.strip), image = obj(cfg.image), measure = obj(cfg.measure);
    var fonts = obj(cfg.fonts), footer = obj(cfg.footer), sketch = obj(cfg.sketch);
    var signCfg = obj(cfg.sign);
    var margins = arr(page.margins);
    if (margins.length !== 4) { margins = [10, 10, 10, 10]; }
    /* the strip's effective grid font - the head/tail zone sizes fall back to it */
    var stripFs = clampNum(strip.fontSize, 9, 24, 14);
    /* the zone flows resolve FIRST - the grid flow drops their claimed keys even
       when the config omits headFields/tailFields (the defaults still claim) */
    var stripHead = zoneFlow(strip.headFields,
            [{ key: 'refunit', show: true }, { key: 'accno', show: true }]);
    var stripTail = zoneFlow(strip.tailFields, [{ key: 'examitem', show: true }]);
    return {
      title: str(header.title),
      titleAlign: align(header.titleAlign, 'center'),
      hosp: str(header.hospitalName),
      hospSize: clampNum(header.hospitalFontSize, 9, 48, 11),
      hospWeight: num(header.hospitalWeight, 700) === 400 ? 400 : 700,
      hospitalAlign: align(header.hospitalAlign, 'center'),
      titleSize: clampNum(header.titleFontSize, 9, 32, 20),
      titleWeight: num(header.titleWeight, 400) === 700 ? 700 : 400,
      logo: str(header.logo),
      qr: bool(header.qr, true),
      qrNote: str(header.qrNote),
      qrNoteSize: clampNum(header.qrNoteFontSize, 6, 14, 9),
      margins: [clampNum(margins[0], 0, 50, 10), clampNum(margins[1], 0, 50, 10),
                clampNum(margins[2], 0, 50, 10), clampNum(margins[3], 0, 50, 10)],
      sec: {
        strip: bool(sections.strip, true), imgs: bool(sections.imgs, true),
        measure: bool(sections.measure, true), finding: bool(sections.finding, true),
        impression: bool(sections.impression, true), crit: bool(sections.crit, true),
        sign: bool(sections.sign, true), condensed: bool(sections.condensed, true),
        sketch: bool(sections.sketch, false),
        stripHead: bool(sections.stripHead, true), stripTail: bool(sections.stripTail, true),
        condensedExamitem: bool(sections.condensedExamitem, true)
      },
      findingLabel: str(sections.findingLabel) || '影像学所见',
      impressionLabel: str(sections.impressionLabel) || '影像学意见',
      findingMinH: clampNum(fonts.findingMinHeight, 0, 600, 0),
      condensedSize: clampNum(fonts.condensed, 9, 18, 12),
      stripFontSize: stripFs,
      stripAlign: align(strip.align, 'left'),
      stripCols: clampNum(strip.columns, 1, 4, 3),
      headFontSize: clampNum(strip.headFontSize, 9, 24, stripFs),
      headCols: clampNum(strip.headColumns, 1, 4, 4),
      headJustify: headJustify(strip.headAlign),
      tailFontSize: clampNum(strip.tailFontSize, 9, 24, stripFs),
      tailCols: clampNum(strip.tailColumns, 1, 4, 4),
      tailAlign: align(strip.tailAlign, 'left'),
      stripHead: stripHead,
      stripTail: stripTail,
      signFlow: sanitizeSignFields(signCfg.fields),
      flow: sanitizeFlow(strip.fields, zoneKeys(stripHead, stripTail)),
      singleImgW: clampNum(image.singleWidthPct, 10, 100, 60),
      perRow: clampNum(image.perRow, 1, 4, 4),
      imgAlign: align(image.align, 'center'),
      groups: clampNum(measure.groupCount, 1, 3, 2),
      sketchW: clampNum(sketch.width, 10, 60, 35),
      fs: {
        imgs: clampNum(fonts.imgs, 9, 24, 14),
        measure: clampNum(fonts.measure, 9, 24, 13),
        finding: clampNum(fonts.finding, 9, 24, 14),
        impression: clampNum(fonts.impression, 9, 24, 14),
        sign: clampNum(fonts.sign, 9, 24, 13)
      },
      findingAlign: align(fonts.findingAlign, 'left'),
      impressionAlign: align(fonts.impressionAlign, 'left'),
      note: str(footer.note),
      note2: str(footer.note2)
    };
  }

  function contentWidthPx(eff) {
    return Math.max(80, Math.floor((210 - eff.margins[0] - eff.margins[2]) * MM_TO_PX));
  }

  /* ===== patient strip: the field flow renders as segment rows ===== */
  /* The configured field's label ALWAYS renders (2026-12-10 user ruling): the
     print paper keeps the fill-in slot - an empty value is a blank, never a
     dropped field (the 没有数据不要显示 guard is against FABRICATED tokens,
     not against the template's own configured slots). */
  function fieldHtml(key, ps) {
    if (key === 'genderAge') {
      return '<strong>性别：</strong>' + esc(str(ps.gender)) + '　'
        + '<strong>年龄：</strong>' + esc(str(ps.age));
    }
    if (key === 'admissionBed') {
      /* the genderAge two-segment face (2026-12-10 ask): each part rides its own
         label, the pair joins on the full-width space, blanks stay blank */
      return '<strong>住院号：</strong>' + esc(str(ps.admissionNumber)) + '　'
        + '<strong>床号：</strong>' + esc(str(ps.bedNumber));
    }
    return '<strong>' + FIELD_LABELS[key] + '：</strong>' + esc(str(ps[key]));
  }

  /* Segment rows: the strip renders as a GRID (user ruling 2026-12-09 - the
     reference's table look): fields pack stripCols per row, each cell rides its
     configured % width or the equal 100/cols share; breaks force a new row
     (a short row). */
  function stripRows(eff, ps) {
    var rows = [], cur = [];
    var cols = eff.stripCols;
    function flush() {
      if (!cur.length) { return; }
      var cells = '';
      for (var i = 0; i < cur.length; i++) {
        /* a configured % share pins the cell (no shrink); unwidened siblings
           split the row evenly (grow, ZERO basis - content never bends the
           share, so rows with the same field count align into columns) */
        if (cur[i].width >= 1) {
          cells += '<span class="pp-strip-cell" style="width:' + cur[i].width
            + '%;flex:0 0 auto;">' + cur[i].html + '</span>';
        } else {
          cells += '<span class="pp-strip-cell" style="flex:1 1 0;">'
            + cur[i].html + '</span>';
        }
      }
      rows.push('<div class="pp-strip-row pp-strip-flex">' + cells + '</div>');
      cur = [];
    }
    for (var i = 0; i < eff.flow.length; i++) {
      var it = eff.flow[i];
      if (it.break) { flush(); }
      else if (it.show !== false) {
        var html = fieldHtml(it.key, ps);
        if (html) { cur.push({ html: html, width: num(it.width, 0) }); }
        if (cur.length >= cols) { flush(); }
      }
    }
    flush();
    return rows;
  }

  /* ===== image grid: an EXPLICIT per-row count, every image ONE uniform size
     (user ruling 2026-12-09 - no row-width division; the width caps at the
     row share so a saturated grid always fills the row) ===== */
  function imageRowBlocks(eff, images) {
    var imgs = arr(images);
    var blocks = [];
    var perRow = clampNum(eff.perRow, 1, 4, 4);
    var uniformW = Math.min(eff.singleImgW, 100 / perRow);
    var contentW = contentWidthPx(eff);
    for (var i = 0; i < imgs.length; i += perRow) {
      var cells = '';
      for (var c = 0; c < perRow && i + c < imgs.length; c++) {
        var im = obj(imgs[i + c]);
        var src = str(im.dataUri) || str(im.url);
        cells += '<div class="pp-img" style="width:' + uniformW + '%;flex:0 1 auto;">'
          + (src ? '<img src="' + escAttr(src) + '"/>' : '') + '</div>';
      }
      blocks.push({ kind: 'imgs', images: Math.min(perRow, imgs.length - i),
        est: imgsEst(eff, contentW, uniformW),
        html: '<div class="pp-imgs' + (i === 0 ? ' pp-imgs-lead' : '')
          + '" style="justify-content:' + eff.imgAlign + '">'
          + cells + '</div>' });
    }
    return blocks;
  }

  /* ===== measure table: FIXED column order 名称/测量值/参考范围/单位, unit LAST ===== */
  function measureTableHtml(groups, measures) {
    var g = clampNum(groups, 1, 3, 2);
    var head = '';
    for (var h = 0; h < g; h++) {
      head += '<th>名称</th><th class="c">测量值</th><th class="c">参考范围</th>'
        + '<th class="c">单位</th>';
    }
    var body = '';
    for (var i = 0; i < measures.length; i += g) {
      var count = Math.min(g, measures.length - i);
      var row = '';
      for (var c = 0; c < count; c++) {
        var m = obj(measures[i + c]);
        /* the arrow rides only a payload-marked over-range row (direction:
           high/low - UsReportPrintData computes it beside the verdict) */
        var dir = str(m.direction);
        var arrow = dir === 'high' ? ' ↑' : dir === 'low' ? ' ↓' : '';
        /* the verdict color follows the direction: over-high prints red,
           over-low prints blue (2026-12-09 ask); a directionless over-range
           keeps the legacy red */
        var verdict = m.overRange ? (dir === 'low' ? ' pp-blue' : ' pp-red') : '';
        row += '<td>' + esc(str(m.name) || str(m.code)) + '</td>'
          + '<td class="c' + verdict + '">'
          + esc(str(m.value)) + arrow + '</td>'
          + '<td class="c">' + esc(str(m.normal)) + '</td>'
          + '<td class="c">' + esc(str(m.unit)) + '</td>';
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
  function imgsEst(eff, contentW, uniformW) {
    var cellW = contentW * uniformW / 100;
    return Math.floor(cellW * 0.75) + 5;
  }
  function measureEst(dataRows) {
    return 12 + 19 + (dataRows + 1) * 21 + 2;
  }
  /* the 2-col impression block's height: whichever column is taller - the prose
     (label line + wrapped lines) or the sketch (aspect-ratio 4/3 of its width) */
  function impressionSketchEst(eff, contentW, text) {
    var fs = eff.fs.impression;
    var proseW = contentW * (100 - eff.sketchW) / 100;
    var proseLines = str(text) ? Math.ceil(str(text).length / charsPerLine(proseW, fs)) : 0;
    var proseEst = proseLines ? (proseLines + 1) * Math.ceil(fs * 1.7) + 4 : 0;
    return Math.max(proseEst, Math.floor(contentW * eff.sketchW / 100 * 0.75)) + 4;
  }

  /* ===== prose: the label line + LINE-LEVEL blocks so the packer fills every
     page to the brim and text continues mid-paragraph with NO page-bottom blank
     (pipeline spec: block = a paragraph LINE). withLabel folds the label into
     the first block (merged with line 1); without it the label rides as its own
     leading block and the prose paragraphs start at line 1 (measure tables sit
     between - user ruling 2026-12-09: no section captions, the tables live in
     the finding block). */
  function textBlocks(kind, label, text, eff, contentW, withLabel) {
    if (!str(text)) { return []; }
    var fontSize = kind === 'finding' ? eff.fs.finding : eff.fs.impression;
    var alignCss = kind === 'finding' ? eff.findingAlign : eff.impressionAlign;
    var minHeight = kind === 'finding' && eff.findingMinH > 0 && withLabel
      ? 'min-height:' + eff.findingMinH + 'px;' : '';
    var style = 'text-align:' + alignCss + ';font-size:' + fontSize + 'px;';
    var lineH = Math.ceil(fontSize * 1.7);
    var cpl = charsPerLine(contentW, fontSize);
    /* the operator's \n are REAL line breaks (2026-12-10 user report: the paper
       folded them - HTML collapses a raw newline into a space); every line
       renders VERBATIM, flush left - no auto text-indent anywhere (2026-12-10
       ruling: 按真实的来). */
    var paragraphs = str(text).split('\n');
    var out = [];
    for (var pi = 0; pi < paragraphs.length; pi++) {
      var para = paragraphs[pi];
      if (!str(para)) { continue; }
      for (var pos = 0; pos < para.length; pos += cpl) {
        var chunk = para.slice(pos, pos + cpl);
        if (pi === 0 && pos === 0 && withLabel) {
          out.push({ kind: kind, est: lineH * 2 + 4,
            html: '<div class="pp-sec pp-body-txt" style="' + style + minHeight + '">'
              + '<div class="pp-sec-label"><b>' + esc(label) + '：</b></div>'
              + '<p class="pp-body-p">' + esc(chunk) + '</p></div>' });
        } else {
          out.push({ kind: kind, est: lineH,
            html: '<div class="pp-body-line" style="' + style + '">'
              + '<p class="pp-body-p">' + esc(chunk) + '</p></div>' });
        }
      }
    }
    return out;
  }

  /* ===== the block stream: strip → image rows → measure sections → finding →
           impression → critical-value mark (the fixed skeleton order) ===== */
  function buildBlocks(eff, report, budget) {
    var contentW = contentWidthPx(eff);
    var ps = obj(report.patientStrip);
    var content = obj(report.content);
    var sketch = obj(report.sketch);
    var blocks = [];

    if (eff.sec.strip) {
      var rows = stripRows(eff, ps);
      if (rows.length) {
        /* three zones (user ruling 2026-12-09, the reference layout): the DRAGGABLE
           head line ABOVE the red rule, the field grid between the rules, the
           DRAGGABLE tail line below the black rule. Each zone carries its OWN
           font size / per-line column count / alignment / show switch (2026-12-09
           ask, the 检查单信息 knob set per zone); the unset knobs inherit the
           grid's values, and each zone WRAPS its valued fields by its columns. */
        var headHtml = '';
        var headLines = 0;
        if (eff.sec.stripHead && eff.stripHead.length) {
          var headSpans = [];
          for (var hi = 0; hi < eff.stripHead.length; hi++) {
            /* the configured field's label ALWAYS renders (2026-12-10 ruling -
               the grid's fieldHtml rule covers the head/tail zones too) */
            headSpans.push('<span><strong>' + FIELD_LABELS[eff.stripHead[hi].key] + '：</strong>'
              + esc(str(ps[eff.stripHead[hi].key])) + '</span>');
          }
          for (var hg = 0; hg < headSpans.length; hg += eff.headCols) {
            headLines++;
            headHtml += '<div class="pp-strip-head" style="font-size:' + eff.headFontSize
              + 'px;justify-content:' + eff.headJustify + '">'
              + headSpans.slice(hg, hg + eff.headCols).join('') + '</div>';
          }
        }
        var tailHtml = '';
        var tailLines = 0;
        if (eff.sec.stripTail && eff.stripTail.length) {
          var tailSpans = [];
          for (var ti = 0; ti < eff.stripTail.length; ti++) {
            tailSpans.push('<span><strong>' + FIELD_LABELS[eff.stripTail[ti].key] + '：</strong>'
              + esc(str(ps[eff.stripTail[ti].key])) + '</span>');
          }
          for (var tg = 0; tg < tailSpans.length; tg += eff.tailCols) {
            tailLines++;
            tailHtml += '<div class="pp-strip-tail" style="font-size:' + eff.tailFontSize
              + 'px;text-align:' + eff.tailAlign + '">'
              + tailSpans.slice(tg, tg + eff.tailCols).join('') + '</div>';
          }
        }
        var headLineEst = Math.ceil(eff.headFontSize * 1.5);
        var tailLineEst = Math.ceil(eff.tailFontSize * 1.5);
        var lineEst = Math.ceil(eff.stripFontSize * 1.5);
        blocks.push({ kind: 'strip',
          est: stripEst(rows, eff.stripFontSize) + (headLines ? headLines * headLineEst + 6 : 0)
            + (tailLines ? tailLines * tailLineEst + 6 : 0),
          html: headHtml
            + '<div class="pp-strip" style="text-align:' + eff.stripAlign
            + ';font-size:' + eff.stripFontSize + 'px">'
            + rows.join('')
            + '</div>' + tailHtml });
      }
    }
    if (eff.sec.imgs) {
      blocks = blocks.concat(imageRowBlocks(eff, arr(report.images)));
    }
    /* measure tables: NO section captions (user ruling 2026-12-09) - the bare
       tables ride INSIDE the finding block, between its label and the prose */
    var measureBlocks = [];
    if (eff.sec.measure) {
      var secs = arr(content.sections);
      for (var i = 0; i < secs.length; i++) {
        var sec = obj(secs[i]);
        var ms = arr(sec.measures);
        if (!ms.length) { continue; }
        measureBlocks.push({ kind: 'measure', est: measureEst(Math.ceil(ms.length / eff.groups)),
          html: '<div class="pp-sec" style="font-size:' + eff.fs.measure + 'px;margin-bottom:6px">'
            + measureTableHtml(eff.groups, ms) + '</div>' });
      }
    }
    /* the critical-value mark rides ABOVE the finding block (user ruling
       2026-12-09) - strip → imgs → crit → finding(label/tables/prose) → impression */
    if (eff.sec.crit && str(report.critical)) {
      blocks.push({ kind: 'crit', est: 39,
        html: '<div class="pp-crit">' + esc(str(report.critical)) + '</div>' });
    }
    var findingText = str(content.findings);
    if (eff.sec.finding && (findingText || measureBlocks.length)) {
      blocks.push({ kind: 'finding', est: Math.ceil(eff.fs.finding * 1.7) + 4,
        html: '<div class="pp-sec pp-body-txt" style="text-align:' + eff.findingAlign
          + ';font-size:' + eff.fs.finding + 'px;'
          + (eff.findingMinH > 0 ? 'min-height:' + eff.findingMinH + 'px;' : '')
          + '"><div class="pp-sec-label"><b>' + esc(eff.findingLabel) + '：</b></div></div>' });
      blocks = blocks.concat(measureBlocks);
      if (findingText) {
        blocks = blocks.concat(textBlocks('finding', eff.findingLabel, findingText,
          eff, contentW, false));
      }
    } else {
      blocks = blocks.concat(measureBlocks);
    }
    if (eff.sec.impression) {
      var impressionText = str(content.impression);
      var sketchSrc = eff.sec.sketch ? (str(sketch.dataUri) || str(sketch.url)) : '';
      if (sketchSrc) {
        /* the impression row's TWO-COLUMN face (user ruling 2026-12-09, EIS
           部位标识图): prose left, the flattened site-map sketch right - ONE
           whole block (the line-level packing does not span columns; the pair
           moves to the next page unbroken). The sketch rides the payload
           already flattened (EIS: base image + markers composited at writing
           time) - print treats it as a plain image. */
        blocks.push({ kind: 'impression', est: impressionSketchEst(eff, contentW, impressionText),
          html: '<div class="pp-imp-flex">'
            + (impressionText
              ? '<div class="pp-imp-prose" style="text-align:' + eff.impressionAlign
                + ';font-size:' + eff.fs.impression + 'px">'
                + '<div class="pp-sec-label"><b>' + esc(eff.impressionLabel) + '：</b></div>'
                + '<p class="pp-body-p">' + esc(impressionText) + '</p></div>'
              : '')
            + '<div class="pp-sketch" style="width:' + eff.sketchW + '%"><img src="'
            + escAttr(sketchSrc) + '"/></div>'
            + '</div>' });
      } else {
        blocks = blocks.concat(textBlocks('impression', eff.impressionLabel, impressionText,
          eff, contentW, true));
      }
    }
    return blocks;
  }

  /* ===== greedy pagination: a block moves whole when it does not fit ===== */
  /* restBudget: pages 2+ may run their OWN budget (the condensed header is
     measured separately) - omitted keeps the single budget for every page */
  function packPages(blocks, budget, restBudget) {
    var limit = num(budget, 600);
    if (!(limit > 0)) { limit = 600; }
    var rest = num(restBudget, limit);
    if (!(rest > 0)) { rest = limit; }
    var pages = [], cur = [], used = 0;
    for (var i = 0; i < blocks.length; i++) {
      var b = blocks[i];
      var h = num(b.hgt, 0) || num(b.est, 0);
      if (used + h > (pages.length === 0 ? limit : rest) && cur.length) {
        pages.push(cur); cur = []; used = 0;
      }
      cur.push(b);
      used += h;
    }
    if (cur.length) { pages.push(cur); }
    return pages;
  }

  /* ===== headers ===== */
  /* The logo + institution line shared by the first page and the condensed
     continuation header (user ruling 2026-12-09: the continuation keeps the
     same institution face as the first page). */
  function hospLineHtml(eff) {
    /* the name centers ALONE on the page row - the logo HANGS beside it, out of
       flow (absolute on the span's left edge), never bending the center; the 40px
       line/min-height keeps the logo's vertical footprint identical to the
       in-flow days (2026-12-10 ask: QR/logo never shift the centering) */
    var headLine = (eff.hosp ? '<span class="pp-hosp" style="font-size:' + eff.hospSize
      + 'px;font-weight:' + eff.hospWeight + (eff.logo ? ';line-height:40px' : '')
      + '">' + (eff.logo ? '<img class="pp-logo" src="' + escAttr(eff.logo) + '"/>' : '')
      + esc(eff.hosp) + '</span>' : '');
    return headLine ? '<div class="pp-hosp-line" style="text-align:' + eff.hospitalAlign
      + (eff.logo ? ';min-height:40px' : '') + '">' + headLine + '</div>' : '';
  }

  function firstHeaderHtml(eff) {
    /* the page-centered stack rides the grid's AUTO middle column between two
       EQUAL 1fr side cells - the QR (right cell, hugging the edge) and the logo
       (hanging beside the name) sit OUT of the centering math entirely */
    var qr = '';
    if (eff.qr) {
      var note = eff.qrNote
        ? '<div class="pp-qr-note" style="font-size:' + eff.qrNoteSize + 'px">'
          + esc(eff.qrNote) + '</div>'
        : '';
      qr = '<div class="pp-qr-wrap"><div class="pp-qr">二维码</div>' + note + '</div>';
    }
    return '<div class="pp-head">'
      + '<div></div>'
      + '<div style="text-align:' + eff.titleAlign + '">'
      + hospLineHtml(eff)
      + '<div class="pp-title" style="font-size:' + eff.titleSize
      + 'px;font-weight:' + eff.titleWeight + '">' + esc(eff.title) + '</div>'
      + '</div>' + qr + '</div>';
  }

  /* The condensed continuation header: the SAME institution line as the first
     page, then the title and the fixed field line - 性别+年龄 ride ONE merged
     unit like the first page's genderAge field (user ruling 2026-12-09). */
  function condensedHeaderHtml(eff, ps) {
    var line = '';
    if (eff.sec.condensed) {
      /* the fixed identity line's labels ALWAYS render (2026-12-10 ruling, the
         strip's own rule) - an empty value is a blank slot */
      var parts = [
        '<span class="pp-cond-cell"><strong>姓名：</strong>' + esc(str(ps.name)) + '</span>',
        '<span class="pp-cond-cell"><strong>性别：</strong>' + esc(str(ps.gender))
          + '　<strong>年龄：</strong>' + esc(str(ps.age)) + '</span>',
        '<span class="pp-cond-cell"><strong>影像号：</strong>' + esc(str(ps.imgno)) + '</span>',
        '<span class="pp-cond-cell"><strong>检查号：</strong>' + esc(str(ps.accno)) + '</span>'
      ];
      /* 检查项目 rides the continuation header TOO (2026-12-09 ask) - as its OWN
         line box below the identity fields line (never inline with them) */
      var itemLine = eff.sec.condensedExamitem
        ? '<div class="pp-cond-line" style="font-size:' + eff.condensedSize + 'px">'
          + '<span class="pp-cond-cell"><strong>检查项目：</strong>' + esc(str(ps.examitem)) + '</span></div>'
        : '';
      line = '<div class="pp-cond-line" style="font-size:' + eff.condensedSize + 'px">'
        + parts.join('') + '</div>' + itemLine;
    }
    return '<div class="pp-cond-head">' + hospLineHtml(eff)
      + '<div class="pp-cond-title" style="text-align:' + eff.titleAlign
      + ';font-size:' + eff.titleSize + 'px;font-weight:' + eff.titleWeight + '">'
      + esc(eff.title) + '</div>' + line + '</div>';
  }

  /* ===== pendants ===== */
  /* The sign strip: a doctor's signature IMAGE replaces the plain name when the
     payload carries one (the reference-report ruling); otherwise the name text. */
  function signHtml(eff, report) {
    var sign = obj(report.signing);
    var parts = [];
    for (var i = 0; i < eff.signFlow.length; i++) {
      var key = eff.signFlow[i];
      var label = SIGN_FIELD_LABELS[key] + '：';
      /* doctor cells: the name AND the handwritten signature image together
         (2026-12-09 ask) - either present alone renders alone; the configured
         field's label ALWAYS renders (2026-12-10 ruling: the blank slot is the
         paper's fill-in space, never a dropped field) */
      if (key.slice(-6) === 'Doctor') {
        var name = str(sign[key]);
        var sig = str(sign[key + 'Sig']);
        parts.push('<span>' + label + esc(name) + (sig
          ? '<img class="pp-sign-img" src="' + escAttr(sig) + '"/>' : '') + '</span>');
      } else {
        parts.push('<span>' + label + esc(str(sign[key])) + '</span>');
      }
    }
    return parts.length ? '<div class="pp-sign" style="font-size:' + eff.fs.sign + 'px">'
      + parts.join('') + '</div>' : '';
  }

  function footerHtml(eff, report, index, pageCount) {
    var t = str(report.printTime);
    return '<div class="pp-foot"><span class="l">'
      + esc(eff.note)
      + '</span><span class="c">第 ' + index + ' 页 / 共 ' + pageCount + ' 页</span>'
      + '<span class="r">' + (t ? '打印时间 ' + esc(t) : '') + '</span></div>'
      + (eff.note2 ? '<div class="pp-foot-line">' + esc(eff.note2) + '</div>' : '');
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
      // SUM every top-level sibling: the strip block rides THREE (head line,
      // grid, tail line) and a firstChild-only read measured the head line as
      // the whole block - the page packed ~100px past its real content and the
      // last prose line clipped under the pendant (user bug 2026-12-09)
      var total = 0;
      for (var el = meas.firstElementChild; el; el = el.nextElementSibling) {
        // getBoundingClientRect (NOT offsetHeight) keeps the FRACTIONAL height -
        // summing per-block rounded heights drifts downward up to ~0.5px per
        // block and the last prose line clips under the pendant; the block's top
        // margin must ride the packed height too (the page body consumes it)
        var mt = parseFloat(window.getComputedStyle(el).marginTop) || 0;
        total += el.getBoundingClientRect().height + mt;
      }
      return total;
    }

    // PER-PAGE header allowance (2026-12-10 ask: page 1's last prose line sat a
    // blank slab above the pendant - the old budget reserved the TALLER of the
    // two headers for every page, but page 1 renders the FIRST header, so the
    // condensed-vs-first difference surfaced as dead space above the pendant).
    // Page 1 budgets with its own header, pages 2+ with the condensed one. The
    // +2/-8 px guards stay - fractional mm/px drift made tighter budgets clip
    // the last prose line (past bug 2026-12-09)
    var headerFirst = measure(firstHeaderHtml(eff)) + 2;
    var headerCond = measure(condensedHeaderHtml(eff, ps)) + 2;
    var pendantH = measure('<div class="pp-pendant">' + (eff.sec.sign ? signHtml(eff, report) : '')
      + footerHtml(eff, report, 1, 1) + '</div>');
    // NO floor() on the px terms: floor loses up to 1px per margin against the
    // CSS mm boxes and the budget then over-fills the body by that fraction
    var pageBudget = function (headerH) {
      return Math.max(120, PAGE_HEIGHT_MM * MM_TO_PX
        - eff.margins[1] * MM_TO_PX - eff.margins[3] * MM_TO_PX
        - headerH - pendantH - 8);
    };
    var budget = pageBudget(headerFirst);
    var budgetRest = pageBudget(headerCond);

    var blocks = buildBlocks(eff, report, budget);
    for (var i = 0; i < blocks.length; i++) {
      var real = measure(blocks[i].html);
      blocks[i].hgt = real > 0 ? real : blocks[i].est;
    }
    var pages = packPages(blocks, budget, budgetRest);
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
