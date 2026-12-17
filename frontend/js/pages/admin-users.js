// Admin: list of all users, from GET /users/all?page=..&size=.. (oldest first), with a Delete
// button for every user that is not an admin: DELETE /users/{id} after a confirmation.
// The page is only SHOWN to admins; the backend checks the ADMIN role anyway
// (a normal user gets 403) and refuses to delete an admin account (409).
// A deleted user's orders and payments stay; the Admin: orders page shows "deleted user".

import { api } from '../api.js';
import { isAdmin } from '../auth.js';
import { requireLogin } from '../session.js';
import {
	el, renderNavbar, showAlert, showError, clearAlert, showLoading, showEmpty, renderPager, confirmDialog,
} from '../ui.js';

const message = document.getElementById('message');
const list = document.getElementById('users');
const pager = document.getElementById('pager');

const PER_PAGE = 10;
let page = 0;
let rowsOnPage = 0; // to step back one page when its last user is deleted

async function loadUsers() {
	showLoading(list, 'Loading users...');
	try {
		const data = await api('/users/all?page=' + page + '&size=' + PER_PAGE);
		if (data.content.length === 0) {
			showEmpty(list, 'No users yet.');
		} else {
			list.replaceChildren(userTable(data.content));
		}
		rowsOnPage = data.content.length;
		renderPager(pager, data.page, (newPage) => {
			page = newPage;
			loadUsers();
		});
	} catch (error) {
		list.replaceChildren();
		showError(message, error, 'Could not load the users.');
	}
}

// Every value is set with textContent (through el), so a name like "<b>x</b>" shows as text
function userTable(users) {
	const rows = users.map((user) => el('tr', {}, [
		el('td', { class: 'text-muted', text: String(user.id) }),
		el('td', { text: user.name }),
		el('td', { text: user.username }),
		el('td', {}, user.roles.map((role) => el('span', {
			class: 'badge me-1 ' + (role === 'ADMIN' ? 'bg-danger' : 'bg-secondary'), text: role,
		}))),
		// Admins cannot be deleted (the backend refuses too), so they get no button
		el('td', { class: 'text-end' }, [
			user.roles.includes('ADMIN') ? null : el('button', {
				class: 'btn btn-sm btn-outline-danger', text: 'Delete', on: { click: () => deleteUser(user) },
			}),
		]),
	]));
	return el('div', { class: 'table-responsive' }, [
		el('table', { class: 'table align-middle mb-0' }, [
			el('thead', {}, [el('tr', {}, [
				el('th', { text: 'ID' }),
				el('th', { text: 'Name' }),
				el('th', { text: 'Username' }),
				el('th', { text: 'Roles' }),
				el('th', {}),
			])]),
			el('tbody', {}, rows),
		]),
	]);
}

async function deleteUser(user) {
	const confirmed = await confirmDialog({
		title: 'Delete user',
		message: 'Delete the user "' + user.username + '"? They are logged out at once and cannot log in again. '
			+ 'Their orders and payments stay as history. This cannot be undone.',
		confirmText: 'Delete',
		danger: true,
	});
	if (!confirmed) {
		return;
	}
	clearAlert(message);
	try {
		await api('/users/' + user.id, { method: 'DELETE' });
		showAlert(message, 'The user "' + user.username + '" was deleted.', 'success');
		if (rowsOnPage === 1 && page > 0) {
			page -= 1; // that was the only user on this page
		}
		loadUsers();
	} catch (error) {
		// 409 admin account, 404 already deleted, 503 try again later: ApiError has the message
		showError(message, error, 'Could not delete the user.');
	}
}

// Start
if (await requireLogin()) {
	renderNavbar('admin-users.html');
	if (isAdmin()) {
		document.getElementById('admin-area').classList.remove('d-none');
		loadUsers();
	} else {
		showAlert(message, 'This page is for admins only.', 'warning');
	}
}
