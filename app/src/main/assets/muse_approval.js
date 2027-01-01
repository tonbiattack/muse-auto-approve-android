/*
 * muse.ai の承認カードを読み取り、Kotlin 側の判断に従ってボタンを押すスクリプト。
 *
 * 設計方針:
 *  - 判定（何を許可してよいか）は Kotlin 側の ApprovalPolicy が持つ。ここは DOM の読み取りとクリックだけを行う。
 *  - 許可/拒否ボタンの文字判定に使う正規表現は Kotlin から configure() で渡す（判定の正本を1か所に保つ）。
 *  - クリック対象は必ず「許可」系のボタンに限る。拒否ボタンはカードの特定にしか使わない。
 *  - 同じカードを連続で押さないよう、クリック後は少しの間そのカードを触らない。
 */
(function () {
  'use strict';

  if (window.__MAA_ANDROID_RUNTIME__ && window.__MAA_ANDROID_RUNTIME__.alive) return;

  var CARD_SELECTOR = '[data-testid="hatch-inline-approval-card"]:not([data-hatch-background-approval-surface="true"])';
  var BACKGROUND_SURFACE_SELECTOR =
    '[data-testid="hatch-inline-approval-card"][data-hatch-background-approval-surface="true"], [data-hatch-background-approval-surface]';
  var APPROVAL_SURFACE_SELECTOR =
    '[data-testid="hatch-inline-approval-card"], [data-hatch-approval-surface], [data-hatch-background-approval-surface]';
  var PANEL_CARD_SELECTOR = '[data-testid="hatch-inline-approval-card"][data-hatch-approval-surface="panel"]';
  var SUB_APPROVAL_SELECTOR = '[role="button"][aria-expanded]';
  var PRIMARY_SELECTOR = '[data-hatch-approval-primary-action="true"]';
  var MENU_SELECTOR = '[aria-haspopup="menu"]';
  var BUTTON_SELECTOR = 'button, [role="button"]';
  var ID_ATTR = 'data-maa-approval-id';
  var POLICY_ATTR = 'data-maa-policy';
  var SITE_ATTR = 'data-maa-site';
  var PENDING_ATTR = 'data-maa-pending';
  var CHAT_ROW_SELECTOR = '[data-testid="hatch-thread-row"][data-slot="context-menu-trigger"]';

  var MAX_DEPTH = 6;
  var MAX_CONTEXT_TEXT = 1500;
  var MENU_WAIT_MS = 900;
  var SETTLE_MS = 1000;
  var SCAN_DEBOUNCE_MS = 250;
  var HEARTBEAT_MS = 15000;
  var SCAN_INTERVAL_MS = 2000;

  var RT = window.__MAA_ANDROID_RUNTIME__ = {
    alive: true,
    config: null,
    regex: null,
    tokens: new Map(),
    nodeTokens: new WeakMap(),
    nextToken: 1,
    settleUntil: new WeakMap(),
    lastSignature: '',
    lastHeartbeat: 0,
    lastChats: '',
    queryClient: null,
    observer: null,
    timer: null,
    pendingTimer: null
  };

  /* ----------------------------- helpers ----------------------------- */

  function textOf(el) {
    if (!el) return '';
    return String(el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
  }

  function buttonLabel(el) {
    var text = textOf(el);
    if (text) return text;
    return String(el.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim();
  }

  function isClickable(el) {
    if (!el || el.disabled || el.getAttribute('aria-disabled') === 'true') return false;
    return el.getClientRects().length > 0;
  }

  function matchesAny(el, selector) {
    try {
      return el.matches(selector);
    } catch (e) {
      return false;
    }
  }

  /* --------------------------- bridge (MAIN world) --------------------------- */

  function fiberOf(el) {
    if (!el) return null;
    var key = Object.keys(el).find(function (k) { return k.indexOf('__reactFiber$') === 0; });
    return key ? el[key] : null;
  }

  function isApproval(value) {
    return !!value && typeof value === 'object' && typeof value.approvalId === 'string';
  }

  // 上にたどって、props に審批データを持つ最初のコンポーネントを探す。バッチカードの各項目は単体、カード全体は配列。
  function approvalsOf(el) {
    var max = 50000;
    var fiber = fiberOf(el);
    for (var i = 0; fiber && i < 12; i++, fiber = fiber.return) {
      var props = fiber.memoizedProps;
      if (!props || typeof props !== 'object') continue;
      var keys = Object.keys(props);
      for (var j = 0; j < keys.length; j++) {
        var value = props[keys[j]];
        if (isApproval(value)) return [value];
        if (Array.isArray(value) && value.length && value.every(isApproval)) return value;
      }
    }
    return [];
  }

  function destinationOf(approval) {
    var m = String(approval.payloadPreview == null ? '' : approval.payloadPreview).match(/^Destination:\s*(\S+)/m);
    if (!m) return '';
    try { return new URL(m[1]).hostname; } catch (e) { return ''; }
  }

  function setAttr(el, name, value) {
    if (!value) {
      if (el.hasAttribute(name)) el.removeAttribute(name);
    } else if (el.getAttribute(name) !== value) {
      el.setAttribute(name, value);
    }
  }

  function markItems() {
    var nodes = document.querySelectorAll(CARD_SELECTOR + ', ' + SUB_APPROVAL_SELECTOR);
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      if (!matchesAny(el, CARD_SELECTOR) && !el.closest('section, [data-testid="hatch-inline-approval-card"]')) continue;
      var approvals = approvalsOf(el);
      var one = approvals.length === 1 ? approvals[0] : null;
      setAttr(el, ID_ATTR, one && one.approvalId);
      setAttr(el, POLICY_ATTR, one && one.policySubject);
      setAttr(el, SITE_ATTR, one && destinationOf(one));
    }
  }

  function findQueryClient() {
    if (RT.queryClient) return RT.queryClient;
    var start = fiberOf(document.querySelector('[data-testid]') || document.body);
    if (!start) return null;
    var root = start;
    while (root.return) root = root.return;
    var stack = [root];
    for (var n = 0; stack.length && n < 50000; n++) {
      var fiber = stack.pop();
      var value = fiber.memoizedProps && fiber.memoizedProps.value;
      if (value && typeof value.getQueryCache === 'function') {
        RT.queryClient = value;
        return value;
      }
      if (fiber.sibling) stack.push(fiber.sibling);
      if (fiber.child) stack.push(fiber.child);
    }
    return null;
  }

  // すべての待審 ID（ほかのチャット・予定タスクを含む）を html に付ける
  function markPending() {
    var client = findQueryClient();
    if (!client) return;
    var all = client.getQueryCache().getAll();
    var query = null;
    for (var i = 0; i < all.length; i++) {
      var data = all[i].state && all[i].state.data;
      if (data && Array.isArray(data.pending) && Array.isArray(data.recent)) { query = all[i]; break; }
    }
    if (!query) return;
    var ids = query.state.data.pending
      .filter(function (a) { return isApproval(a) && !a.decidedAtMs; })
      .map(function (a) { return a.approvalId; })
      .join(' ');
    setAttr(document.documentElement, PENDING_ATTR, ids);
  }

  function bridgeTick() {
    try {
      markItems();
      markPending();
    } catch (e) {
      console.warn('[MAA] bridge failed', e);
    }
  }

  /* ---------------------------- card detection ---------------------------- */

  function findAllowButtons(scope) {
    if (!RT.regex) return null;
    var always = null;
    var once = null;
    var menu = scope.querySelector(MENU_SELECTOR);
    var nodes = scope.querySelectorAll(BUTTON_SELECTOR);
    for (var i = 0; i < nodes.length; i++) {
      var b = nodes[i];
      if (!isClickable(b)) continue;
      var text = buttonLabel(b);
      // メニューを開くだけのボタンを「今回だけ許可」と取り違えない。
      // 取り違えると、許可せずメニューを開いたままにして承認が進まなくなる。
      var menuTrigger = b.hasAttribute('aria-haspopup') || b.hasAttribute('aria-expanded');
      if (menuTrigger) continue;
      if (!always && RT.regex.always.test(text)) always = b;
      else if (!once && (RT.regex.once.test(text) || matchesAny(b, PRIMARY_SELECTOR))) once = b;
    }
    if (!always && !once && !menu) return null;
    return { always: always, once: once, menu: menu };
  }

  function hasDeny(scope) {
    if (!RT.regex) return false;
    var nodes = scope.querySelectorAll(BUTTON_SELECTOR);
    for (var i = 0; i < nodes.length; i++) {
      if (RT.regex.deny.test(buttonLabel(nodes[i])) && isClickable(nodes[i])) return true;
    }
    return false;
  }

  // ボタン以外の文字がある最初の親をカード本文とみなす。外聯審批らしい文字が無ければ null。
  function approvalBody(node) {
    for (var i = 0; node && i < MAX_DEPTH; i++, node = node.parentElement) {
      var text = textOf(node);
      var buttons = node.querySelectorAll(BUTTON_SELECTOR);
      for (var j = 0; j < buttons.length; j++) text = text.split(buttonLabel(buttons[j])).join(' ');
      text = text.replace(/\s+/g, ' ').trim();
      if (!text) continue;
      return text.length <= MAX_CONTEXT_TEXT && RT.regex.context.test(text) ? node : null;
    }
    return null;
  }

  function subHeading(item) {
    var head = item.querySelector('span[title]');
    if (!head) return '';
    var parts = [];
    for (var i = 0; i < head.childNodes.length; i++) parts.push(head.childNodes[i].textContent || '');
    return parts.join(' ').replace(/\s+/g, ' ').trim();
  }

  function tokenFor(node) {
    var token = RT.nodeTokens.get(node);
    if (token && RT.tokens.has(token) && RT.tokens.get(token).node === node) return token;
    token = RT.nextToken++;
    RT.nodeTokens.set(node, token);
    return token;
  }

  function bodyWithoutButtons(body) {
    var text = textOf(body);
    var buttons = body.querySelectorAll(BUTTON_SELECTOR);
    for (var i = 0; i < buttons.length; i++) {
      var label = buttonLabel(buttons[i]);
      if (label) text = text.split(label).join(' ');
    }
    return text.replace(/\s+/g, ' ').trim();
  }

  function cardDescriptor(node, body, buttons, heading) {
    var token = tokenFor(node);
    RT.tokens.set(token, { node: node, body: body, buttons: buttons, preview: false });
    return {
      t: token,
      text: bodyWithoutButtons(body),
      heading: heading || '',
      policy: node.getAttribute(POLICY_ATTR) || '',
      site: node.getAttribute(SITE_ATTR) || '',
      approvalId: node.getAttribute(ID_ATTR) || '',
      surface: (node.closest('[data-testid="hatch-inline-approval-card"]') || node).getAttribute('data-hatch-approval-surface') || '',
      preview: false,
      hasAlways: !!buttons.always,
      hasOnce: !!buttons.once,
      u: String(location.href || '').slice(0, 500)
    };
  }

  function previewDescriptor(preview, surface, reviewRow) {
    var token = tokenFor(preview);
    RT.tokens.set(token, {
      node: preview, body: preview, buttons: null, preview: true, reviewRow: reviewRow
    });
    // review 行だけ行全体の文字・属性を使う。panel のプレビューは従来どおり
    // ボタン自身だけを見る（カード本体の文字で判定を変えない）。
    var holder = reviewRow || preview;
    function attr(name) {
      return preview.getAttribute(name) || holder.getAttribute(name) || '';
    }
    return {
      t: token,
      text: textOf(holder) || textOf(preview),
      heading: '',
      policy: attr(POLICY_ATTR),
      site: attr(SITE_ATTR),
      approvalId: attr(ID_ATTR),
      surface: surface || 'panel',
      preview: true,
      hasAlways: false,
      hasOnce: false,
      u: String(location.href || '').slice(0, 500)
    };
  }

  // 入力欄の上に出る「一項工作需要檢閱 / 檢閱」行。開くと承認カードが出る
  // 形態が実機で確認された。ただし「檢閱」単体のボタンは一般の閲覧操作にも
  // 出るので、行全体に「需要檢閱」級の具体的な文言がある場合だけ対象にする。
  var REVIEW_ROW_TEXT = /(需要檢閱|需要審閱|需要审阅|needs review|review required|レビューが必要|承認が必要|確認が必要)/i;
  var REVIEW_ACTION_TEXT = /^(檢閱|審閱|审阅|review|レビュー|確認(?:する)?|開く|表示)$/i;
  var BACKGROUND_ACTION_TEXT = /^(確認(?:する)?|檢閱|審閱|审阅|review|レビュー|開く|表示)$/i;
  var BACKGROUND_REVIEW_TEXT = /(需要檢閱|需要審閱|需要审阅|needs review|review required|レビューが必要|承認が必要)/i;

  // Compact review row observed on Android: a marked div with separate
  // title and action wrappers. Its native review button has no aria-expanded.
  function markedReviewButton(row) {
    if (!RT.regex || row.tagName !== 'DIV' || !matchesAny(row, APPROVAL_SURFACE_SELECTOR) ||
        row.childElementCount !== 2 || row.querySelector(PRIMARY_SELECTOR)) return null;
    var first = row.firstElementChild;
    var last = row.lastElementChild;
    if (first.tagName !== 'DIV' || last.tagName !== 'DIV' ||
        first.childElementCount !== 1 || last.childElementCount !== 1) return null;
    var title = first.firstElementChild;
    var button = last.firstElementChild;
    if (title.tagName !== 'P' || button.tagName !== 'BUTTON' ||
        row.querySelectorAll(BUTTON_SELECTOR + ', a[href]').length !== 1) return null;
    if (button.hasAttribute('aria-expanded') || button.hasAttribute('aria-haspopup') ||
        button.hasAttribute('aria-controls') || button.closest('[hidden], [inert], [aria-hidden="true"]') ||
        (button.form && button.type === 'submit')) return null;
    return REVIEW_ROW_TEXT.test(title.textContent || '') &&
      REVIEW_ACTION_TEXT.test(buttonLabel(button)) && isClickable(button) ? button : null;
  }

  // 別チャット・スケジュールの承認は「Muse 承認が必要です」のような
  // バックグラウンド承認バナーとして出る。上流と同じく surface 内の
  // 開くためのボタンだけを押す。許可/拒否ボタンは絶対に展開扱いしない。
  function backgroundReviewButton(row) {
    if (!RT.regex || !matchesAny(row, BACKGROUND_SURFACE_SELECTOR) ||
        row.closest('[hidden], [inert], [aria-hidden="true"]')) return null;
    var nodes = row.matches(BUTTON_SELECTOR) ? [row] : row.querySelectorAll(BUTTON_SELECTOR);
    var surfaceText = textOf(row);
    for (var i = 0; i < nodes.length; i++) {
      var button = nodes[i];
      if (!isClickable(button)) continue;
      var label = buttonLabel(button);
      if (!label || RT.regex.always.test(label) || RT.regex.once.test(label) || RT.regex.deny.test(label)) continue;
      if (button.hasAttribute('aria-expanded') || button.hasAttribute('aria-haspopup') ||
          button.hasAttribute('aria-controls') || button.hasAttribute('aria-pressed') ||
          (button.form && button.type === 'submit')) continue;
      var opensApproval = BACKGROUND_ACTION_TEXT.test(label) || BACKGROUND_REVIEW_TEXT.test(label) ||
        (surfaceText && label === surfaceText);
      if (opensApproval) return button;
    }
    return null;
  }

  function collect() {
    var out = [];
    var seen = new Set();

    var cards = document.querySelectorAll(CARD_SELECTOR);
    for (var i = 0; i < cards.length; i++) {
      var card = cards[i];
      var itemNodes = card.querySelectorAll(SUB_APPROVAL_SELECTOR);
      var scopes = [];
      for (var j = 0; j < itemNodes.length; j++) {
        if (itemNodes[j].querySelector(PRIMARY_SELECTOR)) {
          scopes.push({ node: itemNodes[j], heading: subHeading(itemNodes[j]) });
        }
      }
      if (!scopes.length) scopes.push({ node: card, heading: '' });
      for (var k = 0; k < scopes.length; k++) {
        var scope = scopes[k];
        var marked = scope.node.hasAttribute(ID_ATTR);
        if (!marked && !hasDeny(scope.node)) continue;
        var buttons = findAllowButtons(scope.node);
        if (!buttons) continue;
        out.push(cardDescriptor(scope.node, card, buttons, scope.heading));
        seen.add(scope.node);
      }
    }

    // マーキングが無い古い/別レイアウト用のフォールバック: 拒否ボタンから上にたどる
    var allButtons = document.querySelectorAll(BUTTON_SELECTOR);
    for (var n = 0; n < allButtons.length; n++) {
      var deny = allButtons[n];
      if (deny.closest(CARD_SELECTOR) || seen.has(deny)) continue;
      if (!RT.regex || !RT.regex.deny.test(buttonLabel(deny)) || !isClickable(deny)) continue;
      var node = deny.parentElement;
      for (var depth = 0; node && depth < MAX_DEPTH; depth++, node = node.parentElement) {
        if (seen.has(node)) break;
        var allow = findAllowButtons(node);
        if (!allow) continue;
        var body = approvalBody(node);
        if (body) {
          out.push(cardDescriptor(node, body, allow, ''));
          seen.add(node);
        }
        break;
      }
    }

    // 右側パネルの「承認待ち」は1件だけ展開され、ほかはプレビュー行になる
    var panelCard = document.querySelector(PANEL_CARD_SELECTOR);
    var panel = panelCard && panelCard.closest('section');
    if (panel) {
      var previews = panel.querySelectorAll('button[aria-expanded="false"]');
      for (var p = 0; p < previews.length; p++) {
        if (previews[p].closest(CARD_SELECTOR) || !isClickable(previews[p])) continue;
        out.push(previewDescriptor(previews[p]));
      }
    }

    // ほかのチャットの承認は、入力欄の上に畳まれた「需要檢閱」行として
    // 出ることがある。そのままでは許可ボタンが見えないので、プレビューとして
    // 開いてから判定する。構造と文言が厳密に一致する行だけを対象にする。
    var markedRows = document.querySelectorAll(APPROVAL_SURFACE_SELECTOR);
    for (var m = 0; m < markedRows.length; m++) {
      // すでに本体として見えているカードの中の行は二重に開かない。
      var hostCard = markedRows[m].closest(CARD_SELECTOR);
      if (hostCard && hostCard !== markedRows[m]) continue;
      var review = markedReviewButton(markedRows[m]);
      if (review && !seen.has(review)) {
        out.push(previewDescriptor(review, 'review', markedRows[m]));
        seen.add(review);
      }
    }

    // 日本語UIの「Muse 承認が必要です」バナーは上の厳密な review 行の形に
    // ならないことがあるため、surface 内の開くボタンを直接プレビュー扱いにする。
    var backgroundRows = document.querySelectorAll(BACKGROUND_SURFACE_SELECTOR);
    for (var b = 0; b < backgroundRows.length; b++) {
      var background = backgroundReviewButton(backgroundRows[b]);
      if (background && !seen.has(background)) {
        out.push(previewDescriptor(background, 'review', backgroundRows[b]));
        seen.add(background);
      }
    }

    return out;
  }

  function cleanupTokens() {
    RT.tokens.forEach(function (entry, token) {
      var live = entry && entry.node && entry.node.isConnected;
      if (!live) RT.tokens.delete(token);
    });
  }

  /* ----------------------------- reporting ----------------------------- */

  function reportChats() {
    if (!window.MuseApprove) return;
    var rows = document.querySelectorAll(CHAT_ROW_SELECTOR);
    var names = [];
    for (var i = 0; i < rows.length; i++) {
      var title = rows[i].querySelector('[title]');
      var name = title && title.getAttribute('title');
      if (name && names.indexOf(name) === -1) names.push(name);
    }
    if (!names.length) return;
    var json = JSON.stringify(names);
    if (json === RT.lastChats) return;
    RT.lastChats = json;
    try { window.MuseApprove.onChats(json); } catch (e) { /* bridge is optional */ }
  }

  function report(force) {
    if (!RT.alive || !window.MuseApprove) return;
    // 自動承認がオフでもカードは必ず集めて送る。押すかどうかは Kotlin 側が決めるので、
    // ここで止めると「オフの間に何が承認待ちだったか」が履歴に残らなくなる。
    var cards = collect();
    cleanupTokens();
    var payload = JSON.stringify(cards);
    var now = Date.now();
    if (!force && payload === RT.lastSignature && now - RT.lastHeartbeat < HEARTBEAT_MS) return;
    RT.lastSignature = payload;
    RT.lastHeartbeat = now;
    try { window.MuseApprove.onCards(payload); } catch (e) { /* bridge is optional */ }
    reportChats();
    reportTasks(force);
  }

  /* ------------------------------ clicking ------------------------------ */

  function closeMenu(menu) {
    if (menu && menu.getAttribute('aria-expanded') === 'true') {
      document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    }
  }

  // メニューを開いて、条件に合う項目が出るまで待つ（最大 MENU_WAIT_MS）。
  function openMenuItem(menu, test) {
    return new Promise(function (resolve) {
      if (menu.getAttribute('aria-expanded') !== 'true') {
        menu.dispatchEvent(new PointerEvent('pointerdown', {
          bubbles: true, cancelable: true, button: 0, pointerType: 'mouse'
        }));
      }
      var waited = 0;
      var timer = setInterval(function () {
        waited += 100;
        var list = document.getElementById(menu.getAttribute('aria-controls') || '');
        if (list) {
          var items = list.querySelectorAll('[role="menuitem"]');
          for (var i = 0; i < items.length; i++) {
            if (test(buttonLabel(items[i]))) {
              clearInterval(timer);
              resolve(items[i]);
              return;
            }
          }
        }
        if (waited >= MENU_WAIT_MS) {
          clearInterval(timer);
          // 目的の項目が無いときはメニューを閉じてから戻す。開いたままにすると
          // 元の許可ボタンが覆われ、次の走査でも同じカードを押せなくなる。
          closeMenu(menu);
          resolve(null);
        }
      }, 100);
    });
  }

  function clickAndReport(el, kind) {
    if (!el || !el.isConnected || !isClickable(el)) return 'gone';
    el.click();
    return kind;
  }

  async function clickAllow(entry, preferAlways) {
    var buttons = entry.buttons;
    if (!buttons) return 'gone';

    if (preferAlways && !buttons.always && buttons.once && buttons.menu && isClickable(buttons.menu)) {
      var alwaysItem = await openMenuItem(buttons.menu, function (label) {
        return RT.regex.always.test(label);
      });
      if (alwaysItem) return clickAndReport(alwaysItem, 'always');
      // メニューに「常に許可」が無くても、画面に見えている単発の許可は押す。
      // ここで諦めると、単発ボタンしか出さないカードが永久に承認されない。
      await new Promise(function (resolve) { setTimeout(resolve, 100); });
    }

    // 「今回だけ」しか選んでいないのに「常に許可」を押すと権限が強くなるため、
    // 単発の許可ボタンが無いカードではメニューから単発項目を探し、無ければ何もしない。
    if (!preferAlways && !buttons.once && buttons.always && buttons.menu && isClickable(buttons.menu)) {
      var onceItem = await openMenuItem(buttons.menu, function (label) {
        return RT.regex.once.test(label) && !RT.regex.always.test(label);
      });
      return onceItem ? clickAndReport(onceItem, 'once') : 'gone';
    }

    // 許可ボタン自体がメニューを開くだけのカードもある。選択肢が画面に無いので、
    // メニューを開いて許可項目を探す（常に許可を優先、無ければ今回だけ）。
    if (!buttons.always && !buttons.once && buttons.menu && isClickable(buttons.menu)) {
      if (preferAlways) {
        var menuAlways = await openMenuItem(buttons.menu, function (label) {
          return RT.regex.always.test(label);
        });
        if (menuAlways) return clickAndReport(menuAlways, 'always');
        await new Promise(function (resolve) { setTimeout(resolve, 100); });
      }
      var menuItem = await openMenuItem(buttons.menu, function (label) {
        return RT.regex.once.test(label) && !RT.regex.always.test(label);
      });
      return menuItem ? clickAndReport(menuItem, 'once') : 'gone';
    }

    var target = preferAlways ? (buttons.always || buttons.once) : buttons.once;
    if (!target) return 'gone';
    return clickAndReport(target, target === buttons.always ? 'always' : 'once');
  }

  function applyCommands(json) {
    var actions;
    try {
      actions = typeof json === 'string' ? JSON.parse(json) : json;
    } catch (e) {
      return;
    }
    if (!Array.isArray(actions)) return;
    // 押してよいかの判断は Kotlin 側が済ませている。ここで enabled を見ると、
    // 自動承認オフのときに「今回だけ許可」も実行できなくなる。
    if (!RT.alive) return;
    actions.forEach(function (action) {
      var entry = RT.tokens.get(action.t);
      if (!entry || !entry.node || !entry.node.isConnected) {
        notifyResult(action.c, 'gone');
        return;
      }
      if (action.a === 'expand') {
        // 展開は中身を読むための操作。review 行は実行直前にもう一度、
        // 同じ構造・文言のボタンであることを確認してから押す。
        if (!entry.preview) return;
        if (entry.reviewRow && markedReviewButton(entry.reviewRow) !== entry.node &&
            backgroundReviewButton(entry.reviewRow) !== entry.node) return;
        if (isClickable(entry.node)) entry.node.click();
        return;
      }
      if (RT.settleUntil.get(entry.body) > Date.now()) return;
      RT.settleUntil.set(entry.body, Date.now() + SETTLE_MS);
      clickAllow(entry, !!action.p).then(function (kind) {
        notifyResult(action.c, kind);
        schedule(600);
      }).catch(function () {
        notifyResult(action.c, 'failed');
      });
    });
  }

  function notifyResult(clickId, kind) {
    if (!clickId) return;
    try { window.MuseApprove.onClickResult(String(clickId), String(kind || 'failed')); } catch (e) { /* bridge is optional */ }
  }

  /* ------------------------------ task status ------------------------------ */

  // タスクの完了/失敗は DOM ではなく react-query のキャッシュから拾う。
  // Muse 側の内部表現に依存するため、見つからないときは何も送らない（誤検知より無通知を選ぶ）。
  var TASK_DONE = ['completed', 'complete', 'done', 'succeeded', 'success', 'finished'];
  var TASK_FAILED = ['failed', 'error', 'errored', 'failure', 'cancelled', 'canceled'];
  var TASK_SCAN_MS = 5000;
  var TASK_MAX_NODES = 400;
  var TASK_STATES = Object.create(null); // id -> 最後に見た終端状態
  var lastTaskScan = 0;

  function statusOf(value) {
    if (!value || typeof value !== 'object') return null;
    var status = value.status || value.state || value.phase;
    if (typeof status !== 'string') return null;
    var s = status.toLowerCase();
    if (TASK_DONE.indexOf(s) !== -1) return 'completed';
    if (TASK_FAILED.indexOf(s) !== -1) return 'failed';
    return null;
  }

  function taskKey(obj) {
    var id = obj.chatId || obj.threadId || obj.taskId || obj.id;
    return id === undefined || id === null ? '' : String(id);
  }

  function chatNameOf(obj) {
    var name = obj.chatName || (obj.chat && obj.chat.name) || obj.title || obj.name;
    return typeof name === 'string' ? name.trim().slice(0, 80) : '';
  }

  function findQueryClient() {
    if (RT.queryClient) return RT.queryClient;
    var nodes = document.querySelectorAll('body *');
    for (var i = 0; i < nodes.length && i < 400; i++) {
      var el = nodes[i];
      for (var key in el) {
        if (key.indexOf('__reactFiber$') !== 0) continue;
        var fiber = el[key];
        for (var d = 0; fiber && d < 20; d++) {
          var props = fiber.memoizedProps;
          var client = props && props.client;
          if (client && typeof client.getQueryCache === 'function') {
            RT.queryClient = client;
            return client;
          }
          fiber = fiber.return;
        }
      }
    }
    return null;
  }

  // 直近のキャッシュを浅く走査し、非終端→終端の遷移だけを返す。初回観測は記録のみ。
  function collectTaskTransitions(now) {
    var client = findQueryClient();
    if (!client) return [];
    var cache = client.getQueryCache();
    var queries = cache && typeof cache.getAll === 'function' ? cache.getAll() : [];
    var events = [];
    var seen = 0;
    for (var i = 0; i < queries.length && seen < TASK_MAX_NODES; i++) {
      var stack = [queries[i] && queries[i].state && queries[i].state.data];
      var visits = 0;
      while (stack.length && seen < TASK_MAX_NODES && visits < 400) {
        var node = stack.shift();
        visits++;
        if (!node || typeof node !== 'object') continue;
        seen++;
        var status = statusOf(node);
        if (status) {
          var key = taskKey(node);
          if (key) {
            var prev = TASK_STATES[key];
            TASK_STATES[key] = status;
            if (prev && prev !== status) {
              events.push({ id: key, chat: chatNameOf(node), status: status, at: now });
            }
          }
        }
        if (Array.isArray(node)) {
          for (var j = 0; j < node.length && j < 50; j++) stack.push(node[j]);
        } else {
          var keys = Object.keys(node);
          for (var k = 0; k < keys.length && k < 30; k++) {
            var v = node[keys[k]];
            if (v && typeof v === 'object') stack.push(v);
          }
        }
      }
    }
    return events;
  }

  function reportTasks(force) {
    if (!RT.alive || !window.MuseApprove || !window.MuseApprove.onTasks) return;
    var now = Date.now();
    if (!force && now - lastTaskScan < TASK_SCAN_MS) return;
    // 画面が隠れている間は走査しない。復帰時に再同期して、その間の遷移を拾う。
    if (document.visibilityState === 'hidden') return;
    lastTaskScan = now;
    var events = collectTaskTransitions(now);
    if (!events.length) return;
    try { window.MuseApprove.onTasks(JSON.stringify(events)); } catch (e) { /* bridge is optional */ }
  }

  /* ------------------------------ lifecycle ------------------------------ */

  function schedule(delay) {
    if (!RT.alive) return;
    if (RT.pendingTimer) clearTimeout(RT.pendingTimer);
    RT.pendingTimer = setTimeout(function () {
      RT.pendingTimer = null;
      report(false);
    }, typeof delay === 'number' ? delay : SCAN_DEBOUNCE_MS);
  }

  function configure(json) {
    var config;
    try {
      config = typeof json === 'string' ? JSON.parse(json) : json;
    } catch (e) {
      return;
    }
    RT.config = config;
    var patterns = config.patterns || {};
    RT.regex = {
      always: new RegExp(patterns.always, 'i'),
      once: new RegExp(patterns.once, 'i'),
      deny: new RegExp(patterns.deny, 'i'),
      context: new RegExp(patterns.context, 'i')
    };
    if (!config.enabled) RT.lastSignature = '';
    schedule(0);
  }

  RT.configure = configure;
  RT.applyCommands = applyCommands;
  RT.scan = function (force) {
    if (!RT.alive) return;
    bridgeTick();
    report(!!force);
  };

  /*
   * Issue #8: 一部の端末の WebView では CSS のビューポート高さが 0 として扱われ、
   * vh / dvh を使う Muse のレイアウト（h-dvh など）が潰れて画面が白紙になる。
   * その状態のときだけ、実測した高さで h-dvh 系のクラスを上書きする。
   */
  function viewportHeightBroken() {
    var probe = document.createElement('div');
    probe.style.cssText =
      'position:absolute;top:0;left:0;width:0;height:100vh;visibility:hidden;pointer-events:none';
    (document.body || document.documentElement).appendChild(probe);
    var height = probe.getBoundingClientRect().height;
    if (probe.parentNode) probe.parentNode.removeChild(probe);
    return height === 0 && window.innerHeight > 0;
  }

  function applyViewportHeight() {
    var height = window.innerHeight;
    if (height > 0) document.documentElement.style.setProperty('--maa-vh', height + 'px');
  }

  function installViewportFix() {
    try {
      if (!viewportHeightBroken()) return;
    } catch (e) {
      return;
    }
    if (!document.getElementById('maa-vh-fix')) {
      var style = document.createElement('style');
      style.id = 'maa-vh-fix';
      style.textContent =
        '.h-dvh{height:var(--maa-vh)!important}' +
        '.min-h-dvh{min-height:var(--maa-vh)!important}' +
        '.h-screen{height:var(--maa-vh)!important}' +
        '.min-h-screen{min-height:var(--maa-vh)!important}';
      (document.head || document.documentElement).appendChild(style);
    }
    applyViewportHeight();
    window.addEventListener('resize', applyViewportHeight);
    if (window.visualViewport) {
      window.visualViewport.addEventListener('resize', applyViewportHeight);
    }
  }

  RT.observer = new MutationObserver(function () { schedule(SCAN_DEBOUNCE_MS); });
  try {
    RT.observer.observe(document.documentElement, { childList: true, subtree: true });
  } catch (e) {
    console.warn('[MAA] observer failed', e);
  }
  RT.timer = setInterval(function () { RT.scan(); }, SCAN_INTERVAL_MS);

  bridgeTick();
  installViewportFix();
  report(true);
})();
