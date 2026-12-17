// Access token in sessionStorage (per tab); the refresh token is an HttpOnly cookie

const ACCESS_TOKEN_KEY = 'accessToken';
const USER_KEY = 'currentUser';

export function getAccessToken() {
	return sessionStorage.getItem(ACCESS_TOKEN_KEY);
}

export function setAccessToken(token) {
	sessionStorage.setItem(ACCESS_TOKEN_KEY, token);
}

export function getCurrentUser() {
	const json = sessionStorage.getItem(USER_KEY);
	return json ? JSON.parse(json) : null;
}

export function setCurrentUser(user) {
	sessionStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function isLoggedIn() {
	return getAccessToken() !== null;
}

// UI only; the backend checks the role on every request
export function isAdmin() {
	const user = getCurrentUser();
	return user !== null && Array.isArray(user.roles) && user.roles.includes('ADMIN');
}

export function clearSession() {
	sessionStorage.removeItem(ACCESS_TOKEN_KEY);
	sessionStorage.removeItem(USER_KEY);
}

export function goToLogin() {
	const here = location.pathname.split('/').pop() + location.search;
	location.href = 'login.html?next=' + encodeURIComponent(here);
}

// Only our own pages, never another website
export function safeNextPage(next) {
	if (next && /^[a-z-]+\.html(\?[\w=&%.-]*)?$/i.test(next)) {
		return next;
	}
	return 'index.html';
}
