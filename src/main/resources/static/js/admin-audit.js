/*
 * Audit log page: paged, filtered records and a hash-chain integrity check.
 * The audit API is admin-only; a voter reaching this page is stopped by the
 * controller before this script runs.
 */
(function () {
    'use strict';

    const PAGE_SIZE = 20;
    const alertBox = document.getElementById('audit-alert');
    const filterForm = document.getElementById('filter-form');
    const actionFilter = document.getElementById('action-filter');
    const entityFilter = document.getElementById('entity-filter');
    const fromFilter = document.getElementById('from-filter');
    const toFilter = document.getElementById('to-filter');
    const rows = document.getElementById('audit-rows');
    const emptyBox = document.getElementById('audit-empty');
    const previous = document.getElementById('prev-page');
    const next = document.getElementById('next-page');
    const pageInfo = document.getElementById('page-info');
    const verifyButton = document.getElementById('verify-audit');
    const verifyResult = document.getElementById('verify-result');

    let page = 0;

    /* ---------- messages ---------- */

    function explain(error) {
        switch (error.status) {
            case 400:
                return 'Please check the filters: ' + error.message;
            case 403:
                return 'You do not have permission to view the audit log. ' + error.message;
            case 404:
                return 'Not found: ' + error.message;
            default:
                return error.message;
        }
    }

    function fail(error) {
        const text = explain(error);
        alertBox.textContent = text;
        alertBox.hidden = false;
        showToast(text, 'error');
    }

    function succeed(message) {
        alertBox.hidden = true;
        showToast(message, 'success');
    }

    /* ---------- table ---------- */

    function humanize(action) {
        return String(action || '')
            .toLowerCase()
            .replace(/_/g, ' ')
            .replace(/\b\w/g, function (letter) {
                return letter.toUpperCase();
            });
    }

    function auditRow(record) {
        return ui.el('tr', {},
            ui.el('td', { text: String(record.id) }),
            ui.el('td', { text: ui.formatDateTime(record.createdAt) }),
            ui.el('td', { text: record.actorName || 'SYSTEM' }),
            ui.el('td', { text: humanize(record.action) }),
            ui.el('td', {
                text: (record.entityType || '—') +
                    (record.entityId == null ? '' : ' #' + record.entityId)
            }),
            ui.el('td', { className: 'small', text: record.details || '—' }));
    }

    function currentParams() {
        const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
        if (actionFilter.value) {
            params.set('action', actionFilter.value);
        }
        if (entityFilter.value.trim()) {
            params.set('entityType', entityFilter.value.trim());
        }
        if (fromFilter.value) {
            params.set('from', fromFilter.value);
        }
        if (toFilter.value) {
            params.set('to', toFilter.value);
        }
        return params;
    }

    async function loadAudit() {
        ui.clear(emptyBox);
        rows.replaceChildren(ui.el('tr', {}, ui.el('td', { colspan: '6' }, ui.loading())));
        try {
            const result = await api('GET', '/api/audit?' + currentParams());
            ui.clear(rows);
            result.content.forEach(function (record) {
                rows.append(auditRow(record));
            });
            if (result.content.length === 0) {
                emptyBox.append(ui.emptyState('No audit records match these filters.'));
            }
            previous.disabled = result.page <= 0;
            next.disabled = result.page + 1 >= result.totalPages;
            pageInfo.textContent = result.totalPages > 1
                ? 'Page ' + (result.page + 1) + ' of ' + result.totalPages
                : '';
        } catch (error) {
            ui.clear(rows);
            emptyBox.append(ui.emptyState('Audit records could not be loaded: ' + error.message));
            previous.disabled = true;
            next.disabled = true;
            pageInfo.textContent = '';
            fail(error);
        }
    }

    /* ---------- filters ---------- */

    filterForm.addEventListener('submit', function (event) {
        event.preventDefault();
        page = 0;
        loadAudit();
    });

    document.getElementById('reset-filters').addEventListener('click', function () {
        filterForm.reset();
        page = 0;
        loadAudit();
    });

    previous.addEventListener('click', function () {
        page = Math.max(0, page - 1);
        loadAudit();
    });

    next.addEventListener('click', function () {
        page += 1;
        loadAudit();
    });

    /* ---------- integrity ---------- */

    async function verifyIntegrity() {
        verifyButton.disabled = true;
        verifyButton.textContent = 'Verifying…';
        verifyResult.replaceChildren(ui.loading());
        try {
            const result = await api('GET', '/api/audit/verify');
            verifyResult.replaceChildren(result.valid
                ? ui.el('div', { className: 'alert alert-success', role: 'status',
                    text: 'The audit chain is valid. ' + result.checkedCount + ' record(s) checked.' })
                : ui.el('div', { className: 'alert alert-error', role: 'alert',
                    text: 'The audit chain is broken at record id ' + result.firstBrokenId +
                        ' after ' + result.checkedCount + ' checked record(s).' }));
            if (result.valid) {
                succeed('Audit chain verified.');
            } else {
                showToast('The audit chain is not valid.', 'error');
            }
        } catch (error) {
            verifyResult.replaceChildren(ui.el('div', { className: 'alert alert-error', role: 'alert',
                text: 'The audit chain could not be verified: ' + error.message }));
            fail(error);
        } finally {
            verifyButton.disabled = false;
            verifyButton.textContent = 'Verify integrity';
        }
    }

    verifyButton.addEventListener('click', verifyIntegrity);

    loadAudit();
})();
