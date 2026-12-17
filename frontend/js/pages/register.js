// Register page: name + username + password (twice) -> creates the account, then shows the
// recovery code ONCE (with a download button) before the user goes on to the login page.

import { api } from '../api.js';
import { renderNavbar, showAlert, showError, clearAlert, withBusyButton } from '../ui.js';
import { showRecoveryCode } from '../recovery-code.js';
import { NAME_MESSAGE, isValidName, hasWhitespace } from '../input-rules.js';

// Same rule as the backend (UsernameRules.PATTERN): 3-20 letters, digits, '.', '_' or '-'
const USERNAME_PATTERN = /^[A-Za-z0-9._-]{3,20}$/;

renderNavbar('register.html');

const form = document.getElementById('register-form');
const message = document.getElementById('message');

form.addEventListener('submit', async (event) => {
	event.preventDefault();
	clearAlert(message);
	// Not trimmed: a value with wrong spaces gets a message instead of being changed silently
	const name = document.getElementById('name').value;
	const username = document.getElementById('username').value;
	const password = document.getElementById('password').value;
	const confirmPassword = document.getElementById('confirm-password').value;

	// Quick checks in the browser; the backend checks everything again.
	if (!name || !username || !password || !confirmPassword) {
		showAlert(message, 'Please fill in all fields.');
		return;
	}
	if (!isValidName(name)) {
		showAlert(message, NAME_MESSAGE);
		return;
	}
	if (hasWhitespace(username)) {
		showAlert(message, "Username can't contain spaces.");
		return;
	}
	if (!USERNAME_PATTERN.test(username)) {
		showAlert(message, 'The username must be 3 to 20 characters: letters, digits, dot, underscore or minus.');
		return;
	}
	if (hasWhitespace(password)) {
		showAlert(message, "Password can't contain spaces.");
		return;
	}
	if (hasWhitespace(confirmPassword)) {
		showAlert(message, "Repeated password can't contain spaces.");
		return;
	}
	if (password.length < 8 || password.length > 72) {
		showAlert(message, 'The password must be 8 to 72 characters.');
		return;
	}
	if (password !== confirmPassword) {
		showAlert(message, 'The two passwords do not match.');
		return;
	}

	await withBusyButton(document.getElementById('submit'), async () => {
		try {
			const account = await api('/users/register', {
				method: 'POST', body: { name, username, password, confirmPassword }, auth: false,
			});
			// The answer contains the recovery code; this is the only time it is ever sent
			document.getElementById('register-box').classList.add('d-none');
			const recovery = document.getElementById('recovery');
			recovery.classList.remove('d-none');
			showRecoveryCode(recovery, {
				title: 'Your account is ready',
				text: 'Here is your recovery code. If you ever forget your password, you can set a new one with your username and this code.',
				username: account.username,
				code: account.recoveryCode,
				continueText: 'Continue to log in',
				// Only a flag in the URL, never the username (URLs end up in history and logs)
				continueHref: 'login.html?registered=1',
			});
		} catch (error) {
			// 400: the backend says which field is wrong; 409: username already taken
			showError(message, error, 'Registration failed.');
		}
	});
});
