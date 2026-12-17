// A new tab has no access token but may have a valid refresh cookie: try one silent refresh, only if logged in before (rate limit)

import { api, refreshAccessToken } from './api.js';
import { isLoggedIn, isAdmin, getCurrentUser, setCurrentUser, clearSession, goToLogin } from './auth.js';
import { clearCart } from './cart-store.js';

const MAYBE_LOGGED_IN_KEY = 'maybeLoggedIn';

export function rememberLogin() {
	localStorage.setItem(MAYBE_LOGGED_IN_KEY, '1');
}

export async function restoreSession() {
	if (!isLoggedIn()) {
		if (localStorage.getItem(MAYBE_LOGGED_IN_KEY) !== '1') {
			return false;
		}
		const refreshed = await refreshAccessToken();
		if (!refreshed) {
			localStorage.removeItem(MAYBE_LOGGED_IN_KEY);
			return false;
		}
	}
	if (!getCurrentUser()) {
		setCurrentUser(await api('/users/me'));
	}
	return true;
}

export async function requireLogin() {
	const loggedIn = await restoreSession();
	if (!loggedIn) {
		goToLogin();
	}
	return loggedIn;
}

// Admins do not shop: clear the cart and go to the admin pages; replace() keeps the shop page out of history
export function leaveShopIfAdmin() {
	if (!isAdmin()) {
		return false;
	}
	clearCart();
	location.replace('admin-products.html');
	return true;
}

export async function logout() {
	try {
		await api('/users/logout', { method: 'POST', auth: false, credentials: 'include' });
	} catch {
	}
	clearSession();
	localStorage.removeItem(MAYBE_LOGGED_IN_KEY);
	location.href = 'login.html?loggedOut=1';
}
