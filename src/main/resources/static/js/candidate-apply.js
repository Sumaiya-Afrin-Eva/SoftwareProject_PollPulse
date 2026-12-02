/* Candidate application: choose a position, write a manifesto, submit. */
(function () {
    'use strict';

    const NOMINATING_STATUSES = ['DRAFT', 'SCHEDULED'];
    const electionId = document.getElementById('main-content').dataset.electionId;
    const form = document.getElementById('apply-form');
    const fields = document.getElementById('apply-fields');
    const select = document.getElementById('positionId');
    const manifesto = document.getElementById('manifesto');
    const counter = document.getElementById('manifesto-count');
    const alertBox = document.getElementById('apply-alert');

    function showAlert(message) {
        alertBox.textContent = message;
        alertBox.hidden = false;
    }

    function updateCounter() {
        counter.textContent = manifesto.value.length + ' / 2000 characters';
    }

    async function load() {
        try {
            const election = await api('GET', '/api/elections/' + electionId);
            document.getElementById('apply-election').textContent = election.title;
            if (!NOMINATING_STATUSES.includes(election.status)) {
                showAlert('Nominations are closed for this election.');
                return;
            }
            const positions = await api('GET', '/api/elections/' + electionId + '/positions');
            select.replaceChildren(ui.el('option', { value: '', text: 'Choose a position' }));
            positions.forEach(function (position) {
                select.append(ui.el('option', { value: String(position.id), text: position.title }));
            });
            if (positions.length === 0) {
                showAlert('This election has no positions yet.');
                return;
            }
            fields.disabled = false;
        } catch (error) {
            showAlert(error.status === 404
                ? 'This election does not exist or is not public yet.'
                : 'The election could not be loaded: ' + error.message);
        }
    }

    form.addEventListener('submit', async function (event) {
        event.preventDefault();
        alertBox.hidden = true;
        ui.showFieldErrors(form, {});
        if (!select.value) {
            ui.showFieldErrors(form, { positionId: 'Choose the position you want to run for.' });
            select.focus();
            return;
        }
        if (!manifesto.value.trim()) {
            ui.showFieldErrors(form, { manifesto: 'Write a short manifesto.' });
            manifesto.focus();
            return;
        }
        fields.disabled = true;
        try {
            await api('POST', '/api/candidates', {
                positionId: Number(select.value),
                manifesto: manifesto.value
            });
            showToast('Nomination submitted. A commissioner will review it.', 'success');
            window.location.href = '/my-candidacies';
        } catch (error) {
            fields.disabled = false;
            ui.showFieldErrors(form, error.fieldErrors);
            showAlert(error.message);
            showToast(error.message, 'error');
        }
    });

    manifesto.addEventListener('input', updateCounter);
    load();
})();
