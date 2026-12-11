import { request, post } from './api.js';

const byId = (id) => document.getElementById(id);
const dateFormat = new Intl.DateTimeFormat('en-GB', {
    day: '2-digit', month: 'short', year: 'numeric', timeZone: 'UTC',
});
const timeFormat = new Intl.DateTimeFormat('en-GB', {
    day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit', timeZone: 'UTC',
});
let rules;
let moneyFormat;
let historySequence = 0;
let recipientSequence = 0;
let quoteSequence = 0;
let quoteTimer;
let quoteRequest;
let creating = false;
let cancelling = false;
let cancelTarget;
let selectedReport = 'pending';
let reportSequence = 0;

function node(tag, className, text) {
    const element = document.createElement(tag);
    if (className) element.className = className;
    if (text !== undefined && text !== null) element.textContent = text;
    return element;
}

function money(value) {
    return value === null || value === undefined ? '—' : moneyFormat.format(value);
}

function transferId(id) {
    return `TRF-${String(id).padStart(4, '0')}`;
}

function message(error) {
    if (error.name === 'TimeoutError' || error instanceof TypeError) {
        return 'The service could not be reached. Check the connection and try again.';
    }
    return error.message;
}

function notify(text, isError = false) {
    byId('notice-text').textContent = text;
    byId('notice').classList.toggle('error', isError);
    byId('notice').setAttribute('role', isError ? 'alert' : 'status');
    byId('notice').hidden = false;
}

function setFormError(text = '', invalidAmount = false) {
    byId('form-message').textContent = text;
    byId('form-message').hidden = !text;
    byId('amount').setAttribute('aria-invalid', text && invalidAmount ? 'true' : 'false');
}

function setOptions(select, items, emptyLabel) {
    select.replaceChildren();
    if (!items.length) select.append(new Option(emptyLabel, ''));
    for (const item of items) select.append(new Option(item.name, item.id));
    select.disabled = !items.length;
}

function updateCreateButton() {
    byId('create-transfer').disabled = creating || !rules || !byId('form-customer').value
        || !byId('form-recipient').value || !byId('amount').value;
    byId('create-label').textContent = creating ? 'Creating…' : 'Create transfer';
}

function paintQuote(quote = null) {
    byId('quote-amount').textContent = money(quote?.amount);
    byId('quote-fee').textContent = money(quote?.fee);
    byId('quote-total').textContent = money(quote?.total);
}

function queueQuote() {
    clearTimeout(quoteTimer);
    quoteRequest?.abort();
    const sequence = ++quoteSequence;
    paintQuote();
    setFormError();
    updateCreateButton();
    const amount = byId('amount').value;
    if (!amount) return;
    quoteTimer = setTimeout(async () => {
        quoteRequest = new AbortController();
        try {
            const quote = await post('/transfers/quote', { amount }, { signal: quoteRequest.signal });
            if (sequence === quoteSequence) paintQuote(quote);
        } catch (error) {
            if (sequence === quoteSequence && error.name !== 'AbortError') {
                setFormError(message(error), error.status === 400);
            }
        }
    }, 250);
}

async function loadFormRecipients() {
    const sequence = ++recipientSequence;
    byId('form-recipient').disabled = true;
    byId('form-recipient').replaceChildren(new Option('Loading recipients…', ''));
    updateCreateButton();
    const customerId = byId('form-customer').value;
    if (!customerId) {
        byId('form-recipient').replaceChildren(new Option('No customer selected', ''));
        return;
    }
    try {
        const recipients = await request(`/customers/${encodeURIComponent(customerId)}/recipients`);
        if (sequence !== recipientSequence) return;
        setOptions(byId('form-recipient'), recipients, 'No saved recipients');
    } catch (error) {
        if (sequence !== recipientSequence) return;
        byId('form-recipient').replaceChildren(new Option('Recipients unavailable', ''));
        setFormError(message(error));
    }
    updateCreateButton();
}

function tableMessage(body, columns, text, isError = false) {
    const row = node('tr');
    const cell = node('td', `empty-state${isError ? ' error-state' : ''}`, text);
    cell.colSpan = columns;
    row.append(cell);
    body.replaceChildren(row);
}

function openCancellation(transfer) {
    cancelTarget = transfer;
    byId('cancel-description').textContent = `Cancel ${transferId(transfer.id)} for ${money(transfer.amount)}? This transfer will no longer be pending.`;
    byId('cancel-error').hidden = true;
    byId('cancel-dialog').showModal();
}

function renderTransfers(transfers, recipients) {
    const names = new Map(recipients.map((recipient) => [recipient.id, recipient.name]));
    const body = byId('transfer-rows');
    body.replaceChildren();
    for (const transfer of transfers) {
        const row = node('tr');
        const identity = node('td');
        identity.append(node('span', 'transfer-id', transferId(transfer.id)),
            node('span', 'transfer-date', dateFormat.format(new Date(transfer.createdAt))));
        const statusCell = node('td');
        statusCell.append(node('span', `badge ${transfer.status.toLowerCase()}`, transfer.status));
        const action = node('td', 'action');
        if (transfer.cancellable) {
            const button = node('button', 'cancel-action', 'Cancel');
            button.setAttribute('aria-label', `Cancel ${transferId(transfer.id)}`);
            button.addEventListener('click', () => openCancellation(transfer));
            action.append(button);
        } else {
            action.textContent = '—';
        }
        row.append(identity, node('td', '', names.get(transfer.recipientId) ?? `Recipient ${transfer.recipientId}`),
            node('td', 'money', money(transfer.amount)), node('td', 'money', money(transfer.fee)), statusCell, action);
        body.append(row);
    }
    if (!transfers.length) tableMessage(body, 6, 'No transfers match this selection.');
    byId('transfer-count').textContent = `${transfers.length} ${transfers.length === 1 ? 'transfer' : 'transfers'}`;
}

async function loadHistory() {
    const sequence = ++historySequence;
    const customerId = byId('history-customer').value;
    if (!customerId) {
        tableMessage(byId('transfer-rows'), 6, 'No customers available.');
        byId('transfer-count').textContent = '';
        byId('history-region').setAttribute('aria-busy', 'false');
        return;
    }
    byId('history-region').setAttribute('aria-busy', 'true');
    tableMessage(byId('transfer-rows'), 6, 'Loading transfers…');
    byId('transfer-count').textContent = '';
    const filter = byId('status-filter').value;
    const base = `/customers/${encodeURIComponent(customerId)}`;
    try {
        const [transfers, recipients] = await Promise.all([
            request(`${base}/transfers${filter ? `?status=${encodeURIComponent(filter)}` : ''}`),
            request(`${base}/recipients`),
        ]);
        if (sequence === historySequence) renderTransfers(transfers, recipients);
    } catch (error) {
        if (sequence === historySequence) tableMessage(byId('transfer-rows'), 6, message(error), true);
    } finally {
        if (sequence === historySequence) byId('history-region').setAttribute('aria-busy', 'false');
    }
}

async function createTransfer(event) {
    event.preventDefault();
    if (creating) return;
    const payload = {
        customerId: Number(byId('form-customer').value),
        recipientId: Number(byId('form-recipient').value),
        amount: byId('amount').value,
    };
    clearTimeout(quoteTimer);
    quoteRequest?.abort();
    ++quoteSequence;
    creating = true;
    for (const id of ['form-customer', 'form-recipient', 'amount']) byId(id).disabled = true;
    updateCreateButton();
    setFormError();
    try {
        const transfer = await post('/transfers', payload);
        paintQuote(transfer);
        byId('history-customer').value = String(transfer.customerId);
        byId('status-filter').value = '';
        notify(`${transferId(transfer.id)} created · ${transfer.status} · Total ${money(transfer.total)}.`);
        await loadHistory();
    } catch (error) {
        setFormError(message(error));
    } finally {
        creating = false;
        byId('form-customer').disabled = false;
        byId('form-recipient').disabled = !byId('form-recipient').value;
        byId('amount').disabled = false;
        updateCreateButton();
    }
}

async function cancelTransfer() {
    if (!cancelTarget || cancelling) return;
    cancelling = true;
    byId('confirm-cancel').disabled = true;
    byId('keep-transfer').disabled = true;
    try {
        const transfer = await request(`/transfers/${cancelTarget.id}/cancel`, { method: 'PATCH' });
        notify(`${transferId(transfer.id)} · ${transfer.status}.`);
        byId('cancel-dialog').close();
        await loadHistory();
    } catch (error) {
        if (error.status === 409 || error.status === 404) {
            byId('cancel-dialog').close();
            notify(message(error), true);
        } else {
            byId('cancel-error').textContent = message(error);
            byId('cancel-error').hidden = false;
        }
        await loadHistory();
    } finally {
        cancelling = false;
        byId('confirm-cancel').disabled = false;
        byId('keep-transfer').disabled = false;
    }
}

async function checkHealth() {
    try {
        const health = await request('/health');
        const online = health.status === 'ok';
        byId('health').className = `health ${online ? 'online' : 'offline'}`;
        byId('health-label').textContent = online ? 'System online' : 'System unavailable';
    } catch {
        byId('health').className = 'health offline';
        byId('health-label').textContent = 'System unavailable';
    }
}

async function loadReport() {
    const sequence = ++reportSequence;
    byId('report-region').setAttribute('aria-busy', 'true');
    byId('report-title').textContent = 'Loading report…';
    byId('report-description').textContent = '';
    byId('report-count').textContent = '';
    byId('report-updated').textContent = '';
    byId('report-head').replaceChildren();
    tableMessage(byId('report-rows'), 1, 'Loading report…');
    try {
        const report = await request(`/reports/${selectedReport}`);
        if (sequence !== reportSequence) return;
        byId('report-title').textContent = report.title;
        byId('report-caption').textContent = report.title;
        byId('report-description').textContent = report.description;
        const headings = node('tr');
        for (const column of report.columns) {
            const heading = node('th', column.type === 'money' ? 'money' : '', column.label);
            heading.scope = 'col';
            headings.append(heading);
        }
        byId('report-head').replaceChildren(headings);
        byId('report-rows').replaceChildren();
        for (const result of report.rows) {
            const row = node('tr');
            for (const column of report.columns) {
                const value = result[column.key];
                let text = value;
                if (column.type === 'money') text = money(value);
                if (column.type === 'datetime') text = timeFormat.format(new Date(value));
                if (column.type === 'transfer') text = transferId(value);
                row.append(node('td', column.type === 'money' ? 'money' : '', text));
            }
            byId('report-rows').append(row);
        }
        if (!report.rows.length) tableMessage(byId('report-rows'), report.columns.length, 'No records match this report.');
        byId('report-count').textContent = `${report.rows.length} ${report.rows.length === 1 ? 'result' : 'results'}`;
        byId('report-updated').textContent = `Updated ${timeFormat.format(new Date(report.generatedAt))} UTC`;
    } catch (error) {
        if (sequence !== reportSequence) return;
        byId('report-title').textContent = 'Report unavailable';
        tableMessage(byId('report-rows'), 1, message(error), true);
    } finally {
        if (sequence === reportSequence) byId('report-region').setAttribute('aria-busy', 'false');
    }
}

function showView(view) {
    const reports = view === 'reports';
    byId('transfers-view').hidden = reports;
    byId('reports-view').hidden = !reports;
    byId('page-title').textContent = reports ? 'Reports' : 'Transfers';
    byId('page-subtitle').textContent = reports ? 'A clear view of your transfer data.'
        : `Create and manage ${rules?.currency ?? ''} transfers.`;
    for (const name of ['transfers', 'reports']) {
        const active = name === view;
        byId(`${name}-nav`).classList.toggle('active', active);
        if (active) byId(`${name}-nav`).setAttribute('aria-current', 'page');
        else byId(`${name}-nav`).removeAttribute('aria-current');
    }
    byId('notice').hidden = true;
    if (reports && rules) loadReport();
}

async function start() {
    byId('startup-error').hidden = true;
    byId('retry-startup').disabled = true;
    checkHealth();
    try {
        const [options, customers] = await Promise.all([request('/workspace/options'), request('/customers')]);
        rules = options;
        byId('reports-nav').disabled = false;
        moneyFormat = new Intl.NumberFormat('en-US', {
            style: 'currency', currency: rules.currency, minimumFractionDigits: 2, maximumFractionDigits: 2,
        });
        byId('workspace-currency').textContent = rules.currency;
        byId('amount-currency').textContent = rules.currency;
        byId('amounts-currency').textContent = `Amounts in ${rules.currency}`;
        byId('page-subtitle').textContent = `Create and manage ${rules.currency} transfers.`;
        byId('amount-help').textContent = `${rules.currency} ${rules.minimumAmount.toFixed(2)}–${rules.maximumAmount.toLocaleString('en-US', {minimumFractionDigits: 2})}`;
        byId('fee-description').textContent = rules.feeDescription;
        byId('created-note').textContent = `Created as ${rules.initialStatus}`;
        byId('amount').min = rules.minimumAmount;
        byId('amount').max = rules.maximumAmount;
        byId('amount').step = rules.amountStep;
        byId('amount').disabled = !customers.length;
        byId('status-filter').replaceChildren(new Option('All statuses', ''));
        for (const status of rules.statuses) byId('status-filter').append(new Option(status, status));
        byId('status-filter').disabled = false;
        setOptions(byId('history-customer'), customers, 'No customers available');
        setOptions(byId('form-customer'), customers, 'No customers available');
        await Promise.all([loadHistory(), loadFormRecipients()]);
        updateCreateButton();
    } catch (error) {
        byId('startup-message').textContent = message(error);
        byId('startup-error').hidden = false;
        tableMessage(byId('transfer-rows'), 6, 'Workspace data is unavailable. Retry the connection.', true);
    } finally {
        byId('retry-startup').disabled = false;
    }
}

function selectCustomer(value) {
    byId('history-customer').value = value;
    byId('form-customer').value = value;
    setFormError();
    loadHistory();
    loadFormRecipients();
}

byId('history-customer').addEventListener('change', (event) => selectCustomer(event.target.value));
byId('status-filter').addEventListener('change', loadHistory);
byId('form-customer').addEventListener('change', (event) => selectCustomer(event.target.value));
byId('form-recipient').addEventListener('change', updateCreateButton);
byId('amount').addEventListener('input', queueQuote);
byId('transfer-form').addEventListener('submit', createTransfer);
byId('confirm-cancel').addEventListener('click', cancelTransfer);
byId('keep-transfer').addEventListener('click', () => byId('cancel-dialog').close());
byId('cancel-dialog').addEventListener('cancel', (event) => { if (cancelling) event.preventDefault(); });
byId('dismiss-notice').addEventListener('click', () => { byId('notice').hidden = true; });
byId('refresh-transfers').addEventListener('click', loadHistory);
byId('health').addEventListener('click', checkHealth);
byId('retry-startup').addEventListener('click', start);
byId('transfers-nav').addEventListener('click', () => showView('transfers'));
byId('reports-nav').addEventListener('click', () => showView('reports'));
byId('refresh-report').addEventListener('click', loadReport);
for (const button of document.querySelectorAll('[data-report]')) {
    button.addEventListener('click', () => {
        selectedReport = button.dataset.report;
        for (const tab of document.querySelectorAll('[data-report]')) {
            const selected = tab === button;
            tab.classList.toggle('active', selected);
            tab.setAttribute('aria-pressed', String(selected));
        }
        loadReport();
    });
}
start();
setInterval(checkHealth, 15000);
