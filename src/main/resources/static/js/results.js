/*
 * Published results: turnout card and one horizontal bar chart per position.
 * The API enforces visibility; a 403 simply means the election is not published yet.
 */
(function () {
    'use strict';

    const electionId = document.getElementById('main-content').dataset.electionId;
    const content = document.getElementById('results-content');
    const body = document.getElementById('results-body');
    const positionsBox = document.getElementById('result-positions');

    function formatPercent(value) {
        const rounded = Math.round(value * 10) / 10;
        return (Number.isInteger(rounded) ? String(rounded) : rounded.toFixed(1)) + '%';
    }

    function renderTurnout(result) {
        const percentage = result.registered === 0
            ? 0
            : result.voted * 100 / result.registered;
        document.getElementById('turnout-percentage').textContent = formatPercent(percentage);
        document.getElementById('turnout-registered').textContent = result.registered;
        document.getElementById('turnout-voted').textContent = result.voted;
    }

    function renderCandidate(position, candidate) {
        const winnerIds = position.winnerIds || [];
        const winner = winnerIds.indexOf(candidate.candidateId) !== -1;
        const width = Math.max(0, Math.min(100, candidate.percentage));
        const bar = ui.el('div', {
            className: 'result-bar',
            role: 'img',
            'aria-label': formatPercent(candidate.percentage) + ' of the votes for this position'
        }, ui.el('span', {
            className: 'result-bar-fill' + (winner ? ' result-bar-winner' : ''),
            style: 'width: ' + width + '%'
        }));
        return ui.el('div', { className: 'result-row' + (winner ? ' result-row-winner' : '') },
            ui.el('div', { className: 'result-row-top' },
                ui.el('span', { className: 'result-name' },
                    ui.el('strong', { text: candidate.candidateName }),
                    winner ? ui.el('span', { className: 'badge winner-badge', text: 'Winner' }) : null),
                ui.el('span', { className: 'result-meta small muted',
                    text: candidate.votes + ' vote(s) \u00b7 ' + formatPercent(candidate.percentage) })),
            bar);
    }

    function renderPosition(position) {
        const panel = ui.el('section', { className: 'panel result-position' },
            ui.el('div', { className: 'result-heading' },
                ui.el('h2', { text: position.positionTitle }),
                ui.el('p', { className: 'muted small',
                    text: position.totalVotes + ' vote(s) cast \u00b7 ' +
                        position.skippedVotes + ' skipped' })));

        if (position.tie) {
            panel.append(ui.el('p', { className: 'tie-notice', role: 'status',
                text: 'It is a tie: the leading candidates have the same number of votes.' }));
        }

        if (position.candidates.length === 0) {
            panel.append(ui.emptyState('No approved candidates for this position.'));
        } else {
            const bars = ui.el('div', { className: 'result-bars' });
            position.candidates.forEach(function (candidate) {
                bars.append(renderCandidate(position, candidate));
            });
            panel.append(bars);
        }
        return panel;
    }

    function render(result) {
        document.title = result.title + ' | PollPulse';
        document.getElementById('results-title').textContent = result.title;
        document.getElementById('results-status').replaceChildren(ui.badge(result.status));
        renderTurnout(result);

        ui.clear(positionsBox);
        if (result.positions.length === 0) {
            positionsBox.append(ui.emptyState('This election has no positions.'));
        } else {
            result.positions.forEach(function (position) {
                positionsBox.append(renderPosition(position));
            });
        }
        content.hidden = true;
        body.hidden = false;
    }

    async function load() {
        let result;
        try {
            result = await api('GET', '/api/elections/' + electionId + '/results');
        } catch (error) {
            ui.clear(content);
            content.append(ui.emptyState(error.status === 403
                ? 'Results are not available yet. They appear here once the election is published.'
                : 'The results could not be loaded: ' + error.message));
            return;
        }
        render(result);
    }

    load();
})();
