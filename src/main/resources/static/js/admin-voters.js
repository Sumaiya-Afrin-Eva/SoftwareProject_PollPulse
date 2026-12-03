/*
 * Voter registry admin page: CSV import, auto-registration and the paged list of
 * registered voters. The page never asks for or displays a voter's choices.
 */
(function () {
    'use strict';

    const PAGE_SIZE = 20;
    const electionId = document.getElementById('main-content').dataset.electionId;
    const alertBox = document.getElementById('page-alert');
    const loadingBox = document.getElementById('page-loading');
    const sections = document.getElementById('voters-sections');
    const importForm = document.getElementById('import-form');
    const fileInput = document.getElementById('csv-file');
    const importButton = document.getElementById('import-button');
    const autoButton = document.getElementById('auto-register');
    const reportBox = document.getElementById('import-report');
    const summaryBox = document.getElementById('import-summary');
    const listsBox = document.getElementById('import-lists');
    const rows = document.getElementById('voter-rows');
    const emptyBox = document.getElementById('voter-empty');
    const previous = document.getElementById('prev-page');
    const next = document.getElementById('next-page');
    const pageInfo = document.getElementById('page-info');

    let election = null;
    let page = 0;
    let busy = false;
    // The registration panel is hidden for commissioners, who may view the list
    // but may not import or auto-register voters.
    const canImport = Boolean(importForm && fileInput && importButton && autoButton);

    /* ---------- messages ---------- */

    function requestError(message, status, fieldErrors) {
        const error = new Error(message);
        error.status = status;
        error.fieldErrors = fieldErrors || {};
        return error;
    }

    function explain(error) {
        switch (error.status) {
            case 400:
                return 'Please check the file or form: ' + error.message;
            case 403:
                return 'You do not have permission to do that. ' + error.message;
            case 404:
                return 'Not found: ' + error.message;
            case 409:
                return 'Not allowed right now: ' + error.message;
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

    function registrationOpen() {
        return election && (election.status === 'DRAFT' || election.status === 'SCHEDULED');
    }

    function applyRegistrationState() {
        if (!canImport) {
            return;
        }
        const open = registrationOpen();
        fileInput.disabled = !open;
        importButton.disabled = !open;
        autoButton.disabled = !open;
        document.getElementById('registration-note').textContent = open
            ? 'Upload a CSV or register every enabled voter who has the voter role.'
            : 'Registration is closed because the election is ' +
                (election ? ui.statusLabel(election.status).toLowerCase() : 'not editable') + '.';
    }

    /* ---------- election and voters ---------- */

    async function loadElection() {
        election = await api('GET', '/api/elections/' + electionId);
        document.title = election.title + ' | Voters | PollPulse';
        document.getElementById('election-title').textContent = election.title;
        document.getElementById('election-status').replaceChildren(ui.badge(election.status));
        applyRegistrationState();
    }

    function voterRow(voter) {
        return ui.el('tr', {},
            ui.el('td', { text: voter.name }),
            ui.el('td', { text: voter.email }),
            ui.el('td', { text: voter.department || '—' }),
            ui.el('td', { text: voter.batch || '—' }),
            ui.el('td', { text: voter.hall || '—' }),
            ui.el('td', {}, voter.hasVoted
                ? ui.el('span', { className: 'badge badge-approved', text: 'Yes' })
                : ui.el('span', { className: 'badge badge-draft', text: 'No' })));
    }

    async function loadVoters() {
        ui.clear(emptyBox);
        rows.replaceChildren(ui.el('tr', {}, ui.el('td', { colspan: '6' }, ui.loading())));
        const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
        try {
            const result = await api('GET', '/api/elections/' + electionId + '/voters?' + params);
            ui.clear(rows);
            result.content.forEach(function (voter) {
                rows.append(voterRow(voter));
            });
            if (result.content.length === 0) {
                emptyBox.append(ui.emptyState('No voters are registered yet.'));
            }
            previous.disabled = result.page <= 0;
            next.disabled = result.page + 1 >= result.totalPages;
            pageInfo.textContent = result.totalPages > 1
                ? 'Page ' + (result.page + 1) + ' of ' + result.totalPages
                : '';
        } catch (error) {
            ui.clear(rows);
            emptyBox.append(ui.emptyState('Voters could not be loaded: ' + error.message));
            previous.disabled = true;
            next.disabled = true;
            pageInfo.textContent = '';
            fail(error);
        }
    }

    /* ---------- import report ---------- */

    function metric(label, value) {
        return ui.el('div', {},
            ui.el('dt', { text: label }),
            ui.el('dd', { text: String(value) }));
    }

    function reportList(label, values) {
        const list = values || [];
        if (list.length === 0) {
            return null;
        }
        return ui.el('details', { className: 'remarks' },
            ui.el('summary', { text: label + ' (' + list.length + ')' }),
            ui.el('ul', {}, list.map(function (value) {
                return ui.el('li', { text: value });
            })));
    }

    function showReport(report) {
        summaryBox.replaceChildren(ui.el('div', { className: 'detail-grid' },
            metric('Imported', report.imported),
            metric('Duplicates', report.duplicates),
            metric('Not found', (report.notFound || []).length),
            metric('Ineligible', (report.ineligible || []).length)));

        ui.clear(listsBox);
        [reportList('Not found', report.notFound),
            reportList('Ineligible', report.ineligible)].forEach(function (item) {
            if (item) {
                listsBox.append(item);
            }
        });
        reportBox.hidden = false;
    }

    /* ---------- CSV upload ---------- */

    function csrfHeaders() {
        const token = document.querySelector('meta[name="_csrf"]');
        const header = document.querySelector('meta[name="_csrf_header"]');
        return token && header ? { [header.content]: token.content } : {};
    }

    async function uploadCsv(file) {
        const formData = new FormData();
        formData.append('file', file);

        let response;
        try {
            response = await fetch('/api/elections/' + electionId + '/voters/import', {
                method: 'POST',
                headers: Object.assign({ Accept: 'application/json' }, csrfHeaders()),
                credentials: 'same-origin',
                body: formData
            });
        } catch (networkError) {
            throw requestError('Could not reach the server. Check your connection and try again.', 0);
        }

        if (response.status === 401) {
            window.location.href = '/login';
            throw requestError('Your session has ended. Please log in again.', 401);
        }

        const text = await response.text();
        let data = null;
        if (text) {
            try {
                data = JSON.parse(text);
            } catch (ignored) {
                data = null;
            }
        }
        if (!response.ok) {
            throw requestError(
                (data && data.message) || 'The upload failed (status ' + response.status + ').',
                response.status,
                data && data.fieldErrors);
        }
        return data;
    }

    if (canImport) {
        importForm.addEventListener('submit', async function (event) {
            event.preventDefault();
            if (busy || !registrationOpen()) {
                return;
            }
            const file = fileInput.files[0];
            if (!file) {
                fail({ status: 400, message: 'Choose a CSV file first.' });
                fileInput.focus();
                return;
            }

            busy = true;
            alertBox.hidden = true;
            importButton.disabled = true;
            importButton.textContent = 'Uploading…';
            try {
                const report = await uploadCsv(file);
                showReport(report);
                succeed('Import finished: ' + report.imported + ' voter(s) registered.');
                importForm.reset();
                page = 0;
                loadVoters();
            } catch (error) {
                fail(error);
            } finally {
                busy = false;
                importButton.textContent = 'Upload CSV';
                applyRegistrationState();
            }
        });

        autoButton.addEventListener('click', async function () {
            if (busy || !registrationOpen()) {
                return;
            }
            if (!window.confirm('Register every enabled, eligible voter who has the voter role?')) {
                return;
            }

            busy = true;
            alertBox.hidden = true;
            autoButton.disabled = true;
            autoButton.textContent = 'Registering…';
            try {
                const report = await api('POST', '/api/elections/' + electionId + '/voters/auto-register');
                showReport(report);
                succeed('Auto-registration finished: ' + report.imported + ' voter(s) registered.');
                page = 0;
                loadVoters();
            } catch (error) {
                fail(error);
            } finally {
                busy = false;
                autoButton.textContent = 'Auto-register eligible voters';
                applyRegistrationState();
            }
        });
    }

    /* ---------- pagination and start ---------- */

    previous.addEventListener('click', function () {
        page = Math.max(0, page - 1);
        loadVoters();
    });

    next.addEventListener('click', function () {
        page += 1;
        loadVoters();
    });

    async function start() {
        try {
            await loadElection();
        } catch (error) {
            loadingBox.hidden = true;
            fail(error);
            return;
        }
        loadingBox.hidden = true;
        sections.hidden = false;
        loadVoters();
    }

    start();
})();
