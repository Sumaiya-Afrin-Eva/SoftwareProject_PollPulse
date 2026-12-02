/*
 * Shared browser helpers for every PollPulse page (other modules reuse them):
 *   window.api(method, url, body)   JSON call with the CSRF header; rejects with an
 *                                   Error carrying .status and .fieldErrors
 *   window.showToast(message, type) short "success" or "error" message
 *   window.ui                       small DOM helpers used by the page scripts
 * It also keeps the unread badge in the navbar up to date.
 */
(function () {
    'use strict';

    const UNREAD_POLL_MS = 30000;

    function meta(name) {
        const element = document.querySelector('meta[name="' + name + '"]');
        return element ? element.content : null;
    }

    function apiError(message, status, fieldErrors) {
        const error = new Error(message);
        error.status = status;
        error.fieldErrors = fieldErrors || {};
        return error;
    }

    async function api(method, url, body) {
        const headers = { Accept: 'application/json' };
        const options = { method: method, headers: headers, credentials: 'same-origin' };
        if (body !== undefined && body !== null) {
            headers['Content-Type'] = 'application/json';
            options.body = JSON.stringify(body);
        }
        const csrfToken = meta('_csrf');
        if (csrfToken && method !== 'GET') {
            headers[meta('_csrf_header') || 'X-CSRF-TOKEN'] = csrfToken;
        }

        let response;
        try {
            response = await fetch(url, options);
        } catch (networkError) {
            throw apiError('Could not reach the server. Check your connection and try again.', 0);
        }

        if (response.status === 401) {
            window.location.href = '/login';
            throw apiError('Your session has ended. Please log in again.', 401);
        }
        if (response.status === 204) {
            return null;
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
            const message = (data && data.message) || 'The request failed (status ' + response.status + ').';
            throw apiError(message, response.status, data && data.fieldErrors);
        }
        return data;
    }

    function showToast(message, type) {
        const kind = type === 'error' ? 'error' : 'success';
        let region = document.getElementById('toast-region');
        if (!region) {
            region = document.createElement('div');
            region.id = 'toast-region';
            region.className = 'toast-region';
            document.body.appendChild(region);
        }
        const toast = document.createElement('div');
        toast.className = 'toast toast-' + kind;
        // "alert" is announced at once by screen readers, "status" politely.
        toast.setAttribute('role', kind === 'error' ? 'alert' : 'status');
        const text = document.createElement('span');
        text.textContent = message;
        const close = document.createElement('button');
        close.type = 'button';
        close.className = 'toast-close';
        close.setAttribute('aria-label', 'Dismiss message');
        close.textContent = '×';
        close.addEventListener('click', function () {
            toast.remove();
        });
        toast.append(text, close);
        region.appendChild(toast);
        window.setTimeout(function () {
            toast.remove();
        }, kind === 'error' ? 8000 : 4000);
    }

    /* ---------- DOM helpers ---------- */

    function el(tag, props) {
        const element = document.createElement(tag);
        Object.entries(props || {}).forEach(function ([key, value]) {
            if (value === null || value === undefined || value === false) {
                return;
            }
            if (key === 'className') {
                element.className = value;
            } else if (key === 'text') {
                element.textContent = value;
            } else if (key.startsWith('on') && typeof value === 'function') {
                element.addEventListener(key.slice(2).toLowerCase(), value);
            } else if (value === true) {
                element.setAttribute(key, '');
            } else {
                element.setAttribute(key, value);
            }
        });
        const children = Array.prototype.slice.call(arguments, 2).flat();
        children.forEach(function (child) {
            if (child === null || child === undefined || child === false) {
                return;
            }
            element.append(child instanceof Node ? child : String(child));
        });
        return element;
    }

    const STATUS_LABELS = {
        DRAFT: 'Draft',
        SCHEDULED: 'Scheduled',
        OPEN: 'Open',
        CLOSED: 'Closed',
        PUBLISHED: 'Published',
        PENDING: 'Pending',
        APPROVED: 'Approved',
        REJECTED: 'Rejected'
    };

    function statusLabel(status) {
        return STATUS_LABELS[status] || status;
    }

    function badge(status) {
        return el('span', { className: 'badge badge-' + String(status).toLowerCase(), text: statusLabel(status) });
    }

    function formatDateTime(value) {
        if (!value) {
            return '';
        }
        const date = new Date(value);
        if (Number.isNaN(date.getTime())) {
            return value;
        }
        return date.toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' });
    }

    function formatRange(start, end) {
        return formatDateTime(start) + ' – ' + formatDateTime(end);
    }

    function eligibilityText(election) {
        const rules = [];
        if (election.eligibleDepartment) {
            rules.push('Department ' + election.eligibleDepartment);
        }
        if (election.eligibleBatch) {
            rules.push('Batch ' + election.eligibleBatch);
        }
        if (election.eligibleHall) {
            rules.push(election.eligibleHall);
        }
        return rules.length ? rules.join(' · ') : 'Open to every student';
    }

    function clear(node) {
        node.replaceChildren();
    }

    function emptyState(message) {
        return el('div', { className: 'empty-state' }, el('p', { text: message }));
    }

    function loading() {
        return el('p', { className: 'muted', role: 'status', text: 'Loading…' });
    }

    function showFieldErrors(form, fieldErrors) {
        form.querySelectorAll('[data-error-for]').forEach(function (node) {
            node.textContent = '';
        });
        Object.entries(fieldErrors || {}).forEach(function ([field, message]) {
            const target = form.querySelector('[data-error-for="' + field + '"]');
            if (target) {
                target.textContent = message;
            }
        });
    }

    /* ---------- navbar ---------- */

    async function refreshUnreadCount() {
        const badgeElement = document.querySelector('[data-unread-badge]');
        if (!badgeElement) {
            return;
        }
        try {
            const result = await api('GET', '/api/notifications/unread-count');
            const count = result ? result.count : 0;
            badgeElement.textContent = count > 99 ? '99+' : String(count);
            badgeElement.setAttribute('aria-label', count + ' unread');
            badgeElement.hidden = count === 0;
        } catch (ignored) {
            // The badge is a convenience; a failed poll is not worth interrupting the page.
        }
    }

    function markCurrentLink() {
        document.querySelectorAll('.app-nav a[href]').forEach(function (link) {
            const path = new URL(link.href, window.location.origin).pathname;
            const here = window.location.pathname;
            if (here === path || here.startsWith(path + '/')) {
                link.setAttribute('aria-current', 'page');
            }
        });
    }

    window.api = api;
    window.showToast = showToast;
    window.refreshUnreadCount = refreshUnreadCount;
    window.ui = {
        el: el,
        badge: badge,
        statusLabel: statusLabel,
        formatDateTime: formatDateTime,
        formatRange: formatRange,
        eligibilityText: eligibilityText,
        clear: clear,
        emptyState: emptyState,
        loading: loading,
        showFieldErrors: showFieldErrors
    };

    document.addEventListener('DOMContentLoaded', function () {
        markCurrentLink();
        if (document.querySelector('[data-unread-badge]')) {
            refreshUnreadCount();
            window.setInterval(refreshUnreadCount, UNREAD_POLL_MS);
        }
    });
})();
