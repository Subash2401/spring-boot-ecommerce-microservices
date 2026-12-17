// The server keeps only a hash, so Continue waits until the code is saved

import { el } from './ui.js';

export function showRecoveryCode(container, { title, text, username, code, continueText, continueHref }) {
	const continueButton = el('a', { class: 'btn btn-primary disabled', href: continueHref, text: continueText,
		'aria-disabled': 'true' });
	const savedCheckbox = el('input', { class: 'form-check-input', type: 'checkbox', id: 'code-saved',
		on: { change: () => enableContinue(continueButton, savedCheckbox.checked) } });

	const downloadButton = el('button', { type: 'button', class: 'btn btn-outline-primary', text: 'Download (.txt)',
		on: { click: () => {
			downloadCode(username, code);
			savedCheckbox.checked = true;
			enableContinue(continueButton, true);
		} } });

	container.replaceChildren(
		el('h1', { class: 'h4 mb-3', text: title }),
		el('p', { text }),
		el('div', { class: 'alert alert-warning', role: 'alert' }, [
			el('strong', { text: 'Save this code now. ' }),
			'It is the only way to reset a forgotten password, it will not be shown again, '
				+ 'and it can be used once (you then get a new one).',
		]),
		el('div', { class: 'small text-muted', text: 'Username' }),
		el('p', { class: 'fw-semibold', text: username }),
		el('div', { class: 'small text-muted', text: 'Recovery code' }),
		el('p', { class: 'recovery-code', id: 'recovery-code', text: code }),
		el('div', { class: 'd-grid gap-2 mb-3' }, [downloadButton]),
		el('div', { class: 'form-check mb-3' }, [
			savedCheckbox,
			el('label', { class: 'form-check-label', for: 'code-saved', text: 'I have saved my recovery code' }),
		]),
		el('div', { class: 'd-grid' }, [continueButton]),
	);
}

function enableContinue(button, enabled) {
	button.classList.toggle('disabled', !enabled);
	button.setAttribute('aria-disabled', String(!enabled));
}

function downloadCode(username, code) {
	const text = 'E-Cart recovery code\r\n\r\n'
		+ 'Username:      ' + username + '\r\n'
		+ 'Recovery code: ' + code + '\r\n\r\n'
		+ 'Keep this file somewhere safe. You need the code to reset a forgotten password.\r\n'
		+ 'Each code works once: after a reset you get a new one.\r\n';
	const file = new Blob([text], { type: 'text/plain' });
	const url = URL.createObjectURL(file);
	const link = el('a', { href: url, download: 'e-cart-recovery-code.txt' });
	document.body.append(link);
	link.click();
	link.remove();
	// Let the download start before the address is freed
	setTimeout(() => URL.revokeObjectURL(url), 1000);
}
