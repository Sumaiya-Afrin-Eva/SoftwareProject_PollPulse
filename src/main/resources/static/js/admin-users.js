(function () {
    'use strict';

    const PAGE_SIZE = 15;
    const rows = document.getElementById('user-rows');
    const empty = document.getElementById('user-empty');
    const search = document.getElementById('user-search');
    const roleFilter = document.getElementById('role-filter');
    const sortFilter = document.getElementById('sort-filter');
    const prev = document.getElementById('prev-page');
    const next = document.getElementById('next-page');
    const pageInfo = document.getElementById('page-info');
    const resultCount = document.getElementById('result-count');
    const drawer = document.getElementById('user-drawer');
    const backdrop = document.getElementById('user-drawer-backdrop');
    const profileForm = document.getElementById('profile-form');
    const rolesForm = document.getElementById('roles-form');
    const toggleEnabled = document.getElementById('toggle-enabled');
    let page = 0;
    let selectedUser = null;
    let searchTimer = null;

    function roleLabel(role) {
        return role.replace('ROLE_', '').replace('_', ' ');
    }

    function avatarText(name) {
        return (name || 'U').trim().split(/\s+/).slice(0, 2).map(part => part.charAt(0)).join('').toUpperCase();
    }

    function userRow(user) {
        const roleNodes = user.roles.map(role => ui.el('span', {
            className: 'role-chip role-' + role.replace('ROLE_', '').toLowerCase(),
            text: roleLabel(role)
        }));
        const campus = [user.department, user.batch ? 'Batch ' + user.batch : null].filter(Boolean);
        const details = ui.el('div', { className: 'user-primary' },
            ui.el('span', { className: 'user-avatar', text: avatarText(user.name) }),
            ui.el('span', {},
                ui.el('span', { className: 'user-name', text: user.name }),
                ui.el('span', { className: 'user-email', text: user.email })));
        const campusCell = ui.el('span', {},
            ui.el('span', { className: 'campus-detail', text: campus[0] || 'Department not set' }),
            ui.el('span', { className: 'campus-sub', text: campus[1] || (user.hall || 'No additional details') }));
        const status = ui.el('span', {
            className: 'account-state ' + (user.enabled ? 'is-enabled' : 'is-disabled'),
            text: user.enabled ? 'Active' : 'Disabled'
        });
        const action = ui.el('button', { type: 'button', className: 'row-action', text: 'View details →' });
        action.addEventListener('click', () => openUser(user.id));
        const tr = ui.el('tr', {},
            ui.el('td', {}, details),
            ui.el('td', {}, campusCell),
            ui.el('td', {}, ui.el('div', { className: 'role-list' }, roleNodes)),
            ui.el('td', {}, status),
            ui.el('td', {}, action));
        tr.addEventListener('dblclick', () => openUser(user.id));
        return tr;
    }

    async function loadUsers() {
        empty.hidden = true;
        rows.replaceChildren(ui.el('tr', {}, ui.el('td', { colspan: '5', className: 'table-message', text: 'Loading user directory…' })));
        const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE), sort: sortFilter.value });
        if (roleFilter.value) params.set('role', roleFilter.value);
        if (search.value.trim()) params.set('search', search.value.trim());
        try {
            const result = await api('GET', '/api/users?' + params.toString());
            rows.replaceChildren();
            result.content.forEach(user => rows.append(userRow(user)));
            empty.hidden = result.content.length !== 0;
            resultCount.textContent = result.totalElements + (result.totalElements === 1 ? ' account' : ' accounts');
            pageInfo.textContent = result.totalPages ? 'Page ' + (result.page + 1) + ' of ' + result.totalPages : 'Page 0 of 0';
            prev.disabled = result.page <= 0;
            next.disabled = result.page + 1 >= result.totalPages;
        } catch (error) {
            rows.replaceChildren(ui.el('tr', {}, ui.el('td', { colspan: '5', className: 'table-message', text: 'Could not load users: ' + error.message })));
            resultCount.textContent = 'Directory unavailable';
            pageInfo.textContent = '—';
            prev.disabled = true;
            next.disabled = true;
        }
    }

    async function openUser(id) {
        try {
            selectedUser = await api('GET', '/api/users/' + id);
            document.getElementById('drawer-title').textContent = selectedUser.name;
            document.getElementById('drawer-email').textContent = selectedUser.email;
            document.getElementById('drawer-avatar').textContent = avatarText(selectedUser.name);
            document.getElementById('detail-name').value = selectedUser.name || '';
            document.getElementById('detail-email').value = selectedUser.email || '';
            document.getElementById('detail-department').value = selectedUser.department || '';
            document.getElementById('detail-batch').value = selectedUser.batch || '';
            document.getElementById('detail-hall').value = selectedUser.hall || '';
            rolesForm.querySelectorAll('input[name="roles"]').forEach(input => {
                input.checked = selectedUser.roles.includes(input.value);
            });
            document.getElementById('account-status-copy').textContent = selectedUser.enabled
                ? 'This account is currently active and can sign in.'
                : 'This account is disabled and cannot sign in.';
            toggleEnabled.textContent = selectedUser.enabled ? 'Disable account' : 'Enable account';
            toggleEnabled.classList.toggle('is-enable', !selectedUser.enabled);
            drawer.hidden = false;
            backdrop.hidden = false;
            document.body.classList.add('drawer-open');
            document.getElementById('close-drawer').focus();
        } catch (error) {
            showToast('Could not load user details: ' + error.message, 'error');
        }
    }

    function closeDrawer() {
        drawer.hidden = true;
        backdrop.hidden = true;
        document.body.classList.remove('drawer-open');
        selectedUser = null;
    }

    profileForm.addEventListener('submit', async event => {
        event.preventDefault();
        if (!selectedUser) return;
        const body = {
            name: document.getElementById('detail-name').value.trim(),
            email: document.getElementById('detail-email').value.trim(),
            department: document.getElementById('detail-department').value.trim() || null,
            batch: document.getElementById('detail-batch').value.trim() || null,
            hall: document.getElementById('detail-hall').value.trim() || null
        };
        try {
            selectedUser = await api('PUT', '/api/users/' + selectedUser.id, body);
            showToast('User profile updated.', 'success');
            await openUser(selectedUser.id);
            await loadUsers();
        } catch (error) {
            showToast(error.message, 'error');
        }
    });

    rolesForm.addEventListener('submit', async event => {
        event.preventDefault();
        if (!selectedUser) return;
        const roles = Array.from(rolesForm.querySelectorAll('input[name="roles"]:checked')).map(input => input.value);
        if (!roles.length) {
            showToast('At least one role must remain assigned.', 'error');
            return;
        }
        try {
            selectedUser = await api('PATCH', '/api/users/' + selectedUser.id + '/roles', { roles: roles });
            showToast('User roles updated.', 'success');
            await openUser(selectedUser.id);
            await loadUsers();
        } catch (error) {
            showToast(error.message, 'error');
        }
    });

    toggleEnabled.addEventListener('click', async () => {
        if (!selectedUser) return;
        const nextEnabled = !selectedUser.enabled;
        const action = nextEnabled ? 'enable' : 'disable';
        if (!window.confirm('Are you sure you want to ' + action + ' this account?')) return;
        try {
            selectedUser = await api('PATCH', '/api/users/' + selectedUser.id + '/enabled', { enabled: nextEnabled });
            showToast('Account ' + (nextEnabled ? 'enabled' : 'disabled') + '.', 'success');
            await openUser(selectedUser.id);
            await loadUsers();
        } catch (error) {
            showToast(error.message, 'error');
        }
    });

    document.getElementById('close-drawer').addEventListener('click', closeDrawer);
    backdrop.addEventListener('click', closeDrawer);
    document.addEventListener('keydown', event => { if (event.key === 'Escape' && !drawer.hidden) closeDrawer(); });
    search.addEventListener('input', () => {
        window.clearTimeout(searchTimer);
        searchTimer = window.setTimeout(() => { page = 0; loadUsers(); }, 300);
    });
    roleFilter.addEventListener('change', () => { page = 0; loadUsers(); });
    sortFilter.addEventListener('change', () => { page = 0; loadUsers(); });
    document.getElementById('refresh-users').addEventListener('click', loadUsers);
    prev.addEventListener('click', () => { page = Math.max(0, page - 1); loadUsers(); });
    next.addEventListener('click', () => { page += 1; loadUsers(); });

    loadUsers();
})();
