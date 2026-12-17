// Login page: username + password -> access token (sessionStorage) + refresh cookie (HttpOnly).

import { api } from '../api.js';
import { setAccessToken, setCurrentUser, safeNextPage } from '../auth.js';
import { rememberLogin, leaveShopIfAdmin } from '../session.js';
import { renderNavbar, showAlert, showError, clearAlert, withBusyButton } from '../ui.js';
import { hasWhitespace } from '../input-rules.js';

renderNavbar('login.html');

const form = document.getElementById('login-form');
const message = document.getElementById('message');
const params = new URLSearchParams(location.search);

// Messages from other pages ("you are registered", "you logged out")
if (params.get('registered')) {
	showAlert(message, 'Your account was created. Please log in.', 'success');
}
if (params.get('reset')) {
	showAlert(message, 'Your password was changed. Please log in with the new password.', 'success');
}
if (params.get('loggedOut')) {
	showAlert(message, 'You are logged out.', 'info');
}

form.addEventListener('submit', async (event) => {
	event.preventDefault(); // we send the form ourselves with fetch
	clearAlert(message);
	// Not trimmed: no username or password can contain spaces, so say so instead
	const username = document.getElementById('username').value;
	const password = document.getElementById('password').value;
	if (!username || !password) {
		showAlert(message, 'Please enter your username and password.');
		return;
	}
	if (hasWhitespace(username)) {
		showAlert(message, "Username can't contain spaces.");
		return;
	}
	if (hasWhitespace(password)) {
		showAlert(message, "Password can't contain spaces.");
		return;
	}

	await withBusyButton(document.getElementById('submit'), async () => {
		try {
			// credentials: 'include' lets the browser save the refresh-token cookie from the answer
			const tokens = await api('/users/login', {
				method: 'POST', body: { username, password }, auth: false, credentials: 'include',
			});
			setAccessToken(tokens.accessToken);
			setCurrentUser(await api('/users/me'));
			rememberLogin();
			// An admin always goes to the admin pages, never back to the cart or another shop page
			if (!leaveShopIfAdmin()) {
				location.href = safeNextPage(params.get('next'));
			}
		} catch (error) {
			// 401 "Invalid username or password" (also for a locked account, so the answer never
			// tells whether the username exists), 429 too many tries: ApiError has the message
			showError(message, error, 'Login failed.');
		}
	});
});
