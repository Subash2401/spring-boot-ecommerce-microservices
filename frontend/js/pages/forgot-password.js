// Forgot-password page: username + recovery code + new password (twice).
// On success the old code is used up and the backend returns a NEW recovery code, which is
// shown once (with a download button) before the user goes on to log in.
//
// Every failure gives the same message ("Invalid username or recovery code"), so the page
// never tells whether a username exists. After 5 wrong codes in a row the backend blocks
// password reset for that account for 15 minutes.

import { api } from '../api.js';
import { clearSession } from '../auth.js';
import { renderNavbar, showAlert, showError, clearAlert, withBusyButton } from '../ui.js';
import { showRecoveryCode } from '../recovery-code.js';
import { hasWhitespace } from '../input-rules.js';

renderNavbar('forgot-password.html');

const form = document.getElementById('reset-form');
const message = document.getElementById('message');

form.addEventListener('submit', async (event) => {
	event.preventDefault(); // we send the form ourselves with fetch
	clearAlert(message);
	// Not trimmed: usernames and passwords can't contain spaces. The recovery code may have
	// spaces and dashes; the backend ignores them when it checks the code.
	const username = document.getElementById('username').value;
	const recoveryCode = document.getElementById('recovery-code').value.trim();
	const newPassword = document.getElementById('password').value;
	const confirmPassword = document.getElementById('confirm-password').value;

	// Quick checks in the browser; the backend checks everything again.
	if (!username || !recoveryCode || !newPassword || !confirmPassword) {
		showAlert(message, 'Please fill in all fields.');
		return;
	}
	if (hasWhitespace(username)) {
		showAlert(message, "Username can't contain spaces.");
		return;
	}
	if (hasWhitespace(newPassword)) {
		showAlert(message, "New password can't contain spaces.");
		return;
	}
	if (hasWhitespace(confirmPassword)) {
		showAlert(message, "Repeated password can't contain spaces.");
		return;
	}
	if (newPassword.length < 8 || newPassword.length > 72) {
		showAlert(message, 'The new password must be 8 to 72 characters.');
		return;
	}
	if (newPassword !== confirmPassword) {
		showAlert(message, 'The two passwords do not match.');
		return;
	}

	await withBusyButton(document.getElementById('submit'), async () => {
		try {
			// auth: false = no access token, and a 401 here is not "please log in again"
			const result = await api('/users/reset-password', {
				method: 'POST', body: { username, recoveryCode, newPassword, confirmPassword }, auth: false,
			});
			// The reset ended every login session on the server; forget this tab's one too
			clearSession();
			document.getElementById('reset-box').classList.add('d-none');
			const recovery = document.getElementById('recovery');
			recovery.classList.remove('d-none');
			showRecoveryCode(recovery, {
				title: 'Your password was changed',
				text: 'Your old recovery code no longer works. Here is your NEW recovery code.',
				username: username.toLowerCase(), // usernames are stored in lower case
				code: result.recoveryCode,
				continueText: 'Continue to log in',
				continueHref: 'login.html?reset=1',
			});
		} catch (error) {
			// 401 "Invalid username or recovery code", 400 a field is wrong, 429 too many tries
			showError(message, error, 'The password could not be changed.');
		}
	});
});
