/*
 * Manage one election: details form (drafts only), positions manager, status buttons
 * built from allowedNextStatuses, and the candidate review queue.
 * Every API error is shown in the page alert and as a toast; 409 conflicts are
 * explained as "not allowed right now" with the server's reason.
 */
(function () {
    'use strict';

    const electionId = document.getElementById('main-content').dataset.electionId;
    const alertBox = document.getElementById('page-alert');
    const loadingBox = document.getElementById('page-loading');
    const sections = document.getElementById('manage-sections');
    const detailsForm = document.getElementById('details-form');
    const detailsFields = document.getElementById('details-fields');
    const positionForm = document.getElementById('position-form');
    const positionRows = document.getElementById('position-rows');
    const positionEmpty = document.getElementById('position-empty');
    const reviewList = document.getElementById('review-list');
    let election = null;

    const STATUS_ACTIONS = {
        SCHEDULED: {
            label: 'Schedule election',
            confirm: 'Schedule this election? Students will see it and can apply as candidates.'
        },
        DRAFT: {
            label: 'Move back to draft',
            confirm: 'Move this election back to draft? It will be hidden from students again.'
        },
        OPEN: {
            label: 'Open voting',
            confirm: 'Open voting now? Eligible voters will be notified.'
        },
        CLOSED: {
            label: 'Close voting',
            confirm: 'Close voting now? No more ballots will be accepted.'
        },
        PUBLISHED: {
            label: 'Publish results',
            confirm: 'Publish the results? Everyone will see them and this cannot be undone.'
        }
    };

    const STATUS_HELP = {
        DRAFT: 'Draft: only managers can see it. Add positions, then schedule it.',
        SCHEDULED: 'Scheduled: students can see it and apply. Voting opens automatically at the start time.',
        OPEN: 'Voting is open. It closes automatically at the end time.',
        CLOSED: 'Voting has closed. Review the results, then publish them.',
        PUBLISHED: 'Results are published. This election is final.'
    };

    /* ---------- messages ---------- */

    function explain(error) {
        switch (error.status) {
            case 409:
                return 'Not allowed right now: ' + error.message;
            case 403:
                return 'You do not have permission to do that. ' + error.message;
            case 404:
                return 'Not found: ' + error.message;
            case 400:
                return 'Please check the form: ' + error.message;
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

    function isEditable() {
        return election && election.status === 'DRAFT';
    }

    function blankToNull(value) {
        return value && value.trim() ? value.trim() : null;
    }

    /* ---------- election details and status ---------- */

    function renderElection() {
        document.title = election.title + ' | Manage | PollPulse';
        document.getElementById('election-title').textContent = election.title;
        document.getElementById('election-status').replaceChildren(ui.badge(election.status));
        document.getElementById('status-help').textContent = STATUS_HELP[election.status] || '';

        const statusActions = document.getElementById('status-actions');
        ui.clear(statusActions);
        election.allowedNextStatuses.forEach(function (next) {
            const action = STATUS_ACTIONS[next] || { label: 'Move to ' + ui.statusLabel(next), confirm: 'Are you sure?' };
            statusActions.append(ui.el('button', {
                className: next === 'DRAFT' ? 'button button-secondary' : 'button',
                type: 'button',
                text: action.label,
                onclick: function () {
                    changeStatus(next, action.confirm);
                }
            }));
        });

        const fields = detailsForm.elements;
        fields.title.value = election.title;
        fields.description.value = election.description || '';
        fields.startTime.value = (election.startTime || '').slice(0, 16);
        fields.endTime.value = (election.endTime || '').slice(0, 16);
        fields.ballotType.value = election.ballotType;
        fields.eligibleDepartment.value = election.eligibleDepartment || '';
        fields.eligibleBatch.value = election.eligibleBatch || '';
        fields.eligibleHall.value = election.eligibleHall || '';

        const editable = isEditable();
        detailsFields.disabled = !editable;
        document.getElementById('details-locked').hidden = editable;
        Array.from(positionForm.elements).forEach(function (element) {
            element.disabled = !editable;
        });

        loadingBox.hidden = true;
        sections.hidden = false;
    }

    async function loadElection() {
        election = await api('GET', '/api/elections/' + electionId);
        renderElection();
    }

    async function changeStatus(next, question) {
        if (!window.confirm(question)) {
            return;
        }
        try {
            election = await api('PATCH', '/api/elections/' + electionId + '/status', { status: next });
            renderElection();
            loadPositions();
            succeed('Election is now ' + ui.statusLabel(election.status).toLowerCase() + '.');
        } catch (error) {
            fail(error);
        }
    }

    detailsForm.addEventListener('submit', async function (event) {
        event.preventDefault();
        ui.showFieldErrors(detailsForm, {});
        const fields = detailsForm.elements;
        try {
            election = await api('PUT', '/api/elections/' + electionId, {
                title: fields.title.value,
                description: blankToNull(fields.description.value),
                startTime: fields.startTime.value || null,
                endTime: fields.endTime.value || null,
                ballotType: fields.ballotType.value,
                eligibleDepartment: blankToNull(fields.eligibleDepartment.value),
                eligibleBatch: blankToNull(fields.eligibleBatch.value),
                eligibleHall: blankToNull(fields.eligibleHall.value)
            });
            renderElection();
            succeed('Details saved.');
        } catch (error) {
            ui.showFieldErrors(detailsForm, error.fieldErrors);
            fail(error);
        }
    });

    document.getElementById('delete-election').addEventListener('click', async function () {
        if (!window.confirm('Delete this draft election and all of its positions?')) {
            return;
        }
        try {
            await api('DELETE', '/api/elections/' + electionId);
            window.location.href = '/admin/elections';
        } catch (error) {
            fail(error);
        }
    });

    /* ---------- positions ---------- */

    function positionRow(position) {
        const row = ui.el('tr', {},
            ui.el('td', { text: position.title }),
            ui.el('td', { text: String(position.maxWinners) }),
            ui.el('td', { text: String(position.candidateCount) }));
        const actions = ui.el('td');
        if (isEditable()) {
            actions.append(ui.el('div', { className: 'actions' },
                ui.el('button', { className: 'button button-secondary button-small', type: 'button', text: 'Edit',
                    'aria-label': 'Edit ' + position.title,
                    onclick: function () {
                        row.replaceWith(positionEditRow(position));
                    } }),
                ui.el('button', { className: 'button button-danger button-small', type: 'button', text: 'Delete',
                    'aria-label': 'Delete ' + position.title,
                    onclick: function () {
                        deletePosition(position);
                    } })));
        }
        row.append(actions);
        return row;
    }

    function positionEditRow(position) {
        const titleInput = ui.el('input', { 'aria-label': 'Position title', maxlength: '100', value: position.title });
        const winnersInput = ui.el('input', { 'aria-label': 'Number of winners', type: 'number', min: '1',
            value: String(position.maxWinners) });
        return ui.el('tr', {},
            ui.el('td', { className: 'form-field' }, titleInput),
            ui.el('td', { className: 'form-field' }, winnersInput),
            ui.el('td', { text: String(position.candidateCount) }),
            ui.el('td', {}, ui.el('div', { className: 'actions' },
                ui.el('button', { className: 'button button-small', type: 'button', text: 'Save',
                    onclick: async function () {
                        try {
                            await api('PUT', '/api/positions/' + position.id, {
                                title: titleInput.value,
                                maxWinners: Number(winnersInput.value)
                            });
                            succeed('Position updated.');
                            loadPositions();
                        } catch (error) {
                            fail(error);
                        }
                    } }),
                ui.el('button', { className: 'button button-secondary button-small', type: 'button', text: 'Cancel',
                    onclick: loadPositions }))));
    }

    async function deletePosition(position) {
        if (!window.confirm('Delete the position "' + position.title + '"?')) {
            return;
        }
        try {
            await api('DELETE', '/api/positions/' + position.id);
            succeed('Position deleted.');
            loadPositions();
        } catch (error) {
            fail(error);
        }
    }

    async function loadPositions() {
        ui.clear(positionEmpty);
        try {
            const positions = await api('GET', '/api/elections/' + electionId + '/positions');
            ui.clear(positionRows);
            positions.forEach(function (position) {
                positionRows.append(positionRow(position));
            });
            if (positions.length === 0) {
                positionEmpty.append(ui.emptyState('No positions yet. An election needs at least one before it can be scheduled.'));
            }
        } catch (error) {
            fail(error);
        }
    }

    positionForm.addEventListener('submit', async function (event) {
        event.preventDefault();
        ui.showFieldErrors(positionForm, {});
        const fields = positionForm.elements;
        try {
            await api('POST', '/api/elections/' + electionId + '/positions', {
                title: fields.title.value,
                maxWinners: Number(fields.maxWinners.value) || 1
            });
            positionForm.reset();
            succeed('Position added.');
            loadPositions();
        } catch (error) {
            ui.showFieldErrors(positionForm, error.fieldErrors);
            fail(error);
        }
    });

    /* ---------- review queue ---------- */

    async function review(candidate, status, remarks) {
        try {
            await api('PATCH', '/api/candidates/' + candidate.id + '/review', { status: status, remarks: remarks });
            succeed(candidate.userName + ' was ' + (status === 'APPROVED' ? 'approved.' : 'rejected.'));
            loadReviewQueue();
            loadPositions();
        } catch (error) {
            fail(error.status === 403
                ? Object.assign(error, { message: 'Only commissioners can approve or reject candidates.' })
                : error);
        }
    }

    function reviewItem(candidate) {
        const remarksId = 'remarks-' + candidate.id;
        const remarks = ui.el('textarea', { id: remarksId, maxlength: '500',
            placeholder: 'Required when rejecting' });
        return ui.el('article', { className: 'list-item' },
            ui.el('div', { className: 'card-top' },
                ui.el('h3', {}, candidate.userName, ui.el('span', { className: 'muted small', text: ' · ' + candidate.positionTitle })),
                ui.badge(candidate.status)),
            ui.el('p', { className: 'manifesto small', text: candidate.manifesto }),
            ui.el('div', { className: 'form-field', style: 'margin-top: 0.75rem' },
                ui.el('label', { for: remarksId, text: 'Remarks' }),
                remarks),
            ui.el('div', { className: 'actions', style: 'margin-top: 0.6rem' },
                ui.el('button', { className: 'button button-small', type: 'button', text: 'Approve',
                    onclick: function () {
                        review(candidate, 'APPROVED', remarks.value.trim() || null);
                    } }),
                ui.el('button', { className: 'button button-danger button-small', type: 'button', text: 'Reject',
                    onclick: function () {
                        if (!remarks.value.trim()) {
                            fail({ status: 400, message: 'Write remarks explaining why the candidate is rejected.' });
                            remarks.focus();
                            return;
                        }
                        review(candidate, 'REJECTED', remarks.value.trim());
                    } })));
    }

    async function loadReviewQueue() {
        reviewList.replaceChildren(ui.loading());
        try {
            const result = await api('GET', '/api/elections/' + electionId + '/candidates?status=PENDING&size=100');
            ui.clear(reviewList);
            if (result.content.length === 0) {
                reviewList.append(ui.emptyState('No nominations are waiting for review.'));
            }
            result.content.forEach(function (candidate) {
                reviewList.append(reviewItem(candidate));
            });
        } catch (error) {
            ui.clear(reviewList);
            reviewList.append(ui.emptyState('The review queue could not be loaded: ' + error.message));
        }
    }

    /* ---------- start ---------- */

    async function start() {
        try {
            await loadElection();
        } catch (error) {
            loadingBox.hidden = true;
            fail(error);
            return;
        }
        loadPositions();
        loadReviewQueue();
    }

    start();
})();
