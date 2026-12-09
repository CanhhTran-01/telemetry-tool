(function () {
    'use strict';

    const $ = id => document.getElementById('audit-' + id);
    const root = $('dashboard');
    if (!root) return;

    const endpoint = '/api/audit-logs';
    const pageSize = 5;
    const numberFormat = new Intl.NumberFormat('vi-VN');
    const dateFormat = new Intl.DateTimeFormat('vi-VN', {
        day: '2-digit', month: '2-digit', year: 'numeric',
        hour: '2-digit', minute: '2-digit', second: '2-digit'
    });
    const els = {
        total: $('stat-total'), success: $('stat-success'), failed: $('stat-failed'), statsError: $('stats-error'),
        search: $('search'), outcomeFilter: $('outcome-filter'), actorFilter: $('actor-filter'), rows: $('rows'),
        listFeedback: $('list-feedback'), listMessage: $('list-message'), listRetry: $('list-retry'),
        pageInfo: $('page-info'), prev: $('prev'), next: $('next'),
        detail: $('detail'), detailClose: $('detail-close'), detailTitle: $('detail-title'),
        detailMessage: $('detail-message'), detailContent: $('detail-content'), detailOutcome: $('detail-outcome'),
        detailFields: $('detail-fields'), changesTable: $('changes-table'), changesEmpty: $('changes-empty'),
        changeRows: $('change-rows'), context: $('context')
    };

    let page = 0;
    let searchTimer;
    let statsRequest;
    let listRequest;
    let detailRequest;
    let selectedButton;

    function textElement(tag, value, className) {
        const element = document.createElement(tag);
        element.textContent = value ?? '—';
        if (className) element.className = className;
        return element;
    }

    function formatDate(value) {
        if (!value) return '—';
        const date = new Date(value);
        return Number.isNaN(date.getTime()) ? '—' : dateFormat.format(date);
    }

    function setOutcome(badge, log) {
        badge.dataset.outcome = log.outcome;
        badge.textContent = log.outcomeLabel || log.outcome;
    }

    async function loadStats() {
        statsRequest?.abort();
        const request = new AbortController();
        statsRequest = request;
        els.total.textContent = els.failed.textContent = '—';
        els.success.hidden = true;
        els.statsError.hidden = true;
        try {
            const stats = await Api.getJson(endpoint + '/stats', { cache: 'no-store', signal: request.signal });
            if (request.signal.aborted) return;
            els.total.textContent = numberFormat.format(stats.total);
            els.success.textContent = numberFormat.format(stats.success) + ' thành công';
            els.success.hidden = false;
            els.failed.textContent = numberFormat.format(stats.failedOrDenied);
        } catch (error) {
            if (request.signal.aborted) return;
            els.statsError.textContent = 'Không thể tải thống kê thao tác. ' + error.message;
            els.statsError.hidden = false;
        }
    }

    function setListFeedback(message, canRetry = false) {
        els.listMessage.textContent = message;
        els.listFeedback.hidden = !message;
        els.listRetry.hidden = !canRetry;
    }

    function loadList(delay = 0) {
        window.clearTimeout(searchTimer);
        listRequest?.abort();
        const request = new AbortController();
        listRequest = request;
        closeDetail(false);
        els.rows.replaceChildren();
        els.pageInfo.textContent = '';
        els.prev.disabled = els.next.disabled = true;
        setListFeedback('Đang tải nhật ký thao tác…');
        if (delay) searchTimer = window.setTimeout(() => fetchList(request), delay);
        else fetchList(request);
    }

    async function fetchList(request) {
        const params = new URLSearchParams({ page: String(page), size: String(pageSize) });
        const query = els.search.value.trim();
        if (query) params.set('q', query);
        if (els.outcomeFilter.value) params.set('outcome', els.outcomeFilter.value);
        if (els.actorFilter.value) params.set('actorType', els.actorFilter.value);
        try {
            const result = await Api.getJson(endpoint + '?' + params, { cache: 'no-store', signal: request.signal });
            if (request.signal.aborted) return;
            if (result.page > 0 && result.page >= result.totalPages) {
                page = Math.max(0, result.totalPages - 1);
                loadList();
                return;
            }
            els.rows.replaceChildren(...result.items.map(renderRow));
            const filtered = query || els.outcomeFilter.value || els.actorFilter.value;
            const emptyMessage = filtered ? 'Không có bản ghi khớp bộ lọc.' : 'Chưa có thao tác nào được ghi nhận.';
            setListFeedback(result.items.length ? '' : emptyMessage);
            renderPagination(result);
        } catch (error) {
            if (request.signal.aborted) return;
            setListFeedback('Không thể tải nhật ký thao tác. ' + error.message, true);
        }
    }

    function renderRow(log) {
        const row = document.createElement('tr');
        const action = textElement('button', log.action, 'audit-log-action');
        action.type = 'button';
        action.dataset.eventId = log.eventId;
        action.setAttribute('aria-controls', els.detail.id);
        action.setAttribute('aria-expanded', 'false');
        const actionCell = document.createElement('td');
        actionCell.append(action);
        if (log.reasonCode) actionCell.append(textElement('small', log.reasonCode));

        const actorCell = textElement('td', log.actorTypeLabel || log.actorType);
        const actor = [log.actorUserId, log.actorRole].filter(Boolean).join(' · ');
        if (actor) actorCell.append(textElement('small', actor));

        const entityCell = textElement('td', log.entityType);
        if (log.entityId) entityCell.append(textElement('small', log.entityId));

        const outcomeCell = document.createElement('td');
        const badge = textElement('span', '', 'audit-outcome');
        setOutcome(badge, log);
        outcomeCell.append(badge);

        row.append(textElement('td', formatDate(log.occurredAt), 'audit-time'),
            actionCell, actorCell, entityCell, outcomeCell, textElement('td', log.sourceLabel || log.source));
        return row;
    }

    function renderPagination(result) {
        if (result.totalElements) {
            const first = result.page * result.size + 1;
            const last = first + result.items.length - 1;
            els.pageInfo.textContent = 'Hiển thị ' + numberFormat.format(first) + '–' + numberFormat.format(last)
                + ' trên ' + numberFormat.format(result.totalElements) + ' bản ghi';
        } else {
            els.pageInfo.textContent = '0 bản ghi';
        }
        els.prev.disabled = result.page === 0;
        els.next.disabled = result.page + 1 >= result.totalPages;
    }

    async function openDetail(button) {
        closeDetail(false);
        const request = new AbortController();
        detailRequest = request;
        selectedButton = button;
        button.setAttribute('aria-expanded', 'true');
        button.closest('tr').classList.add('is-selected');

        els.detailTitle.textContent = button.textContent;
        els.detailContent.hidden = true;
        els.detailMessage.textContent = 'Đang tải chi tiết…';
        els.detailMessage.hidden = false;
        els.detail.inert = false;
        els.detail.scrollTop = 0;
        els.detailClose.focus({ preventScroll: true });
        try {
            const detail = await Api.getJson(endpoint + '/' + encodeURIComponent(button.dataset.eventId), {
                cache: 'no-store', signal: request.signal
            });
            if (request.signal.aborted) return;
            renderDetail(detail);
            els.detailMessage.hidden = true;
            els.detailContent.hidden = false;
        } catch (error) {
            if (request.signal.aborted) return;
            els.detailMessage.textContent = 'Không thể tải chi tiết. ' + error.message;
        }
    }

    function renderDetail(detail) {
        const log = detail.log;
        els.detailTitle.textContent = log.action;
        setOutcome(els.detailOutcome, log);
        const fields = [
            ['Xảy ra lúc', formatDate(log.occurredAt)], ['Nhận lúc', formatDate(log.receivedAt)],
            ['Mã sự kiện', log.eventId], ['Trace ID', log.traceId], ['Nguồn', log.sourceLabel || log.source],
            ['Người thực hiện', [log.actorTypeLabel || log.actorType, log.actorUserId].filter(Boolean).join(' · ')],
            ['Vai trò', log.actorRole], ['Đối tượng', [log.entityType, log.entityId].filter(Boolean).join(' · ')],
            ['Mã lý do', log.reasonCode]
        ];
        els.detailFields.replaceChildren(...fields.flatMap(([label, value]) => [
            textElement('dt', label), textElement('dd', value)
        ]));
        renderChanges(detail.changedFields ?? [], detail.changes ?? {});
        els.context.textContent = detail.context == null ? '—' : JSON.stringify(detail.context, null, 2);
    }

    function changeValues(change) {
        if (Array.isArray(change) && change.length === 2) return change;
        if (change && typeof change === 'object' && (Object.hasOwn(change, 'before') || Object.hasOwn(change, 'after'))) {
            return [change.before, change.after];
        }
        return [undefined, change];
    }

    function formatChange(value) {
        if (value === undefined) return '—';
        if (typeof value === 'string' && value) return value;
        return JSON.stringify(value, null, 2);
    }

    function renderChanges(changedFields, changes) {
        const fields = new Set([...changedFields, ...Object.keys(changes)]);
        const rows = document.createDocumentFragment();
        for (const field of fields) {
            const row = document.createElement('tr');
            const label = textElement('th', field);
            label.scope = 'row';
            const [before, after] = changeValues(Object.hasOwn(changes, field) ? changes[field] : undefined);
            row.append(label, textElement('td', formatChange(before)), textElement('td', formatChange(after)));
            rows.append(row);
        }
        els.changeRows.replaceChildren(rows);
        els.changesTable.hidden = !fields.size;
        els.changesEmpty.hidden = fields.size > 0;
    }

    function closeDetail(restoreFocus = true) {
        if (!selectedButton) return;
        detailRequest?.abort();
        const focusWasInside = els.detail.contains(document.activeElement);
        els.detail.inert = true;
        selectedButton.setAttribute('aria-expanded', 'false');
        selectedButton.closest('tr').classList.remove('is-selected');
        if (restoreFocus && focusWasInside) selectedButton.focus({ preventScroll: true });
        selectedButton = undefined;
    }

    els.search.addEventListener('input', () => {
        page = 0;
        loadList(250);
    });
    [els.outcomeFilter, els.actorFilter].forEach(filter => filter.addEventListener('change', () => {
        page = 0;
        loadList();
    }));
    els.prev.addEventListener('click', () => { page--; loadList(); });
    els.next.addEventListener('click', () => { page++; loadList(); });
    els.listRetry.addEventListener('click', () => {
        if (!els.statsError.hidden) loadStats();
        loadList();
    });
    els.rows.addEventListener('click', event => {
        const button = event.target.closest('tr')?.querySelector('button[data-event-id]');
        if (button) openDetail(button);
    });
    els.detailClose.addEventListener('click', () => closeDetail());
    document.addEventListener('keydown', event => {
        if (event.key === 'Escape' && !els.detail.inert) closeDetail();
    });
    window.addEventListener('eduhub:view-change', event => {
        if (event.detail.view === 'audit') {
            page = 0;
            loadStats();
            loadList();
        } else {
            window.clearTimeout(searchTimer);
            statsRequest?.abort();
            listRequest?.abort();
            closeDetail(false);
        }
    });
})();
