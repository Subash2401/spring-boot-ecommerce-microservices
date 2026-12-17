
import { api } from '../api.js';
import { isAdmin } from '../auth.js';
import { requireLogin } from '../session.js';
import {
	el, formatDate, formatMoney, statusBadge, reasonText, renderNavbar, showAlert, showError, showLoading,
	showEmpty, renderPager,
} from '../ui.js';

const message = document.getElementById('message');
const list = document.getElementById('orders');
const pager = document.getElementById('pager');

const PER_PAGE = 10;
let page = 0;

async function loadOrders() {
	showLoading(list, 'Loading orders...');
	try {
		const data = await api('/orders/all?page=' + page + '&size=' + PER_PAGE);
		if (data.content.length === 0) {
			showEmpty(list, 'No orders yet.');
		} else {
			const userIds = [...new Set(data.content.map((order) => order.userId))];
			const orderIds = data.content.map((order) => order.id);
			const [names, payments] = await Promise.all([
				api('/users/names?ids=' + userIds.join(',')),
				api('/payments/status?orderIds=' + orderIds.join(',')),
			]);
			const paymentStatus = {};
			for (const payment of payments) {
				paymentStatus[payment.orderId] = payment.status;
			}
			list.replaceChildren(orderTable(data.content, names, paymentStatus));
		}
		renderPager(pager, data.page, (newPage) => {
			page = newPage;
			loadOrders();
		});
	} catch (error) {
		list.replaceChildren();
		showError(message, error, 'Could not load the orders.');
	}
}

// JSON keys are strings
function orderTable(orders, names, paymentStatus) {
	const rows = orders.map((order) => {
		const username = names[order.userId];
		const payment = paymentStatus[order.id];
		return el('tr', {}, [
			el('td', { class: 'text-muted', text: '#' + order.id }),
			el('td', { class: 'small', text: formatDate(order.createdAt) }),
			username
				? el('td', { text: username })
				: el('td', { class: 'text-muted fst-italic', text: 'deleted user' }),
			el('td', {}, [
				statusBadge(order.status),
				order.cancellationReason
					? el('div', { class: 'text-danger small', text: cancelReason(order.cancellationReason) })
					: null,
			]),
			el('td', { class: 'text-end', text: formatMoney(order.totalAmount) }),
			el('td', {}, [payment ? paymentBadge(payment) : el('span', { class: 'text-muted', text: '—' })]),
		]);
	});
	return el('div', { class: 'table-responsive' }, [
		el('table', { class: 'table align-middle mb-0' }, [
			el('thead', {}, [el('tr', {}, [
				el('th', { text: 'Order' }),
				el('th', { text: 'Date' }),
				el('th', { text: 'User' }),
				el('th', { text: 'Status' }),
				el('th', { class: 'text-end', text: 'Total' }),
				el('th', { text: 'Payment' }),
			])]),
			el('tbody', {}, rows),
		]),
	]);
}

// statusBadge's PENDING means the ORDER's "Checking stock"
function paymentBadge(status) {
	return status === 'PENDING'
		? el('span', { class: 'badge bg-warning text-dark', text: 'Not paid yet' })
		: statusBadge(status);
}

function cancelReason(reason) {
	return reason === 'USER_CANCELLED' ? 'Cancelled by the user' : reasonText(reason);
}

if (await requireLogin()) {
	renderNavbar('admin-orders.html');
	if (isAdmin()) {
		document.getElementById('admin-area').classList.remove('d-none');
		loadOrders();
	} else {
		showAlert(message, 'This page is for admins only.', 'warning');
	}
}
