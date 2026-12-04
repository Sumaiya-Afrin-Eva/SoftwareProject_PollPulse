/*
 * Live turnout page: overall counts, department and batch breakdown, and a vote
 * chain check. Counts refresh every 15 seconds; results stay hidden until the
 * election is closed.
 */
(function () {
    'use strict';

    const REFRESH_MS = 15000;
    const electionId = document.getElementById('main-content').dataset.electionId;
    const alertBox = document.getElementById('page-alert');
    const loadingBox = document.getElementById('page-loading');
    const sections = document.getElementById('turnout-sections');
    const departmentRows = document.getElementById('department-rows');
    const departmentEmpty = document.getElementById('department-empty');
    const batchRows = document.getElementById('batch-rows');
    const batchEmpty = document.getElementById('batch-empty');
    const verifyButton = document.getElementById('verify-chain');
    const verifyResult = document.getElementById('verify-result');

    let refreshing = false;
    let lastErrorText = '';

    /* ---------- messages ---------- */

    function explain(error) {
        switch (error.status) {
            case 403:
                return 'You do not have permission to see turnout. ' + error.message;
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
        if (text !== lastErrorText) {
            showToast(text, 'error');
            lastErrorText = text;
        }
    }

    function clearError() {
        alertBox.hidden = true;
        lastErrorText = '';
    }

    /* ---------- rendering ---------- */

    function formatPercent(value) {
        const rounded = Math.round(value * 10) / 10;
        return (Number.isInteger(rounded) ? String(rounded) : rounded.toFixed(1)) + '%';
    }

    function cell(value) {
        return ui.el('td', { text: String(value) });
    }

    function renderBreakdown(groups, tbody, emptyBox, emptyMessage) {
        const entries = Object.entries(groups || {}).sort(function (left, right) {
            return left[0].localeCompare(right[0]);
        });
        ui.clear(tbody);
        ui.clear(emptyBox);
        if (entries.length === 0) {
            emptyBox.append(ui.emptyState(emptyMessage));
            return;
        }
        entries.forEach(function ([label, group]) {
            const percentage = group.registered === 0
                ? 0
                : group.voted * 100 / group.registered;
            tbody.append(ui.el('tr', {},
                cell(label),
                cell(group.registered),
                cell(group.voted),
                cell(formatPercent(percentage))));
        });
    }

    function renderTurnout(result) {
        document.getElementById('turnout-registered').textContent = result.registered;
        document.getElementById('turnout-voted').textContent = result.voted;
        document.getElementById('turnout-percentage').textContent = formatPercent(result.percentage);
        renderBreakdown(result.byDepartment, departmentRows, departmentEmpty,
            'No department data yet.');
        renderBreakdown(result.byBatch, batchRows, batchEmpty,
            'No batch data yet.');
        document.getElementById('last-updated').textContent =
            'Updated ' + new Date().toLocaleTimeString([], { timeStyle: 'medium' }) + '.';
    }

    /* ---------- loading ---------- */

    async function loadElection() {
        const election = await api('GET', '/api/elections/' + electionId);
        document.title = election.title + ' | Turnout | PollPulse';
        document.getElementById('election-title').textContent = election.title;
        document.getElementById('election-status').replaceChildren(ui.badge(election.status));
    }

    async function loadTurnout() {
        if (refreshing) {
            return;
        }
        refreshing = true;
        try {
            const result = await api('GET', '/api/elections/' + electionId + '/turnout');
            renderTurnout(result);
            clearError();
        } catch (error) {
            fail(error);
        } finally {
            refreshing = false;
        }
    }

    /* ---------- vote chain verification ---------- */

    async function verifyChain() {
        verifyButton.disabled = true;
        verifyButton.textContent = 'Verifying…';
        verifyResult.replaceChildren(ui.loading());
        try {
            const result = await api('GET', '/api/elections/' + electionId + '/votes/verify');
            verifyResult.replaceChildren(result.valid
                ? ui.el('div', { className: 'alert alert-success', role: 'status',
                    text: 'The vote chain is valid. ' + result.checkedCount + ' vote(s) checked.' })
                : ui.el('div', { className: 'alert alert-error', role: 'alert',
                    text: 'The vote chain is broken at vote id ' + result.firstBrokenVoteId +
                        ' after ' + result.checkedCount + ' checked vote(s).' }));
        } catch (error) {
            verifyResult.replaceChildren(ui.el('div', { className: 'alert alert-error', role: 'alert',
                text: 'The vote chain could not be verified: ' + error.message }));
            fail(error);
        } finally {
            verifyButton.disabled = false;
            verifyButton.textContent = 'Verify vote chain';
        }
    }

    verifyButton.addEventListener('click', verifyChain);

    /* ---------- start ---------- */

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
        loadTurnout();
        window.setInterval(loadTurnout, REFRESH_MS);
    }

    start();
})();
