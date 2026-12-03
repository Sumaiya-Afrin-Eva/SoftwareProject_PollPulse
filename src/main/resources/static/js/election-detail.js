/*
 * Election detail: details, eligibility, positions with their approved candidates and
 * the action for the current phase (apply, vote or view results).
 */
(function () {
    'use strict';

    const electionId = document.getElementById('main-content').dataset.electionId;
    const content = document.getElementById('election-content');
    const sections = document.getElementById('election-sections');
    const actions = document.getElementById('election-actions');
    const positionList = document.getElementById('position-list');

    function phaseAction(election) {
        switch (election.status) {
            case 'SCHEDULED':
                return ui.el('a', { className: 'button', href: '/elections/' + election.id + '/apply',
                    text: 'Apply as candidate' });
            case 'OPEN':
                return ui.el('a', { className: 'button', href: '/elections/' + election.id + '/vote',
                    text: 'Vote now' });
            case 'PUBLISHED':
                return ui.el('a', { className: 'button', href: '/elections/' + election.id + '/results',
                    text: 'View results' });
            default:
                return null;
        }
    }

    function renderElection(election) {
        document.title = election.title + ' | PollPulse';
        document.getElementById('election-title').textContent = election.title;
        document.getElementById('election-status').replaceChildren(ui.badge(election.status));
        document.getElementById('election-window').textContent = ui.formatRange(election.startTime, election.endTime);
        document.getElementById('election-eligibility').textContent = ui.eligibilityText(election);
        document.getElementById('election-ballot').textContent =
            election.ballotType === 'RANKED' ? 'Ranked choice' : 'Single choice';
        document.getElementById('election-description').textContent = election.description || '';
        const action = phaseAction(election);
        if (action) {
            actions.prepend(action);
        }
        content.hidden = true;
        sections.hidden = false;
    }

    function renderPositions(positions) {
        ui.clear(positionList);
        if (positions.length === 0) {
            positionList.append(ui.emptyState('No positions have been added yet.'));
            return;
        }
        positions.forEach(function (entry) {
            const approved = entry.candidates.filter(function (candidate) {
                return candidate.status === 'APPROVED';
            });
            const seats = entry.position.maxWinners === 1 ? '1 seat' : entry.position.maxWinners + ' seats';
            positionList.append(ui.el('div', { className: 'list-item' },
                ui.el('h3', { text: entry.position.title }),
                ui.el('p', { className: 'muted small', text: seats }),
                approved.length === 0
                    ? ui.el('p', { className: 'muted small', text: 'No approved candidates yet.' })
                    : ui.el('ul', {}, approved.map(function (candidate) {
                        return ui.el('li', {}, ui.el('strong', { text: candidate.userName }),
                            candidate.manifesto ? ui.el('p', { className: 'manifesto small', text: candidate.manifesto }) : null);
                    }))));
        });
    }

    async function load() {
        let election;
        try {
            election = await api('GET', '/api/elections/' + electionId);
        } catch (error) {
            ui.clear(content);
            content.append(ui.emptyState(error.status === 404
                ? 'This election does not exist or is not public yet.'
                : 'The election could not be loaded: ' + error.message));
            return;
        }
        renderElection(election);

        positionList.replaceChildren(ui.loading());
        try {
            const positions = await api('GET', '/api/elections/' + electionId + '/positions');
            const withCandidates = await Promise.all(positions.map(async function (position) {
                const candidates = await api('GET', '/api/positions/' + position.id + '/candidates');
                return { position: position, candidates: candidates };
            }));
            renderPositions(withCandidates);
        } catch (error) {
            ui.clear(positionList);
            positionList.append(ui.emptyState('Positions could not be loaded: ' + error.message));
        }
    }

    load();
})();
