/* My candidacies: status, commissioner remarks, edit manifesto and withdraw. */
(function () {
    'use strict';

    const NOMINATING_STATUSES = ['DRAFT', 'SCHEDULED'];
    const list = document.getElementById('candidacy-list');

    async function loadElections(candidacies) {
        const ids = Array.from(new Set(candidacies.map(function (candidacy) {
            return candidacy.electionId;
        })));
        const elections = {};
        await Promise.all(ids.map(async function (id) {
            try {
                elections[id] = await api('GET', '/api/elections/' + id);
            } catch (ignored) {
                elections[id] = null;
            }
        }));
        return elections;
    }

    function editForm(candidacy, onDone) {
        const textarea = ui.el('textarea', { id: 'manifesto-' + candidacy.id, maxlength: '2000', required: true });
        textarea.value = candidacy.manifesto || '';
        const error = ui.el('span', { className: 'field-error' });
        const form = ui.el('form', { className: 'form-field', style: 'margin-top: 0.75rem' },
            ui.el('label', { for: 'manifesto-' + candidacy.id, text: 'Edit manifesto' }),
            textarea,
            error,
            ui.el('div', { className: 'actions' },
                ui.el('button', { className: 'button button-small', type: 'submit', text: 'Save' }),
                ui.el('button', { className: 'button button-secondary button-small', type: 'button',
                    text: 'Cancel', onclick: onDone })));
        form.addEventListener('submit', async function (event) {
            event.preventDefault();
            error.textContent = '';
            try {
                await api('PUT', '/api/candidates/' + candidacy.id, { manifesto: textarea.value });
                showToast('Manifesto updated.', 'success');
                load();
            } catch (failure) {
                error.textContent = (failure.fieldErrors && failure.fieldErrors.manifesto) || failure.message;
                showToast(failure.message, 'error');
            }
        });
        return form;
    }

    async function withdraw(candidacy) {
        if (!window.confirm('Withdraw your candidacy for ' + candidacy.positionTitle + '? This cannot be undone.')) {
            return;
        }
        try {
            await api('DELETE', '/api/candidates/' + candidacy.id);
            showToast('Your candidacy was withdrawn.', 'success');
            load();
        } catch (error) {
            showToast(error.message, 'error');
        }
    }

    function item(candidacy, election) {
        const canChange = election && NOMINATING_STATUSES.includes(election.status);
        const editArea = ui.el('div');
        const row = ui.el('article', { className: 'list-item' },
            ui.el('div', { className: 'card-top' },
                ui.el('h3', { text: candidacy.positionTitle }),
                ui.badge(candidacy.status)),
            ui.el('p', { className: 'muted small' },
                election
                    ? ui.el('a', { href: '/elections/' + candidacy.electionId, text: election.title })
                    : 'Election ' + candidacy.electionId,
                election ? ' · ' + ui.statusLabel(election.status) : null),
            ui.el('p', { className: 'manifesto', text: candidacy.manifesto }),
            candidacy.remarks
                ? ui.el('p', { className: 'remarks small' }, ui.el('strong', { text: 'Commissioner remarks: ' }), candidacy.remarks)
                : null,
            editArea);

        if (canChange) {
            const buttons = ui.el('div', { className: 'actions', style: 'margin-top: 0.75rem' },
                ui.el('button', { className: 'button button-secondary button-small', type: 'button', text: 'Edit manifesto',
                    onclick: function () {
                        buttons.hidden = true;
                        editArea.replaceChildren(editForm(candidacy, function () {
                            editArea.replaceChildren();
                            buttons.hidden = false;
                        }));
                    } }),
                ui.el('button', { className: 'button button-danger button-small', type: 'button', text: 'Withdraw',
                    onclick: function () {
                        withdraw(candidacy);
                    } }));
            row.append(buttons);
        } else {
            row.append(ui.el('p', { className: 'muted small', text: 'Nominations are closed, so this candidacy can no longer be changed.' }));
        }
        return row;
    }

    async function load() {
        list.replaceChildren(ui.loading());
        try {
            const candidacies = await api('GET', '/api/candidates/me');
            const elections = await loadElections(candidacies);
            ui.clear(list);
            if (candidacies.length === 0) {
                list.append(ui.emptyState('You have not applied for any position yet.'));
                return;
            }
            candidacies.forEach(function (candidacy) {
                list.append(item(candidacy, elections[candidacy.electionId]));
            });
        } catch (error) {
            ui.clear(list);
            list.append(ui.emptyState('Your candidacies could not be loaded: ' + error.message));
        }
    }

    load();
})();
