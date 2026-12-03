/* Notifications: list, mark one as read, mark all as read. */
(function () {
    'use strict';

    const PAGE_SIZE = 20;
    const list = document.getElementById('notification-list');
    const unreadOnly = document.getElementById('unread-only');
    const markAll = document.getElementById('mark-all');
    const loadMore = document.getElementById('load-more');
    let page = 0;

    function item(notification) {
        const row = ui.el('article', { className: 'list-item' + (notification.read ? '' : ' notification-unread') },
            ui.el('p', { className: 'manifesto', text: notification.message }),
            ui.el('p', { className: 'muted small' },
                ui.formatDateTime(notification.createdAt),
                notification.read ? ' · Read' : ' · Unread'));
        if (!notification.read) {
            row.append(ui.el('button', { className: 'button button-secondary button-small', type: 'button',
                text: 'Mark as read',
                onclick: async function () {
                    try {
                        await api('PATCH', '/api/notifications/' + notification.id + '/read');
                        refreshUnreadCount();
                        reload();
                    } catch (error) {
                        showToast(error.message, 'error');
                    }
                } }));
        }
        return row;
    }

    async function fetchPage(append) {
        if (!append) {
            list.replaceChildren(ui.loading());
        }
        const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
        if (unreadOnly.checked) {
            params.set('unreadOnly', 'true');
        }
        try {
            const result = await api('GET', '/api/notifications?' + params);
            if (!append) {
                ui.clear(list);
            }
            if (result.totalElements === 0) {
                list.append(ui.emptyState(unreadOnly.checked ? 'You have no unread notifications.' : 'You have no notifications yet.'));
            }
            result.content.forEach(function (notification) {
                list.append(item(notification));
            });
            loadMore.hidden = result.page + 1 >= result.totalPages;
        } catch (error) {
            ui.clear(list);
            list.append(ui.emptyState('Notifications could not be loaded: ' + error.message));
            loadMore.hidden = true;
        }
    }

    function reload() {
        page = 0;
        fetchPage(false);
    }

    markAll.addEventListener('click', async function () {
        try {
            await api('PATCH', '/api/notifications/read-all');
            showToast('All notifications marked as read.', 'success');
            refreshUnreadCount();
            reload();
        } catch (error) {
            showToast(error.message, 'error');
        }
    });
    unreadOnly.addEventListener('change', reload);
    loadMore.addEventListener('click', function () {
        page += 1;
        fetchPage(true);
    });

    reload();
})();
