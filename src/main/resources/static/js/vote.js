/*
 * Guided voting flow: rules -> token -> ballot -> review -> confirm -> receipt.
 *
 * The one-time ballot token lives only in this closure. It is never written to
 * localStorage, sessionStorage or the URL, so it disappears with the page.
 */
(function () {
    'use strict';

    const electionId = document.getElementById('main-content').dataset.electionId;
    const alertBox = document.getElementById('vote-alert');
    const stepper = document.getElementById('vote-steps');
    const tokenButton = document.getElementById('request-token');
    const ballotForm = document.getElementById('ballot-form');
    const ballotPositions = document.getElementById('ballot-positions');
    const reviewList = document.getElementById('review-list');
    const confirmSummary = document.getElementById('confirm-summary');
    const castButton = document.getElementById('cast-vote');

    let token = null;
    let ballot = null;
    let sending = false;
    let finished = false;

    function showStep(step) {
        document.querySelectorAll('[data-step-panel]').forEach(function (panel) {
            panel.hidden = Number(panel.dataset.stepPanel) !== step;
        });
        stepper.querySelectorAll('li').forEach(function (item) {
            if (Number(item.dataset.step) === step) {
                item.setAttribute('aria-current', 'step');
            } else {
                item.removeAttribute('aria-current');
            }
        });
        const panel = document.querySelector('[data-step-panel="' + step + '"]');
        const heading = panel.querySelector('h2');
        if (heading) {
            heading.setAttribute('tabindex', '-1');
            heading.focus();
        }
    }

    function showError(message) {
        alertBox.textContent = message;
        alertBox.hidden = false;
    }

    function clearError() {
        alertBox.textContent = '';
        alertBox.hidden = true;
    }

    function friendlyMessage(error, fallback) {
        if (error.status === 403) {
            return 'You are not registered to vote in this election.';
        }
        if (error.status === 409) {
            return error.message || 'Voting is not open for this election, or you have already voted.';
        }
        if (error.status === 400) {
            return 'This ballot was not valid. Reload the page and try again.';
        }
        return fallback + ' ' + error.message;
    }

    /* ---------- step 1: token and ballot ---------- */

    async function requestBallot() {
        tokenButton.disabled = true;
        clearError();
        try {
            const issued = await api('POST', '/api/elections/' + electionId + '/ballot-token');
            token = issued.token;
            ballot = await api('GET', '/api/elections/' + electionId + '/ballot');
            renderBallot();
            showStep(2);
        } catch (error) {
            // Do not keep a token that was issued before a failed ballot load.
            token = null;
            showError(friendlyMessage(error, 'The ballot could not be prepared.'));
        } finally {
            tokenButton.disabled = false;
        }
    }

    function renderBallot() {
        document.getElementById('vote-title').textContent = ballot.title;
        ui.clear(ballotPositions);
        if (ballot.positions.length === 0) {
            ballotPositions.append(ui.emptyState('This ballot has no positions yet.'));
            document.getElementById('review-choices').disabled = true;
            return;
        }
        ballot.positions.forEach(function (position) {
            const group = ui.el('fieldset', { className: 'vote-position' },
                ui.el('legend', { text: position.title }));
            position.candidates.forEach(function (candidate) {
                const inputId = 'candidate-' + candidate.id;
                group.append(ui.el('label', { className: 'vote-option', 'for': inputId },
                    ui.el('input', {
                        type: 'radio',
                        id: inputId,
                        name: 'position-' + position.id,
                        value: String(candidate.id)
                    }),
                    ui.el('span', { className: 'vote-option-text' },
                        ui.el('strong', { text: candidate.name }),
                        candidate.manifesto
                            ? ui.el('span', { className: 'muted small', text: candidate.manifesto })
                            : null)));
            });
            const skipId = 'skip-' + position.id;
            group.append(ui.el('label', { className: 'vote-option vote-option-skip', 'for': skipId },
                ui.el('input', {
                    type: 'radio',
                    id: skipId,
                    name: 'position-' + position.id,
                    value: ''
                }),
                ui.el('span', { className: 'vote-option-text', text: 'Skip this position' })));
            ballotPositions.append(group);
        });
    }

    /* ---------- step 2: review ---------- */

    function selection(positionId) {
        const checked = ballotForm.querySelector(
            'input[name="position-' + positionId + '"]:checked');
        return checked ? checked.value : null;
    }

    function buildChoices() {
        return ballot.positions
            .map(function (position) {
                return { position: position, candidateId: selection(position.id) };
            })
            .filter(function (entry) {
                return entry.candidateId !== null && entry.candidateId !== '';
            })
            .map(function (entry) {
                return {
                    positionId: entry.position.id,
                    candidateId: Number(entry.candidateId)
                };
            });
    }

    function reviewChoices() {
        const unanswered = ballot.positions.find(function (position) {
            return selection(position.id) === null;
        });
        if (unanswered) {
            showError('Choose a candidate or Skip for "' + unanswered.title + '".');
            const group = ballotPositions.querySelector(
                'input[name="position-' + unanswered.id + '"]');
            if (group) {
                group.focus();
            }
            return;
        }
        clearError();
        ui.clear(reviewList);
        let skipped = 0;
        ballot.positions.forEach(function (position) {
            const candidateId = selection(position.id);
            const candidate = position.candidates.find(function (item) {
                return String(item.id) === candidateId;
            });
            if (!candidate) {
                skipped += 1;
            }
            reviewList.append(ui.el('div', { className: 'review-row' },
                ui.el('span', { className: 'review-position', text: position.title }),
                ui.el('strong', {
                    className: candidate ? 'review-choice' : 'review-choice muted',
                    text: candidate ? candidate.name : 'Skipped'
                })));
        });
        confirmSummary.textContent = (ballot.positions.length - skipped) +
            ' position(s) answered, ' + skipped + ' skipped.';
        showStep(3);
    }

    /* ---------- step 4: cast ---------- */

    async function castVote() {
        if (sending || finished) {
            return;
        }
        const choices = buildChoices();
        if (choices.length === 0) {
            showError('Select at least one candidate before casting your vote.');
            showStep(2);
            return;
        }
        sending = true;
        castButton.disabled = true;
        castButton.setAttribute('aria-busy', 'true');
        castButton.textContent = 'Sending\u2026';
        clearError();
        try {
            const receipt = await api('POST', '/api/elections/' + electionId + '/vote', {
                token: token,
                choices: choices
            });
            finished = true;
            token = null;
            showReceipt(receipt);
            showStep(5);
        } catch (error) {
            showError(friendlyMessage(error, 'Your vote could not be sent.'));
            if (error.status === 409) {
                // Already voted or the election closed: retrying cannot succeed.
                token = null;
                finished = true;
                castButton.textContent = 'Voting unavailable';
            }
        } finally {
            sending = false;
            castButton.removeAttribute('aria-busy');
            if (!finished) {
                castButton.disabled = false;
                castButton.textContent = 'Cast my vote';
            }
        }
    }

    function showReceipt(receipt) {
        document.getElementById('receipt-code').textContent = receipt.receiptCode;
        document.getElementById('receipt-time').textContent = ui.formatDateTime(receipt.castAt);
    }

    /* ---------- wiring ---------- */

    tokenButton.addEventListener('click', requestBallot);

    document.getElementById('ballot-back').addEventListener('click', function () {
        token = null;
        ballot = null;
        clearError();
        showStep(1);
    });

    document.getElementById('review-choices').addEventListener('click', reviewChoices);

    document.getElementById('review-back').addEventListener('click', function () {
        clearError();
        showStep(2);
    });

    document.getElementById('review-continue').addEventListener('click', function () {
        clearError();
        showStep(4);
    });

    document.getElementById('confirm-back').addEventListener('click', function () {
        clearError();
        showStep(3);
    });

    castButton.addEventListener('click', castVote);

    document.getElementById('copy-receipt').addEventListener('click', async function () {
        const code = document.getElementById('receipt-code').textContent;
        try {
            await navigator.clipboard.writeText(code);
            showToast('Receipt code copied.', 'success');
        } catch (ignored) {
            showToast('Could not copy automatically. Select the code and copy it.', 'error');
        }
    });
})();
