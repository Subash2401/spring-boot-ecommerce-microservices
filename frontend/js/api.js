// The only fetch wrapper: adds the token, refreshes once on 401, turns errors into ApiError

import { API_BASE } from './config.js';
import { getAccessToken, setAccessToken, clearSession, goToLogin } from './auth.js';

export class ApiError extends Error {
	constructor(status, message) {
		super(message);
		this.status = status;
	}
}

// For these statuses the backend's own message says exactly what is wrong
const MESSAGES = {
	0: 'Cannot reach the server. Is the backend running?',
	400: 'Please check what you entered.',
	401: 'Please log in again.',
	403: 'You are not allowed to do that.',
	404: 'Not found.',
	409: 'This changed in the meantime. Please reload the page and try again.',
	413: 'That is too large to send (maximum 1 MB).',
	415: 'The server did not accept the request format.',
	423: 'Your account is locked for 15 minutes after too many wrong passwords.',
	429: 'Too many requests. Please wait a moment and try again.',
	500: 'Something went wrong on the server. Please try again.',
	503: 'The service is busy right now. Please try again in a few seconds.',
};
const USE_BACKEND_MESSAGE = [400, 401, 404, 409, 423];

async function send(path, { method = 'GET', body, auth = true, credentials = 'omit' }) {
	const headers = {};
	if (body !== undefined) {
		headers['Content-Type'] = 'application/json';
	}
	const token = getAccessToken();
	if (auth && token) {
		headers['Authorization'] = 'Bearer ' + token;
	}
	try {
		return await fetch(API_BASE + path, {
			method,
			headers,
			body: body === undefined ? undefined : JSON.stringify(body),
			credentials, // 'include' only for login/refresh/logout
		});
	} catch {
		throw new ApiError(0, MESSAGES[0]);
	}
}

async function toApiError(response) {
	let backendMessage = null;
	try {
		const data = await response.json();
		backendMessage = data.message || null;
	} catch {
	}
	const status = response.status;
	const message = (USE_BACKEND_MESSAGE.includes(status) && backendMessage)
		|| MESSAGES[status] || MESSAGES[500];
	return new ApiError(status, message);
}

// One shared refresh per tab: a second refresh would reuse the token and log us out. No cross-tab lock: navigator.locks needs HTTPS
let refreshInFlight = null;

export function refreshAccessToken() {
	if (!refreshInFlight) {
		refreshInFlight = doRefresh().finally(() => {
			refreshInFlight = null;
		});
	}
	return refreshInFlight;
}

async function doRefresh() {
	try {
		const response = await send('/users/refresh', { method: 'POST', auth: false, credentials: 'include' });
		if (!response.ok) {
			return false;
		}
		const data = await response.json();
		setAccessToken(data.accessToken);
		return true;
	} catch {
		return false;
	}
}

export async function api(path, options = {}) {
	let response = await send(path, options);

	if (response.status === 401 && options.auth !== false) {
		const refreshed = await refreshAccessToken();
		if (refreshed) {
			response = await send(path, options);
		}
		if (!refreshed || response.status === 401) {
			clearSession();
			goToLogin();
			throw new ApiError(401, MESSAGES[401]);
		}
	}

	if (!response.ok) {
		throw await toApiError(response);
	}
	return response.status === 204 ? null : response.json();
}
