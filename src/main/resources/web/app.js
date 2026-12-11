'use strict';
/* SupplyFlow mobile web app - vanilla JS, no external libraries. All text is inserted with textContent (no innerHTML). */

const S = {
  token: sessionStorage.getItem('sf_token'),
  user: JSON.parse(sessionStorage.getItem('sf_user') || 'null'),
  lang: localStorage.getItem('sf_lang') || 'ar',
  dict: { en: {}, ar: {} },
  master: null,
  view: 'home',
  params: {},
  stack: []
};

const $ = (s, r = document) => r.querySelector(s);
function h(tag, attrs, ...kids) {
  const e = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs || {})) {
    if (v === false || v == null) continue;
    if (k === 'class') e.className = v;
    else if (k.startsWith('on')) e.addEventListener(k.slice(2), v);
    else if (k === 'value') e.value = v;
    else if (v === true) e.setAttribute(k, '');
    else e.setAttribute(k, v);
  }
  for (const kid of kids.flat(Infinity)) {
    if (kid == null || kid === false) continue;
    e.append(kid.nodeType ? kid : document.createTextNode(String(kid)));
  }
  return e;
}
const t = k => { const d = S.dict[S.lang] || {}; return d[k] !== undefined ? d[k] : k; };
const nf = new Intl.NumberFormat('en-US', { maximumFractionDigits: 3 });
const mf = new Intl.NumberFormat('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const num = v => nf.format(Number(v) || 0);
const money = v => mf.format(Number(v) || 0);
function nm(o) {
  if (!o) return '-';
  if (o.nameAr !== undefined || o.nameEn !== undefined) return (S.lang === 'ar' ? (o.nameAr || o.nameEn) : (o.nameEn || o.nameAr)) || '';
  return o.name || '';
}
const byId = (list, id) => list.find(x => x.id === Number(id));
const today = () => new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10);

function toast(msg, bad) {
  const el = $('#toast');
  el.textContent = msg;
  el.className = 'show' + (bad ? ' bad' : '');
  clearTimeout(toast.timer);
  toast.timer = setTimeout(() => { el.className = ''; }, 3500);
}

async function api(path, method, body) {
  const r = await fetch('/api/' + path, {
    method: method || 'GET',
    headers: { 'Content-Type': 'application/json', 'X-Lang': S.lang, 'X-Token': S.token || '' },
    body: body ? JSON.stringify(body) : undefined
  });
  let data = null;
  try { data = await r.json(); } catch (e) { /* not json */ }
  if (r.status === 401 && S.token) { logout(); throw new Error((data && data.error) || t('err.unauth')); }
  if (!r.ok) throw new Error((data && data.error) || t('err.unexpected'));
  return data;
}

async function loadMaster(force) {
  if (!S.master || force) S.master = await api('master');
  return S.master;
}

/* ---------------------------------------------------------------- navigation */
function go(view, params, push) {
  if (push) S.stack.push({ view: S.view, params: S.params });
  else S.stack = [];
  S.view = view;
  S.params = params || {};
  render();
}
function back() {
  const p = S.stack.pop();
  if (p) { S.view = p.view; S.params = p.params; render(); }
}
function logout() {
  if (S.token) fetch('/api/logout', { method: 'POST', headers: { 'X-Token': S.token } }).catch(() => {});
  S.token = null; S.user = null; S.master = null; S.stack = []; S.view = 'home';
  sessionStorage.clear();
  render();
}
function setLang(l) {
  S.lang = l;
  localStorage.setItem('sf_lang', l);
  render();
}

/* ---------------------------------------------------------------- shared widgets */
const LOGO = () => {
  const ns = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(ns, 'svg');
  svg.setAttribute('viewBox', '0 0 100 100');
  svg.innerHTML = '<rect width="100" height="100" rx="24" fill="#2563EB"/><g fill="none" stroke="#fff" stroke-width="6" stroke-linejoin="round" stroke-linecap="round"><path d="M50 20 76 35 76 65 50 80 24 65 24 35Z"/><path d="M24 35 50 50 76 35M50 50V80"/></g>';
  return svg;
};
function sheet(content, tall) {
  const bg = h('div', { class: 'sheet-bg', onclick: e => { if (e.target === bg) bg.remove(); } });
  const box = h('div', { class: 'sheet' + (tall ? ' tall' : '') }, content);
  bg.append(box);
  document.body.append(bg);
  return bg;
}
function badge(status) {
  const map = { POSTED: 'ok', CANCELLED: 'bad', ok: 'ok', low: 'low', out: 'out' };
  const label = status === 'ok' ? t('st.ok') : status === 'low' ? t('st.low') : status === 'out' ? t('st.out') : t('doc.' + status);
  return h('span', { class: 'badge ' + (map[status] || '') }, label);
}
function opt(value, label, selected) { return h('option', { value, selected: selected ? true : false }, label); }
function stockStatus(q, min) { return q <= 0 ? 'out' : q < min ? 'low' : 'ok'; }
const guard = fn => async (...a) => { try { return await fn(...a); } catch (e) { toast(e.message, true); } };

/* ---------------------------------------------------------------- shell */
function header() {
  const titleKey = S.view === 'master' ? 'nav.' + S.params.ent : S.view === 'report' ? 'rep.' + S.params.type.toLowerCase()
    : S.view === 'newdoc' ? (S.params.type === 'RECEIPT' ? 'btn.newReceipt' : 'btn.newIssue')
    : S.view === 'home' ? 'nav.dashboard' : S.view === 'receiving' ? 'nav.receiving' : S.view === 'supply' ? 'nav.supply'
    : S.view === 'stock' ? 'nav.stock' : S.view === 'about' ? 'nav.about' : 'nav.more';
  const left = S.stack.length
    ? h('button', { class: 'ib', 'aria-label': 'back', onclick: back }, S.lang === 'ar' ? '›' : '‹')
    : h('div', { class: 'logo' }, LOGO());
  return h('header', { class: 'top' }, left, h('h1', {}, t(titleKey)),
    h('button', { class: 'ib', onclick: () => setLang(S.lang === 'ar' ? 'en' : 'ar') }, S.lang === 'ar' ? 'EN' : 'ع'));
}
function tabs() {
  const items = [['home', '🏠', 'nav.dashboard'], ['stock', '📦', 'nav.stock'], ['receiving', '⬇️', 'nav.receiving'], ['supply', '⬆️', 'nav.supply'], ['more', '☰', 'nav.more']];
  const cur = S.stack.length ? S.stack[0].view : S.view;
  return h('nav', { class: 'tabs' }, items.map(([id, ic, key]) =>
    h('button', { class: cur === id ? 'on' : '', onclick: () => go(id) }, h('span', {}, ic), t(key))));
}

async function render() {
  document.documentElement.lang = S.lang;
  document.documentElement.dir = S.lang === 'ar' ? 'rtl' : 'ltr';
  document.title = t('app.name');
  const app = $('#app');
  if (!S.token) { app.replaceChildren(loginView()); return; }
  const main = h('main', { id: 'main' }, h('div', { class: 'loading' }, '…'));
  app.replaceChildren(h('div', { class: 'shell' }, header(), main, tabs()));
  try {
    const node = await VIEWS[S.view](S.params);
    main.replaceChildren(...(Array.isArray(node) ? node : [node]));
    if (S.view === 'receiving' || S.view === 'supply') {
      if (S.user.canPost) $('.shell').append(h('button', { class: 'fab', 'aria-label': 'new', onclick: () => go('newdoc', { type: S.view === 'receiving' ? 'RECEIPT' : 'ISSUE' }, true) }, '+'));
    }
    if (S.view === 'master' && S.user.canEditMaster) {
      $('.shell').append(h('button', { class: 'fab', 'aria-label': 'new', onclick: () => masterForm(S.params.ent, null) }, '+'));
    }
  } catch (e) {
    main.replaceChildren(h('div', { class: 'empty' }, e.message));
  }
}

/* ---------------------------------------------------------------- login */
function loginView() {
  const u = h('input', { type: 'text', autocomplete: 'username', autocapitalize: 'none', autocorrect: 'off' });
  const p = h('input', { type: 'password', autocomplete: 'current-password' });
  const err = h('div', { class: 'err' });
  const btn = h('button', { class: 'btn block', type: 'button' }, t('btn.login'));
  const submit = async () => {
    err.textContent = '';
    btn.disabled = true;
    try {
      const r = await api('login', 'POST', { username: u.value, password: p.value });
      S.token = r.token; S.user = r.user;
      sessionStorage.setItem('sf_token', r.token);
      sessionStorage.setItem('sf_user', JSON.stringify(r.user));
      go('home');
    } catch (e) { err.textContent = e.message; p.value = ''; }
    btn.disabled = false;
  };
  btn.addEventListener('click', submit);
  p.addEventListener('keydown', e => { if (e.key === 'Enter') submit(); });
  u.addEventListener('keydown', e => { if (e.key === 'Enter') p.focus(); });
  return h('div', { class: 'login' },
    h('div', { class: 'langrow' }, h('button', { class: 'ib', onclick: () => setLang(S.lang === 'ar' ? 'en' : 'ar') }, S.lang === 'ar' ? 'English' : 'العربية')),
    h('div', { class: 'hero' }, LOGO(), h('h1', {}, t('app.name')), h('p', {}, t('app.fullname'))),
    h('div', { class: 'box' },
      h('h2', {}, t('login.welcome')), h('div', { class: 'hint' }, t('login.sub')),
      h('label', {}, t('lbl.username'), u), h('label', {}, t('lbl.password'), p), err, btn,
      h('div', { class: 'hint', style: 'text-align:center;margin-top:12px' }, t('login.hint'))));
}

/* ---------------------------------------------------------------- views */
const VIEWS = {
  async home() {
    const [d] = await Promise.all([api('dashboard'), loadMaster(true)]);
    const k = (label, val, sub, cls) => h('div', { class: 'kpi ' + cls }, h('div', { class: 'kl' }, label), h('div', { class: 'kv' }, val), h('div', { class: 'ks' }, sub));
    const max = Math.max(1, ...d.receiptsDaily, ...d.issuesDaily);
    const bars = d.labels.map((lb, i) => h('div', { class: 'bar' },
      h('div', { class: 'bb' }, h('i', { class: 'r', style: 'height:' + (d.receiptsDaily[i] / max * 100) + '%' }), h('i', { class: 'i', style: 'height:' + (d.issuesDaily[i] / max * 100) + '%' })),
      h('span', {}, lb)));
    const low = d.lowStock.rows.slice(0, 6).map(r => h('div', { class: 'item' },
      h('div', { class: 'main' }, h('div', { class: 't' }, r[1]), h('div', { class: 's' }, r[0] + ' · ' + t('col.min') + ': ' + num(r[5]))),
      h('div', { class: 'e' }, num(r[4]), ' ', badge(Number(r[4]) <= 0 ? 'out' : 'low'))));
    const recent = d.recent.map(r => h('div', { class: 'item', onclick: () => openDoc(r.id, r.type) },
      h('div', { class: 'main' }, h('div', { class: 't' }, r.number), h('div', { class: 's' }, r.date + ' · ' + r.party)),
      h('div', { class: 'e' }, money(r.total), h('div', {}, badge(r.status)))));
    return [
      h('div', { class: 'grid2' },
        k(t('kpi.products'), d.products, t('nav.suppliers') + ': ' + d.suppliers, ''),
        k(t('kpi.value'), money(d.stockValue), t('kpi.valueSub'), 'n'),
        k(t('kpi.receipts'), d.receiptsMonth, money(d.receiptsMonthValue), 'g'),
        k(t('kpi.issues'), d.issuesMonth, money(d.issuesMonthValue), 'b')),
      h('div', { class: 'kpi r', style: 'margin-bottom:12px' }, h('div', { class: 'kl' }, t('kpi.low')), h('div', { class: 'kv' }, d.lowCount + d.outCount), h('div', { class: 'ks' }, t('st.out') + ': ' + d.outCount)),
      h('div', { class: 'card' }, h('h2', {}, t('lbl.last7')), h('div', { class: 'chart' }, bars),
        h('div', { class: 'legend' }, h('span', {}, h('b', { style: 'background:var(--ok)' }), t('kpi.receipts')), h('span', {}, h('b', { style: 'background:var(--accent)' }), t('kpi.issues')))),
      h('div', { class: 'card' }, h('h2', {}, t('rep.low')), low.length ? low : h('div', { class: 'empty' }, '✔')),
      h('div', { class: 'card' }, h('h2', {}, t('lbl.recent')), recent.length ? recent : h('div', { class: 'empty' }, '—'))
    ];
  },

  async stock() {
    const m = await loadMaster(true);
    const q = h('input', { type: 'search', placeholder: t('lbl.search') });
    const wh = h('select', {}, opt('0', t('lbl.allWarehouses')), m.warehouses.map(w => opt(String(w.id), nm(w))));
    const list = h('div', { class: 'card' });
    const draw = () => {
      const wid = Number(wh.value), term = q.value.trim().toLowerCase();
      const rows = m.products.filter(p => p.active).map(p => {
        const qty = m.stock.filter(s => s.productId === p.id && (wid === 0 || s.warehouseId === wid)).reduce((a, s) => a + s.qty, 0);
        return { p, qty };
      }).filter(r => !term || (r.p.code + ' ' + r.p.nameAr + ' ' + r.p.nameEn).toLowerCase().includes(term));
      list.replaceChildren(...(rows.length ? rows.map(({ p, qty }) => {
        const st = stockStatus(qty, p.minStock);
        return h('div', { class: 'item' },
          h('div', { class: 'main' }, h('div', { class: 't' }, nm(p)), h('div', { class: 's' }, p.code + ' · ' + nm(byId(m.categories, p.categoryId)))),
          h('div', { class: 'e' }, num(qty) + ' ' + t('unit.' + p.unit), h('div', {}, badge(st))));
      }) : [h('div', { class: 'empty' }, '—')]));
    };
    q.addEventListener('input', draw);
    wh.addEventListener('change', draw);
    draw();
    return [h('div', { class: 'search' }, q, wh), list];
  },

  async receiving() { return docList('RECEIPT'); },
  async supply() { return docList('ISSUE'); },
  async newdoc(p) { return newDoc(p.type); },

  async more() {
    const item = (ic, label, fn) => h('div', { class: 'item', onclick: fn }, h('div', { class: 'ic' }, ic), h('div', { class: 'main' }, h('div', { class: 't' }, label)), h('div', { class: 'e' }, S.lang === 'ar' ? '‹' : '›'));
    const ents = [['products', '🏷️'], ['categories', '🗂️'], ['suppliers', '🚚'], ['customers', '👥'], ['warehouses', '🏭']];
    const reps = [['LOW', '⚠️'], ['MOVEMENTS', '🔁'], ['VALUATION', '💰'], ['RECEIPTS', '⬇️'], ['ISSUES', '⬆️']];
    return [
      h('div', { class: 'card' }, h('div', { class: 'item', style: 'cursor:default' }, h('div', { class: 'ic' }, '👤'),
        h('div', { class: 'main' }, h('div', { class: 't' }, S.user.fullName), h('div', { class: 's' }, S.user.username + ' · ' + t('role.' + S.user.role))))),
      h('div', { class: 'card menu' }, h('h2', {}, t('nav.products')), ents.map(([e, ic]) => item(ic, t('nav.' + e), () => go('master', { ent: e }, true)))),
      h('div', { class: 'card menu' }, h('h2', {}, t('nav.reports')), reps.map(([r, ic]) => item(ic, t('rep.' + r.toLowerCase()), () => go('report', { type: r }, true)))),
      h('div', { class: 'card menu' },
        item('🌐', S.lang === 'ar' ? 'English' : 'العربية', () => setLang(S.lang === 'ar' ? 'en' : 'ar')),
        item('ℹ️', t('nav.about'), () => go('about', {}, true)),
        item('🚪', t('btn.logout'), logout))
    ];
  },

  async about() {
    return [h('div', { class: 'card' }, h('h2', {}, t('app.name') + ' — ' + t('app.fullname')),
      h('div', { class: 'hint' }, t('about.aimTitle')), h('p', {}, t('about.aim')),
      h('div', { class: 'hint' }, t('about.servicesTitle')), h('p', { style: 'white-space:pre-line' }, t('about.services')))];
  },

  async master(p) { return masterList(p.ent); },
  async report(p) { return reportView(p.type); }
};

/* ---------------------------------------------------------------- documents */
async function docList(type) {
  const [list] = await Promise.all([api('documents?type=' + type), loadMaster(true)]);
  if (!list.length) return h('div', { class: 'empty' }, '—');
  return h('div', { class: 'card' }, list.map(d => h('div', { class: 'item', onclick: () => showDoc(d) },
    h('div', { class: 'main' }, h('div', { class: 't' }, d.number + ' · ' + d.partyName), h('div', { class: 's' }, d.date + ' · ' + d.warehouseName + ' · ' + d.lines.length + ' ' + t('col.items'))),
    h('div', { class: 'e' }, money(d.total), h('div', {}, badge(d.status))))));
}

const openDoc = guard(async (id, type) => {
  const list = await api('documents?type=' + type);
  const d = list.find(x => x.id === id);
  if (d) showDoc(d);
});

function showDoc(d) {
  const m = S.master;
  const lines = d.lines.map(l => {
    const p = byId(m.products, l.productId);
    return h('div', { class: 'item', style: 'cursor:default' },
      h('div', { class: 'main' }, h('div', { class: 't' }, nm(p)), h('div', { class: 's' }, (p ? p.code : '') + ' · ' + num(l.qty) + ' × ' + money(l.unitPrice))),
      h('div', { class: 'e' }, money(l.total)));
  });
  const bg = sheet([
    h('h2', {}, d.number, ' ', badge(d.status)),
    h('div', { class: 'kv2' },
      h('b', {}, t('col.date')), h('span', {}, d.date),
      h('b', {}, t(d.type === 'RECEIPT' ? 'col.supplier' : 'col.customer')), h('span', {}, d.partyName),
      h('b', {}, t('col.warehouse')), h('span', {}, d.warehouseName),
      h('b', {}, t('lbl.reference')), h('span', {}, d.reference || '-'),
      h('b', {}, t('col.user')), h('span', {}, d.userName),
      h('b', {}, t('lbl.notes')), h('span', {}, d.notes || '-')),
    lines,
    h('div', { class: 'total' }, t('col.total') + ': ' + money(d.total)),
    h('div', { class: 'row', style: 'margin-top:14px' },
      h('button', { class: 'btn', onclick: guard(() => printDoc(d.id)) }, t('btn.print')),
      S.user.canCancel && d.status === 'POSTED' ? h('button', { class: 'btn d', onclick: guard(async () => {
        if (!confirm(t('msg.confirmCancel') + ' ' + d.number + '?')) return;
        await api('documents/' + d.id + '/cancel', 'POST');
        bg.remove(); await loadMaster(true); render(); toast(t('msg.saved'));
      }) }, t('btn.cancelDoc')) : null,
      h('button', { class: 'btn s', onclick: () => bg.remove() }, t('btn.close')))
  ]);
}

async function printDoc(id) {
  const r = await fetch('/api/documents/' + id + '/print', { headers: { 'X-Token': S.token, 'X-Lang': S.lang } });
  if (!r.ok) throw new Error(t('err.unexpected'));
  const fr = h('iframe', { class: 'pframe', title: 'voucher' });
  fr.srcdoc = await r.text();
  const bg = sheet([h('div', { class: 'row' },
    h('button', { class: 'btn', onclick: () => { try { fr.contentWindow.focus(); fr.contentWindow.print(); } catch (e) { toast(t('err.unexpected'), true); } } }, t('btn.print')),
    h('button', { class: 'btn s', onclick: () => bg.remove() }, t('btn.close'))), fr], true);
}

async function newDoc(type) {
  const m = await loadMaster(true);
  const rc = type === 'RECEIPT';
  const parties = (rc ? m.suppliers : m.customers).filter(x => x.active);
  const whs = m.warehouses.filter(w => w.active);
  const prods = m.products.filter(p => p.active);
  const lines = [];
  const date = h('input', { type: 'date', value: today() });
  const party = h('select', {}, parties.map(x => opt(String(x.id), x.name)));
  const wh = h('select', {}, whs.map(w => opt(String(w.id), nm(w))));
  const ref = h('input', { type: 'text' });
  const notes = h('input', { type: 'text' });
  const prod = h('select', {}, prods.map(p => opt(String(p.id), p.code + ' — ' + nm(p))));
  const qty = h('input', { type: 'number', step: 'any', min: '0', inputmode: 'decimal', placeholder: t('col.qty') });
  const price = h('input', { type: 'number', step: 'any', min: '0', inputmode: 'decimal', placeholder: t('col.price') });
  const avail = h('div', { class: 'hint' });
  const list = h('div', {});
  const total = h('div', { class: 'total' });
  const stockOf = (wid, pid) => m.stock.filter(s => s.warehouseId === wid && s.productId === pid).reduce((a, s) => a + s.qty, 0);
  const onSel = () => {
    const p = byId(prods, prod.value);
    if (!p) return;
    price.value = p.price;
    avail.textContent = rc ? '' : t('lbl.available') + ': ' + num(stockOf(Number(wh.value), p.id)) + ' ' + t('unit.' + p.unit);
  };
  const redraw = () => {
    list.replaceChildren(...lines.map((l, i) => {
      const p = byId(prods, l.productId);
      return h('div', { class: 'item', style: 'cursor:default' },
        h('div', { class: 'main' }, h('div', { class: 't' }, nm(p)), h('div', { class: 's' }, num(l.qty) + ' × ' + money(l.unitPrice))),
        h('div', { class: 'e' }, money(l.qty * l.unitPrice)),
        h('button', { class: 'ib', style: 'background:#fee2e2;color:#dc2626', onclick: () => { lines.splice(i, 1); redraw(); } }, '✕'));
    }));
    total.textContent = t('col.total') + ': ' + money(lines.reduce((a, l) => a + l.qty * l.unitPrice, 0));
  };
  prod.addEventListener('change', onSel);
  wh.addEventListener('change', onSel);
  onSel(); redraw();
  const add = () => {
    const q = parseFloat(qty.value), pr = parseFloat(price.value);
    if (!prod.value) return toast(t('err.product'), true);
    if (!(q > 0)) return toast(t('err.qty'), true);
    if (!(pr >= 0)) return toast(t('err.negative'), true);
    lines.push({ productId: Number(prod.value), qty: q, unitPrice: pr });
    qty.value = ''; redraw();
  };
  const save = h('button', { class: 'btn g block', type: 'button' }, t('btn.saveNote'));
  save.addEventListener('click', guard(async () => {
    save.disabled = true;
    try {
      const d = await api('documents', 'POST', { type, date: date.value, partyId: Number(party.value), warehouseId: Number(wh.value), reference: ref.value, notes: notes.value, lines });
      await loadMaster(true);
      S.stack = []; S.view = rc ? 'receiving' : 'supply'; S.params = {};
      await render();
      toast(t('msg.savedNote') + ' ' + d.number);
    } finally { save.disabled = false; }
  }));
  return [
    h('div', { class: 'card' },
      h('label', {}, t('col.date'), date),
      h('label', {}, t(rc ? 'col.supplier' : 'col.customer'), party),
      h('label', {}, t('col.warehouse'), wh),
      h('label', {}, t('lbl.reference'), ref),
      h('label', {}, t('lbl.notes'), notes)),
    h('div', { class: 'card' },
      h('label', {}, t('col.product'), prod), avail,
      h('div', { class: 'row' }, h('label', {}, t('col.qty'), qty), h('label', {}, t('col.price'), price)),
      h('button', { class: 'btn block', type: 'button', onclick: add }, '+ ' + t('btn.addLine'))),
    h('div', { class: 'card' }, h('h2', {}, t('col.items')), list, total),
    save
  ];
}

/* ---------------------------------------------------------------- master data */
const ENT = {
  products: {
    fields: m => [
      { k: 'code', l: 'col.code', req: true }, { k: 'nameAr', l: 'lbl.nameAr' }, { k: 'nameEn', l: 'lbl.nameEn' },
      { k: 'categoryId', l: 'col.category', sel: m.categories.map(c => [c.id, nm(c)]), num: true },
      { k: 'unit', l: 'col.unit', sel: ['PCS', 'BOX', 'CARTON', 'KG', 'LITER', 'METER', 'SET'].map(u => [u, t('unit.' + u)]) },
      { k: 'minStock', l: 'col.min', type: 'number' }, { k: 'price', l: 'col.price', type: 'number' }, { k: 'active', l: 'lbl.active', type: 'checkbox' }],
    row: (o, m) => [nm(o), o.code + ' · ' + nm(byId(m.categories, o.categoryId)), money(o.price)],
    blank: m => ({ code: '', nameAr: '', nameEn: '', categoryId: m.categories[0] ? m.categories[0].id : 0, unit: 'PCS', minStock: 0, price: 0, active: true })
  },
  categories: {
    fields: () => [{ k: 'nameAr', l: 'lbl.nameAr' }, { k: 'nameEn', l: 'lbl.nameEn' }],
    row: o => [nm(o), '', ''], blank: () => ({ nameAr: '', nameEn: '' })
  },
  suppliers: {
    fields: () => [{ k: 'name', l: 'lbl.name', req: true }, { k: 'phone', l: 'lbl.phone' }, { k: 'email', l: 'lbl.email' }, { k: 'address', l: 'lbl.address' }, { k: 'active', l: 'lbl.active', type: 'checkbox' }],
    row: o => [o.name, o.phone || '', o.active ? '' : '✘'], blank: () => ({ name: '', phone: '', email: '', address: '', active: true })
  },
  customers: {
    fields: () => [{ k: 'name', l: 'lbl.name', req: true }, { k: 'phone', l: 'lbl.phone' }, { k: 'email', l: 'lbl.email' }, { k: 'address', l: 'lbl.address' }, { k: 'active', l: 'lbl.active', type: 'checkbox' }],
    row: o => [o.name, o.phone || '', o.active ? '' : '✘'], blank: () => ({ name: '', phone: '', email: '', address: '', active: true })
  },
  warehouses: {
    fields: () => [{ k: 'code', l: 'col.code', req: true }, { k: 'nameAr', l: 'lbl.nameAr' }, { k: 'nameEn', l: 'lbl.nameEn' }, { k: 'location', l: 'lbl.location' }, { k: 'active', l: 'lbl.active', type: 'checkbox' }],
    row: o => [nm(o), o.code + ' · ' + (o.location || ''), o.active ? '' : '✘'], blank: () => ({ code: '', nameAr: '', nameEn: '', location: '', active: true })
  }
};

async function masterList(ent) {
  const m = await loadMaster(true);
  const cfg = ENT[ent];
  const items = m[ent];
  if (!items.length) return h('div', { class: 'empty' }, '—');
  const q = h('input', { type: 'search', placeholder: t('lbl.search') });
  const list = h('div', { class: 'card' });
  const draw = () => {
    const term = q.value.trim().toLowerCase();
    list.replaceChildren(...items.filter(o => !term || JSON.stringify(o).toLowerCase().includes(term)).map(o => {
      const r = cfg.row(o, m);
      return h('div', { class: 'item', onclick: () => masterForm(ent, o) },
        h('div', { class: 'main' }, h('div', { class: 't' }, r[0]), h('div', { class: 's' }, r[1])), h('div', { class: 'e' }, r[2]));
    }));
  };
  q.addEventListener('input', draw);
  draw();
  return [h('div', { class: 'search' }, q), list];
}

function masterForm(ent, obj) {
  const m = S.master;
  const cfg = ENT[ent];
  const data = obj ? { ...obj } : cfg.blank(m);
  const canEdit = S.user.canEditMaster;
  const inputs = cfg.fields(m).map(f => {
    let el;
    if (f.sel) { el = h('select', {}, f.sel.map(([v, l]) => opt(String(v), l, String(data[f.k]) === String(v)))); }
    else if (f.type === 'checkbox') { el = h('input', { type: 'checkbox' }); el.checked = !!data[f.k]; }
    else { el = h('input', { type: f.type || 'text', step: f.type === 'number' ? 'any' : null, value: data[f.k] }); }
    if (!canEdit) el.disabled = true;
    return { f, el };
  });
  const bg = sheet([
    h('h2', {}, t('nav.' + ent) + ' — ' + t(obj ? 'btn.edit' : 'btn.add')),
    inputs.map(({ f, el }) => f.type === 'checkbox' ? h('label', { class: 'chk' }, el, t(f.l)) : h('label', {}, t(f.l) + (f.req ? ' *' : ''), el)),
    canEdit ? h('div', { class: 'row', style: 'margin-top:16px' },
      h('button', { class: 'btn g', onclick: guard(async () => {
        const body = { ...data };
        for (const { f, el } of inputs) {
          let v = f.type === 'checkbox' ? el.checked : el.value;
          if (f.type === 'number' || f.num) v = Number(v);
          if (f.req && String(v).trim() === '') throw new Error(t('err.required'));
          body[f.k] = v;
        }
        await api(ent, 'POST', body);
        bg.remove(); await loadMaster(true); await render(); toast(t('msg.saved'));
      }) }, t('btn.save')),
      obj ? h('button', { class: 'btn d', onclick: guard(async () => {
        if (!confirm(t('msg.confirmDelete'))) return;
        await api(ent + '/' + obj.id, 'DELETE');
        bg.remove(); await loadMaster(true); await render(); toast(t('msg.saved'));
      }) }, t('btn.delete')) : null,
      h('button', { class: 'btn s', onclick: () => bg.remove() }, t('btn.cancel')))
      : h('button', { class: 'btn s block', onclick: () => bg.remove() }, t('btn.close'))
  ]);
}

/* ---------------------------------------------------------------- reports */
async function reportView(type) {
  const dated = ['MOVEMENTS', 'RECEIPTS', 'ISSUES'].includes(type);
  const first = today().slice(0, 8) + '01';
  const from = h('input', { type: 'date', value: first });
  const to = h('input', { type: 'date', value: today() });
  const box = h('div', { class: 'scroll' });
  const run = guard(async () => {
    const q = 'report?type=' + type + (dated ? '&from=' + from.value + '&to=' + to.value : '');
    const r = await api(q);
    if (!r.rows.length) { box.replaceChildren(h('div', { class: 'empty' }, '—')); return; }
    box.replaceChildren(h('table', {}, h('thead', {}, h('tr', {}, r.headers.map(x => h('th', {}, x)))),
      h('tbody', {}, r.rows.map(row => h('tr', {}, row.map(c => h('td', {}, typeof c === 'number' ? num(c) : String(c))))))));
  });
  const head = dated ? h('div', { class: 'card' }, h('div', { class: 'row' }, h('label', {}, t('lbl.from'), from), h('label', {}, t('lbl.to'), to)),
    h('button', { class: 'btn block', onclick: run }, t('btn.run'))) : null;
  await run();
  return [head, box];
}

/* ---------------------------------------------------------------- start */
(async function start() {
  try {
    S.dict = await (await fetch('/api/i18n')).json();
  } catch (e) { /* offline: keys will be shown */ }
  render();
})();
