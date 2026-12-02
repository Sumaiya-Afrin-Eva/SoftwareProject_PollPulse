/* Elections list: cards with a status badge and a status filter. */
(function () {
    'use strict';

    const PAGE_SIZE = 12;
    const list = document.getElementById('election-list');
    const filter = document.getElementById('status-filter');
    const previous = document.getElementById('prev-page');
    const next = document.getElementById('next-page');
    const pageInfo = document.getElementById('page-info');
    let page = 0;

    function card(election) {
        return ui.el('article', { className: 'election-card' },
            ui.el('div', { className: 'card-top' },
                ui.badge(election.status),
                ui.el('span', {
                    className: 'muted small',
                    text: election.ballotType === 'RANKED' ? 'Ranked ballot' : 'Single choice'
                })),
            ui.el('h2', {}, ui.el('a', { href: '/elections/' + election.id, text: election.title })),
            election.description ? ui.el('p', { className: 'muted clamp', text: election.description }) : null,
            ui.el('p', { className: 'small', text: ui.formatRange(election.startTime, election.endTime) }),
            ui.el('p', { className: 'muted small', text: ui.eligibilityText(election) }));
    }

    async function load() {
        ui.clear(list);
        list.append(ui.loading());
        const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
        if (filter.value) {
            params.set('status', filter.value);
        }
        try {
            const result = await api('GET', '/api/elections?' + params);
            ui.clear(list);
            if (result.content.length === 0) {
                list.append(ui.emptyState('No elections to show yet.'));
            }
            result.content.forEach(function (election) {
                list.append(card(election));
            });
            previous.disabled = result.page <= 0;
            next.disabled = result.page + 1 >= result.totalPages;
            pageInfo.textContent = result.totalPages > 1
                ? 'Page ' + (result.page + 1) + ' of ' + result.totalPages
                : '';
        } catch (error) {
            ui.clear(list);
            list.append(ui.emptyState('Elections could not be loaded: ' + error.message));
            previous.disabled = true;
            next.disabled = true;
        }
    }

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
