/* Manage elections: table of every election (drafts included), create form, delete drafts. */
(function () {
    'use strict';

    const PAGE_SIZE = 20;
    const rows = document.getElementById('election-rows');
    const emptyBox = document.getElementById('election-empty');
    const filter = document.getElementById('status-filter');
    const previous = document.getElementById('prev-page');
    const next = document.getElementById('next-page');
    const pageInfo = document.getElementById('page-info');
    const form = document.getElementById('create-form');
    const createAlert = document.getElementById('create-alert');
    let page = 0;

    async function deleteDraft(election) {
        if (!window.confirm('Delete the draft "' + election.title + '" and all of its positions?')) {
            return;
        }
        try {
            await api('DELETE', '/api/elections/' + election.id);
            showToast('Draft deleted.', 'success');
            load();
        } catch (error) {
            showToast(error.status === 409 ? 'Cannot delete: ' + error.message : error.message, 'error');
        }
    }

    function row(election) {
        return ui.el('tr', {},
            ui.el('td', {}, ui.el('a', { href: '/admin/elections/' + election.id, text: election.title })),
            ui.el('td', {}, ui.badge(election.status)),
            ui.el('td', { text: ui.formatDateTime(election.startTime) }),
            ui.el('td', { text: ui.formatDateTime(election.endTime) }),
            ui.el('td', { text: String(election.positionCount) }),
            ui.el('td', {}, ui.el('div', { className: 'actions' },
                ui.el('a', { className: 'button button-secondary button-small', href: '/admin/elections/' + election.id,
                    text: 'Manage' }),
                election.status === 'DRAFT'
                    ? ui.el('button', { className: 'button button-danger button-small', type: 'button', text: 'Delete',
                        'aria-label': 'Delete ' + election.title, onclick: function () {
                            deleteDraft(election);
                        } })
                    : null)));
    }

    async function load() {
        ui.clear(emptyBox);
        rows.replaceChildren(ui.el('tr', {}, ui.el('td', { colspan: '6' }, ui.loading())));
        const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
        if (filter.value) {
            params.set('status', filter.value);
        }
        try {
            const result = await api('GET', '/api/elections?' + params);
            ui.clear(rows);
            result.content.forEach(function (election) {
                rows.append(row(election));
            });
            if (result.content.length === 0) {
                emptyBox.append(ui.emptyState('No elections yet. Create the first one below.'));
            }
            previous.disabled = result.page <= 0;
            next.disabled = result.page + 1 >= result.totalPages;
            pageInfo.textContent = result.totalPages > 1 ? 'Page ' + (result.page + 1) + ' of ' + result.totalPages : '';
        } catch (error) {
            ui.clear(rows);
            emptyBox.append(ui.emptyState('Elections could not be loaded: ' + error.message));
        }
    }

    function blankToNull(value) {
        return value && value.trim() ? value.trim() : null;
    }

    form.addEventListener('submit', async function (event) {
        event.preventDefault();
        createAlert.hidden = true;
        ui.showFieldErrors(form, {});
        const values = Object.fromEntries(new FormData(form).entries());
        const body = {
            title: values.title,
            description: blankToNull(values.description),
            startTime: values.startTime || null,
            endTime: values.endTime || null,
            ballotType: values.ballotType,
            eligibleDepartment: blankToNull(values.eligibleDepartment),
            eligibleBatch: blankToNull(values.eligibleBatch),
            eligibleHall: blankToNull(values.eligibleHall)
        };
        try {
            const created = await api('POST', '/api/elections', body);
            showToast('Draft election created.', 'success');
            window.location.href = '/admin/elections/' + created.id;
        } catch (error) {
            ui.showFieldErrors(form, error.fieldErrors);
            createAlert.textContent = error.message;
            createAlert.hidden = false;
        }
    });

    filter.addEventListener('change', function () {
        page = 0;
        load();
    });
    previous.addEventListener('click', function () {
        page = Math.max(0, page - 1);
        load();
    });
    next.addEventListener('click', function () {
        page += 1;
        load();
    });

    load();
})();
