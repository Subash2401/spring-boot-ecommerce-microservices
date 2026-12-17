
import { api } from '../api.js';
import { setAccessToken, setCurrentUser, safeNextPage } from '../auth.js';
import { rememberLogin, leaveShopIfAdmin } from '../session.js';
import { renderNavbar, showAlert, showError, clearAlert, withBusyButton } from '../ui.js';
import { hasWhitespace } from '../input-rules.js';

renderNavbar('login.html');

const form = document.getElementById('login-form');
const message = document.getElementById('message');
const params = new URLSearchParams(location.search);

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
	event.preventDefault();
	clearAlert(message);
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
			// Lets the browser save the refresh cookie
			const tokens = await api('/users/login', {
				method: 'POST', body: { username, password }, auth: false, credentials: 'include',
			});
			setAccessToken(tokens.accessToken);
			setCurrentUser(await api('/users/me'));
			rememberLogin();
			if (!leaveShopIfAdmin()) {
				location.href = safeNextPage(params.get('next'));
			}
		} catch (error) {
			showError(message, error, 'Login failed.');
		}
	});
});
