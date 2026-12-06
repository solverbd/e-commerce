import { productName } from './brand.js';

// Browser-side files: no customer or business data is uploaded to a rendering service.
export const label = (s) =>
  s.replace(/([a-z])([A-Z])/g, '$1 $2').replace(/^./, (c) => c.toUpperCase());
export function download(blob, name) {
  const url = URL.createObjectURL(blob),
    a = document.createElement('a');
  a.href = url;
  a.download = name;
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 30000);
}
// Minimal ECMA-376 workbook: text is explicitly inlineStr, never interpreted as a formula.
export async function xlsx(r) {
  const { zipSync, strToU8 } = await import('fflate');
  const esc = (v) =>
    String(v ?? '')
      .replace(/[\u0000-\u0008\u000b\u000c\u000e-\u001f]/g, '')
      .replaceAll('&', '&amp;')
      .replaceAll('<', '&lt;')
      .replaceAll('>', '&gt;');
  const col = (i) => String.fromCharCode(65 + i);
  const rows = [
    [r.title],
    [r.period],
    r.columns.map(label),
    ...r.rows.map((row) => r.columns.map((k) => row[k])),
  ];
  const ns = 'http://schemas.openxmlformats.org/spreadsheetml/2006/main',
    rel = 'http://schemas.openxmlformats.org/officeDocument/2006/relationships',
    prs = 'http://schemas.openxmlformats.org/package/2006/relationships';
  const xml = {
    '[Content_Types].xml': `<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>`,
    '_rels/.rels': `<Relationships xmlns="${prs}"><Relationship Id="rId1" Type="${rel}/officeDocument" Target="xl/workbook.xml"/></Relationships>`,
    'xl/workbook.xml': `<workbook xmlns="${ns}" xmlns:r="${rel}"><sheets><sheet name="Market report" sheetId="1" r:id="rId1"/></sheets></workbook>`,
    'xl/_rels/workbook.xml.rels': `<Relationships xmlns="${prs}"><Relationship Id="rId1" Type="${rel}/worksheet" Target="worksheets/sheet1.xml"/></Relationships>`,
    'xl/worksheets/sheet1.xml': `<worksheet xmlns="${ns}"><sheetViews><sheetView workbookViewId="0"><pane ySplit="3" topLeftCell="A4" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><cols>${r.columns.map((k, i) => `<col min="${i + 1}" max="${i + 1}" width="${Math.min(55, Math.max(14, k.length + 4, ...r.rows.slice(0, 100).map((x) => String(x[k] ?? '').length + 2)))}" customWidth="1"/>`).join('')}</cols><sheetData>${rows.map((row, n) => `<row r="${n + 1}">${row.map((v, i) => `<c r="${col(i)}${n + 1}" ${typeof v === 'number' ? `t="n"><v>${v}</v>` : typeof v === 'boolean' ? `t="b"><v>${v ? 1 : 0}</v>` : `t="inlineStr"><is><t xml:space="preserve">${esc(v)}</t></is>`}</c>`).join('')}</row>`).join('')}</sheetData><autoFilter ref="A3:${col(r.columns.length - 1)}${rows.length}"/></worksheet>`,
  };
  const bytes = zipSync(
    Object.fromEntries(
      Object.entries(xml).map(([k, v]) => [
        k,
        strToU8('<?xml version="1.0" encoding="UTF-8"?>' + v),
      ]),
    ),
  );
  download(
    new Blob([bytes], {
      type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    }),
    r.title + '.xlsx',
  );
}
// Canvas uses browser shaping for Bengali and the taka sign. Repeat headings on every PDF page.
export async function pdf(r) {
  const { jsPDF } = await import('jspdf');
  await Promise.all(
    ['14px Taka', '14px "DM Sans"', '500 26px Fraunces'].map((f) =>
      document.fonts.load(f, 'মণ ৳ Aa'),
    ),
  );
  const wide = r.columns.length > 6,
    W = wide ? 1123 : 794,
    H = wide ? 794 : 1123,
    margin = 38,
    pg = new jsPDF({
      orientation: wide ? 'landscape' : 'portrait',
      unit: 'pt',
      format: 'a4',
      compress: true,
    });
  const c = document.createElement('canvas');
  c.width = Math.round(W * 1.35);
  c.height = Math.round(H * 1.35);
  const g = c.getContext('2d');
  g.scale(c.width / W, c.height / H);
  const cols = r.columns,
    width = (W - 2 * margin) / cols.length,
    accent = r.accent || '#245743';
  let y = 0,
    n = 0;
  function text(value, x, Y, size = 12, bold = false, color = '#243529') {
    g.font = `${bold ? '700' : '450'} ${size}px "DM Sans",Taka,sans-serif`;
    g.fillStyle = color;
    g.fillText(String(value ?? ''), x, Y);
  }
  function wrap(v, max) {
    g.font = '450 12px "DM Sans",Taka,sans-serif';
    const a = [];
    let line = '';
    for (const word of String(v ?? '—').split(/\s+/)) {
      if (line && g.measureText(line + ' ' + word).width > max) {
        a.push(line);
        line = '';
      }
      for (const ch of Array.from((line ? ' ' : '') + word)) {
        if (line && g.measureText(line + ch).width > max) {
          a.push(line);
          line = '';
        }
        line += ch;
      }
    }
    a.push(line);
    return a;
  }
  function header() {
    n++;
    g.fillStyle = '#ffffff';
    g.fillRect(0, 0, W, H);
    if (r.layout !== 'Minimal') {
      g.fillStyle = r.layout === 'Classic' ? '#35404b' : accent;
      g.fillRect(margin, 30, W - 2 * margin, r.layout === 'Classic' ? 3 : 6);
    }
    text(r.brand || `${productName} · MARKET STUDIO`, margin, 61, 13, true, accent);
    text(r.title, margin, 94, 24, true);
    y = 99;
    for (const line of [r.period, ...(r.meta || [])].flatMap((v) => wrap(v, W - 2 * margin))) {
      y += 18;
      text(line, margin, y, 12);
    }
    y += 20;
    g.fillStyle = '#edf1e9';
    g.fillRect(margin, y, W - 2 * margin, 34);
    cols.forEach((k, i) => {
      const ls = wrap(label(k), width - 12);
      ls.forEach((v, j) => text(v, margin + i * width + 6, y + 13 + j * 13, 11, true));
    });
    y += 34;
  }
  function finish() {
    text('Page ' + n, margin, H - 24, 10);
    pg.addImage(
      c.toDataURL('image/jpeg', 0.91),
      'JPEG',
      0,
      0,
      pg.internal.pageSize.getWidth(),
      pg.internal.pageSize.getHeight(),
      undefined,
      'FAST',
    );
  }
  function next() {
    finish();
    pg.addPage();
    header();
  }
  header();
  for (const row of r.rows) {
    const cells = cols.map((k) => wrap(row[k], width - 12));
    let rem = Math.max(...cells.map((a) => a.length)),
      off = 0;
    while (rem) {
      let room = Math.floor((H - 55 - y - 12) / 16);
      if (room < 1) {
        next();
        continue;
      }
      const nr = Math.min(room, rem);
      cells.forEach((ls, i) =>
        ls.slice(off, off + nr).forEach((v, j) => text(v, margin + i * width + 6, y + 16 + 16 * j)),
      );
      y += nr * 16 + 9;
      g.strokeStyle = '#dadfd6';
      g.beginPath();
      g.moveTo(margin, y);
      g.lineTo(W - margin, y);
      g.stroke();
      off += nr;
      rem -= nr;
      if (rem) next();
    }
  }
  for (const v of r.tail || []) {
    for (const line of wrap(v, W - margin * 2)) {
      if (y > H - 82) next();
      y += 21;
      text(line, margin, y, 13, true);
    }
  }
  if (!r.rows.length) {
    y += 25;
    text('No records for this period.', margin, y);
  }
  finish();
  pg.save((r.filename || r.title) + '.pdf');
}
