const app = document.querySelector('#app');
const dialog = document.querySelector('#dialog');
const notice = document.querySelector('#notice');

const statusNames = {NEW: 'Новое', CONFIRMED: 'Подтверждено', COMPLETED: 'Завершено', CANCELLED: 'Отменено'};
const categoryNames = {MEDICINE: 'Медицина', EDUCATION: 'Образование', CHILDREN: 'Дети', ANIMALS: 'Животные', ECOLOGY: 'Экология'};
const priorityNames = {LOW: 'Низкий', MEDIUM: 'Средний', HIGH: 'Высокий'};
const roleNames = {VIEWER: 'Наблюдатель', EDITOR: 'Редактор', ADMIN: 'Администратор'};
const operationNames = {ARCHIVE: 'Архивировать', RESTORE: 'Восстановить', SET_STATUS: 'Изменить статус',
    ADD_TAG: 'Добавить тег', REMOVE_TAG: 'Удалить тег'};
const sections = {
    donations: ['Пожертвования', 'heart', 'Реестр поступлений и их статусы'],
    analytics: ['Аналитика', 'chart', 'Сводные показатели фонда по всем пожертвованиям'],
    donors: ['Доноры', 'people', 'Справочник жертвователей фонда'],
    users: ['Пользователи', 'lock', 'Учетные записи и уровни доступа'],
    audit: ['Журнал аудита', 'list', 'Входы в систему и изменения данных']
};
const paths = {
    heart: '<path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0l-1 1-1-1a5.5 5.5 0 0 0-7.8 7.8l1 1L12 21l7.8-7.6 1-1a5.5 5.5 0 0 0 0-7.8Z"/>',
    chart: '<path d="M3 3v18h18M8 16v-4m5 4V8m5 8V5"/>',
    people: '<circle cx="9" cy="8" r="3"/><path d="M3 20v-2a4 4 0 0 1 4-4h4a4 4 0 0 1 4 4v2m3-6a4 4 0 0 1 3 4v2M16 5a3 3 0 0 1 0 6"/>',
    lock: '<rect x="5" y="10" width="14" height="11" rx="2"/><path d="M8 10V7a4 4 0 0 1 8 0v3m-4 4v3"/>',
    list: '<path d="M8 6h13M8 12h13M8 18h13M3 6h1m-1 6h1m-1 6h1"/>',
    plus: '<path d="M12 5v14M5 12h14"/>',
    search: '<circle cx="10.5" cy="10.5" r="6.5"/><path d="m16 16 4 4"/>',
    down: '<path d="M12 3v12m-5-5 5 5 5-5M4 16v4h16v-4"/>',
    up: '<path d="M12 16V4m-5 5 5-5 5 5M4 16v4h16v-4"/>',
    box: '<path d="M4 8h16v12H4zM3 4h18v4H3zm7 8h4"/>',
    check: '<path d="m5 12 4 4L19 6"/>',
    close: '<path d="m6 6 12 12M18 6 6 18"/>',
    exit: '<path d="M10 4H4v16h6m0-8h11m-4-4 4 4-4 4"/>'
};

const state = {
    tokens: null, refreshing: null, route: 'donations', epoch: 0,
    filters: {archive: 'ACTIVE', sort: 'createdAt,desc', size: '20'},
    advanced: false, donationPage: 0, userPage: 0, auditPage: 0,
    auditFilters: {sort: 'occurredAt,desc'}, selected: new Set(), donations: [],
    donors: [], users: [], detail: null, notes: [], csvId: null
};
const rubles = new Intl.NumberFormat('ru-RU', {style: 'currency', currency: 'RUB',
    minimumFractionDigits: 2, maximumFractionDigits: 2});
const numbers = new Intl.NumberFormat('ru-RU');
const dates = new Intl.DateTimeFormat('ru-RU', {dateStyle: 'short', timeStyle: 'short'});
const showDate = value => value ? dates.format(new Date(/Z|[+-]\d\d:\d\d$/.test(value) ? value : value + 'Z')) : '—';
const escapeHtml = value => String(value ?? '').replace(/[&<>"']/g, c => ({'&': '&amp;', '<': '&lt;',
    '>': '&gt;', '"': '&quot;', "'": '&#39;'}[c]));
const icon = name => `<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.65"
    stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${paths[name] || ''}</svg>`;
const button = (label, action, style = '', symbol = '', id = '') =>
    `<button type="button" class="button ${style}" data-action="${action}" data-id="${escapeHtml(id)}">${symbol ? icon(symbol) : ''}${escapeHtml(label)}</button>`;
const brand = () => '<div class="brand"><img src="/favicon.svg" alt="">Благофонд</div>';
const pill = (value, labels = {}, style = value) => `<span class="pill ${escapeHtml(style)}">${escapeHtml(labels[value] ?? value)}</span>`;
const field = (name, content, width = '') => `<label class="field ${width}"><span>${escapeHtml(name)}</span>${content}</label>`;
const check = (name, label, value) => `<label class="check"><input type="checkbox" name="${name}" ${value ? 'checked' : ''}>${escapeHtml(label)}</label>`;
const input = (name, value, attributes = '') => `<input name="${name}" value="${escapeHtml(value)}" ${attributes}>`;
const select = (name, choices, value, attributes = '') => `<select name="${name}" ${attributes}>${Object.entries(choices).map(([key, label]) =>
    `<option value="${escapeHtml(key)}" ${String(value) === key ? 'selected' : ''}>${escapeHtml(label)}</option>`).join('')}</select>`;
const any = (choices) => ({'': 'Все', ...choices});
const user = () => state.tokens?.user;
const isAdmin = () => user()?.roles.includes('ADMIN');
const canEdit = () => isAdmin() || user()?.roles.includes('EDITOR');
const dateField = (label, value) => `<div><dt>${label}</dt><dd>${escapeHtml(showDate(value))}</dd></div>`;
const query = values => new URLSearchParams(Object.entries(values).filter(([, value]) => value !== '' && value != null));
const dataFrom = form => Object.fromEntries(new FormData(form));
const displayError = err => err?.message || 'Не удалось выполнить запрос';
const localError = message => new Error(message);
const errorHtml = err => `<p class="error-box" role="alert">${escapeHtml(displayError(err))}</p>`;
let noticeTimer;

class RequestError extends Error {
    constructor(response, payload) {
        const fields = Object.entries(payload?.fields || {}).map(([key, value]) => `${key} — ${value}`);
        super([payload?.message || `Ошибка HTTP ${response.status}`, ...fields].join('. '));
        this.status = response.status;
        this.correlationId = payload?.correlationId;
    }
}

async function request(path, {method = 'GET', body, publicRequest = false, raw = false} = {}, retry = true) {
    const headers = new Headers();
    const access = state.tokens?.accessToken;
    if (!publicRequest && access) headers.set('Authorization', 'Bearer ' + access);
    if (body !== undefined && !(body instanceof FormData)) {
        headers.set('Content-Type', 'application/json');
        body = JSON.stringify(body);
    }
    const response = await fetch('/api' + path, {method, headers, body, cache: 'no-store'});
    if (response.status === 401 && !publicRequest && retry && state.tokens?.refreshToken) {
        if (access === state.tokens.accessToken) await refresh();
        const restoredBody = typeof body === 'string' ? JSON.parse(body) : body;
        return request(path, {method, body: restoredBody, raw}, false);
    }
    if (!response.ok) {
        const payload = await response.json().catch(() => null);
        throw new RequestError(response, payload);
    }
    if (raw) return response;
    return response.status === 204 ? null : response.json();
}

async function refresh() {
    if (!state.refreshing) {
        const original = state.tokens;
        state.refreshing = request('/auth/refresh', {method: 'POST', body: {
            refreshToken: original.refreshToken
        }, publicRequest: true}).then(tokens => {
            if (state.tokens === original) state.tokens = tokens;
        }).catch(err => {
            if (state.tokens === original && err.status === 401) clearSession();
            throw err;
        }).finally(() => { state.refreshing = null; });
    }
    return state.refreshing;
}

function clearSession() {
    state.tokens = null;
    state.selected.clear();
    state.detail = null;
    state.notes = [];
    state.csvId = null;
    state.donors = [];
    state.users = [];
    state.donations = [];
    if (dialog.open) dialog.close();
    render();
}

function report(message) {
    notice.textContent = message;
    notice.hidden = false;
    clearTimeout(noticeTimer);
    noticeTimer = setTimeout(() => { notice.hidden = true; }, 4600);
}

function submit(id, handler) {
    const form = document.getElementById(id);
    form.addEventListener('submit', async event => {
        event.preventDefault();
        const buttons = [...form.querySelectorAll('button[type=submit]')].filter(button => !button.disabled);
        const error = form.querySelector('.form-error');
        if (error) error.hidden = true;
        buttons.forEach(button => { button.disabled = true; });
        try {
            await handler(form);
        } catch (err) {
            if (!form.isConnected || !error) {
                report(displayError(err));
            } else {
                error.textContent = displayError(err);
                if (err.correlationId) error.title = 'ID запроса ' + err.correlationId;
                error.hidden = false;
            }
        } finally {
            buttons.forEach(button => { button.disabled = false; });
        }
    });
}

const formError = '<p class="form-error" role="alert" hidden></p>';
const save = (label = 'Сохранить') => `<button type="submit" class="button primary">${label}</button>`;
const form = (id, body, label = 'Сохранить') =>
    `<form id="${id}" class="stack">${body}${formError}<div class="actions">${save(label)}${button('Отмена', 'close')}</div></form>`;
const closeDialog = () => { if (dialog.open) dialog.close(); };
function modal(title, content) {
    dialog.innerHTML = `<header class="dialog-head"><h2 id="dialog-title">${escapeHtml(title)}</h2>${button('Закрыть', 'close', 'small', 'close')}</header>
        <div class="dialog-body">${content}</div>`;
    if (!dialog.open) dialog.showModal();
    dialog.scrollTop = 0;
}

function loginScreen() {
    app.innerHTML = `<div class="auth"><div class="auth-mark">${brand()}<div><h1>Благотворительный фонд</h1>
        <p class="auth-line">Пожертвования, доноры и отчетность</p></div></div>
        <div class="auth-screen"><form id="login" class="auth-form stack">
        <h2>Вход в кабинет</h2>
        ${field('Электронная почта', input('email', '', 'type="email" autocomplete="username" maxlength="100" required autofocus'))}
        ${field('Пароль', input('password', '', 'type="password" autocomplete="current-password" maxlength="72" required'))}
        ${formError}${save('Войти')}</form></div></div>`;
    submit('login', async element => {
        state.tokens = await request('/auth/login', {method: 'POST', body: dataFrom(element), publicRequest: true});
        render();
    });
}

function passwordFields() {
    return `<p class="muted">От 12 символов, с заглавной и строчной буквами и цифрой.</p>
        ${field('Текущий пароль', input('currentPassword', '', 'type="password" autocomplete="current-password" maxlength="72" required'))}
        ${field('Новый пароль', input('newPassword', '', 'type="password" autocomplete="new-password" minlength="12" maxlength="72" required'))}
        ${field('Повторите новый пароль', input('confirmation', '', 'type="password" autocomplete="new-password" maxlength="72" required'))}`;
}
async function changePassword(element) {
    const {confirmation, ...body} = dataFrom(element);
    if (confirmation !== body.newPassword) throw localError('Пароли не совпадают');
    state.tokens = await request('/auth/password', {method: 'POST', body});
    closeDialog();
    report('Пароль изменен');
    render();
}

function temporaryScreen() {
    app.innerHTML = `<div class="auth"><div class="auth-mark">${brand()}<h1>Благотворительный фонд</h1></div>
        <div class="auth-screen"><form id="temporary" class="auth-form stack"><h2>Смените временный пароль</h2>
            ${passwordFields()}${formError}
            <div class="actions">${save('Сохранить пароль')}${button('Выйти', 'logout')}</div>
        </form></div></div>`;
    submit('temporary', changePassword);
}

function permittedSections() {
    return Object.entries(sections).filter(([id]) => isAdmin() || !['users', 'audit'].includes(id));
}

function render() {
    const epoch = ++state.epoch;
    if (!user()) return loginScreen();
    if (user().mustChangePassword) return temporaryScreen();
    const requested = location.hash.slice(1);
    const menu = permittedSections();
    state.route = menu.some(([id]) => id === requested) ? requested : 'donations';
    const [title, , subtitle] = sections[state.route];
    const letters = user().name.trim().split(/\s+/).slice(0, 2).map(word => word[0]).join('').toUpperCase();
    app.innerHTML = `<div class="shell"><aside class="sidebar">${brand()}<nav class="nav" aria-label="Разделы">${menu.map(([id, [label, glyph]]) =>
        `<a href="#${id}" ${id === state.route ? 'aria-current="page"' : ''}>${icon(glyph)}${label}</a>`).join('')}</nav>
        <div class="sidebar-foot"><nav class="nav" aria-label="Документация"><a href="/swagger-ui.html" target="_blank" rel="noopener">${icon('list')}Swagger API</a></nav>
        <div class="account"><div class="avatar">${escapeHtml(letters)}</div><div><strong>${escapeHtml(user().name)}</strong>
        <small>${user().roles.map(role => roleNames[role]).join(', ')}</small></div></div></div></aside>
        <div class="workspace"><header class="topbar"><div class="crumb">Кабинет <span aria-hidden="true">/</span><strong>${title}</strong></div>
        <div class="actions">${button('Пароль', 'password', '', 'lock')}${button('Выйти', 'logout', '', 'exit')}</div></header>
        <main><div class="page-head"><div><h1>${title}</h1><p class="muted">${subtitle}</p></div><div id="page-actions" class="actions"></div></div>
        <div id="main-content" aria-live="polite"><p class="loading">Загрузка…</p></div></main></div></div>`;
    views[state.route](epoch).catch(err => {
        if (epoch === state.epoch) document.querySelector('#main-content').innerHTML = errorHtml(err);
    });
}

function setView(epoch, content, actions = '') {
    if (epoch !== state.epoch) return false;
    document.querySelector('#main-content').innerHTML = content;
    document.querySelector('#page-actions').innerHTML = actions;
    return true;
}

const metrics = summary => `<div class="grid-metrics">${[
    ['Всего пожертвований', numbers.format(summary.total), 'heart'],
    ['Активные записи', numbers.format(summary.active), 'check'],
    ['В архиве', numbers.format(summary.archived), 'box'],
    ['Средняя сумма', rubles.format(summary.averageAmount), 'chart']
].map(([name, value, glyph]) => `<article class="metric"><div class="metric-top">${name}${icon(glyph)}</div><strong>${value}</strong></article>`).join('')}</div>`;

const pager = (result, route) => {
    const count = result.totalElements;
    const start = count === 0 ? 0 : result.page * result.size + 1;
    const end = Math.min((result.page + 1) * result.size, count);
    return `<div class="pagination"><span>${start}–${end} из ${count}</span><div class="actions">
    <button type="button" class="button small" data-action="page" data-id="${route}:${result.page - 1}" ${result.page === 0 ? 'disabled' : ''}>Назад</button>
    <button type="button" class="button small" data-action="page" data-id="${route}:${result.page + 1}" ${result.page + 1 >= result.totalPages ? 'disabled' : ''}>Далее</button></div></div>`;
};
const table = (columns, rows, empty = 'Записей пока нет') => `<div class="table-wrap"><table><thead><tr>${columns.map(column =>
    `<th scope="col">${column}</th>`).join('')}</tr></thead><tbody>${rows || `<tr><td colspan="${columns.length}" class="empty">${empty}</td></tr>`}</tbody></table></div>`;
const cells = (...items) => `<tr>${items.map(item => `<td>${item}</td>`).join('')}</tr>`;
const tags = values => `<div class="tags">${values.map(value => pill(value, {}, 'tag')).join('')}</div>`;
const linkButton = (label, action, id) => `<button type="button" class="text-button" data-action="${action}" data-id="${escapeHtml(id)}">${escapeHtml(label)}</button>`;

function donationFilters() {
    const f = state.filters;
    const donors = Object.fromEntries(state.donors.map(item => [item.id, item.fullName]));
    return `<form id="filters" class="filters">
        <div class="filter-row"><div class="search">${icon('search')}${input('q', f.q, 'aria-label="Поиск по коду, назначению или донору" placeholder="Код, назначение или донор" maxlength="150"')}</div>
            ${select('archive', {ACTIVE: 'Активные', ARCHIVED: 'Архив', ALL: 'Все записи'}, f.archive, 'aria-label="Состояние архива"')}
            ${select('sort', {'createdAt,desc': 'Сначала новые', 'createdAt,asc': 'Сначала старые', 'amount,desc': 'Сумма ↓', 'amount,asc': 'Сумма ↑',
                'code,asc': 'По коду', 'purpose,asc': 'По назначению', 'status,asc': 'По статусу'}, f.sort, 'aria-label="Сортировка"')}
            ${save('Найти')}${button('Сбросить', 'reset-filters')}</div>
        <details ${state.advanced ? 'open' : ''}><summary>Дополнительные фильтры</summary><div class="advanced">
            ${field('Донор', select('donorId', any(donors), f.donorId))}
            ${field('Категория', select('category', any(categoryNames), f.category))}
            ${field('Статус', select('status', any(statusNames), f.status))}
            ${field('Регулярность', select('recurring', any({true: 'Регулярные', false: 'Разовые'}), f.recurring))}
            ${field('Приоритет', select('priority', any(priorityNames), f.priority))}
            ${field('Тег', input('tag', f.tag, 'maxlength="32"'))}
            ${field('Сравнить сумму', select('amountOp', {EQ: 'Равно', GT: 'Больше', GTE: 'Больше или равно', LT: 'Меньше', LTE: 'Меньше или равно'}, f.amountOp))}
            ${field('Сумма, ₽', input('amount', f.amount, 'type="number" min="0" max="1000000" step="0.01"'))}
            ${field('Строк на странице', select('size', {10: '10', 20: '20', 50: '50', 100: '100'}, f.size))}
        </div></details>${formError}</form>`;
}

function donationRow(item) {
    const columns = [
        `${linkButton(item.purpose, 'detail', item.id)}<span class="cell-sub"><span class="code">${escapeHtml(item.code)}</span> · ${categoryNames[item.category]}</span>
            ${item.tags.length ? tags(item.tags) : ''}`,
        `${escapeHtml(item.donorName)}`,
        `<strong class="nowrap">${rubles.format(item.amount)}</strong>${item.recurring ? '<span class="cell-sub">Регулярное</span>' : ''}`,
        `${pill(item.status, statusNames)}${item.archived ? '<span class="cell-sub">В архиве</span>' : ''}`,
        pill(item.priority, priorityNames),
        `<span class="nowrap">${escapeHtml(showDate(item.createdAt))}</span>`
    ];
    if (canEdit()) columns.unshift(`<input type="checkbox" data-pick="${item.id}" aria-label="Выбрать ${escapeHtml(item.code)}"
        ${state.selected.has(item.id) ? 'checked' : ''}>`);
    return cells(...columns);
}

const donationQuery = () => {
    const {size, ...filters} = state.filters;
    if (!filters.amount) delete filters.amountOp;
    return filters;
};

async function donationsView(epoch) {
    const [summary, donors, result] = await Promise.all([
        request('/analytics/summary'), request('/donors'),
        request('/donations?' + query({...donationQuery(), page: state.donationPage, size: state.filters.size}))
    ]);
    if (epoch !== state.epoch) return;
    if (result.page > 0 && result.content.length === 0 && state.donationPage >= result.totalPages) {
        state.donationPage = Math.max(0, result.totalPages - 1);
        return render();
    }
    state.donors = donors;
    state.donations = result.content;
    const columns = ['Пожертвование', 'Донор', 'Сумма', 'Статус', 'Приоритет', 'Создано'];
    if (canEdit()) columns.unshift('<input type="checkbox" id="pick-page" aria-label="Выбрать записи на странице">');
    const actions = button('Экспорт CSV', 'export', '', 'down') + (canEdit()
        ? button('Импорт CSV', 'import', '', 'up') + button('Пожертвование', 'new-donation', 'primary', 'plus') : '');
    setView(epoch, `${metrics(summary)}<section class="panel">
        <div class="panel-head"><h2>Реестр пожертвований</h2><small>${numbers.format(result.totalElements)} найдено</small></div>
        ${donationFilters()}<div id="bulkbar" class="bulk" hidden></div>
        ${table(columns, result.content.map(donationRow).join(''), 'По выбранным фильтрам ничего не найдено')}
        ${pager(result, 'donation')}</section>`, actions);
    updateBulkBar();
    submit('filters', async element => {
        const filters = dataFrom(element);
        state.advanced = element.querySelector('details').open;
        state.filters = filters;
        state.donationPage = 0;
        state.selected.clear();
        render();
    });
}

function updateBulkBar() {
    const bar = document.getElementById('bulkbar');
    if (!bar) return;
    const total = state.selected.size;
    bar.hidden = total === 0;
    if (total) {
        bar.innerHTML = `<strong>Выбрано ${total}</strong>${button('Снять выбор', 'clear-selection', 'small')}
            ${button('Массовое действие', 'bulk', 'small primary')}`;
    }
    const page = document.getElementById('pick-page');
    if (page) {
        const count = state.donations.filter(item => state.selected.has(item.id)).length;
        page.checked = count > 0 && count === state.donations.length;
        page.indeterminate = count > 0 && count < state.donations.length;
        page.disabled = state.donations.length === 0;
    }
}

async function showDetail(id) {
    const epoch = state.epoch;
    const [item, notes] = await Promise.all([
        request('/donations/' + id), request('/donations/' + id + '/notes')
    ]);
    if (epoch !== state.epoch) return;
    state.detail = item;
    state.notes = notes;
    const actions = canEdit() ? `<div class="actions">
        ${!item.archived && item.status !== 'COMPLETED' ? button('Редактировать', 'edit-donation', 'primary') : ''}
        ${button(item.archived ? 'Восстановить' : 'В архив', item.archived ? 'restore' : 'archive')}
        ${item.archived && isAdmin() ? button('Удалить окончательно', 'delete-donation', 'danger') : ''}
    </div>` : '';
    modal(item.purpose, `<div class="stack"><dl class="facts">
        <div><dt>Код</dt><dd class="code">${escapeHtml(item.code)}</dd></div>
        <div><dt>Донор</dt><dd>${escapeHtml(item.donorName)}</dd></div>
        <div><dt>Сумма</dt><dd>${rubles.format(item.amount)}</dd></div>
        <div><dt>Статус</dt><dd>${pill(item.status, statusNames)} ${item.archived ? pill('В архиве', {}, 'archive') : ''}</dd></div>
        <div><dt>Категория</dt><dd>${categoryNames[item.category]}</dd></div>
        <div><dt>Приоритет</dt><dd>${pill(item.priority, priorityNames)}</dd></div>
        <div><dt>Регулярность</dt><dd>${item.recurring ? 'Регулярное' : 'Разовое'}</dd></div>
        <div><dt>Версия</dt><dd>${item.version}</dd></div>
        ${dateField('Создано', item.createdAt)}${dateField('Изменено', item.updatedAt)}
        <div><dt>Теги</dt><dd>${item.tags.length ? tags(item.tags) : '—'}</dd></div>
    </dl>${actions}</div>
    <div class="stack danger-zone"><div class="panel-head"><h3>Заметки</h3>
        ${canEdit() ? button('Добавить заметку', 'new-note', 'small', 'plus') : ''}</div>
        ${notes.length ? notes.map(note => `<article class="note">
            <div class="note-meta"><strong>${escapeHtml(note.author)}</strong><small>${escapeHtml(showDate(note.createdAt))}</small>
            ${note.pinned ? pill('Закреплена') : ''}</div><p>${escapeHtml(note.body)}</p>
            ${canEdit() && (isAdmin() || note.authorId === user().id) ? `<div class="actions">
              ${button('Изменить', 'edit-note', 'small', '', note.id)}
              ${button('Удалить', 'delete-note', 'small danger', '', note.id)}</div>` : ''}</article>`).join('')
              : '<p class="muted">Заметок пока нет</p>'}
    </div>`);
}

function donationForm(item) {
    const donors = Object.fromEntries(state.donors.filter(candidate => candidate.active || candidate.id === item?.donorId)
        .map(candidate => [candidate.id, candidate.fullName]));
    if (!Object.keys(donors).length) throw localError('Для создания пожертвования нужен активный донор');
    const statuses = item ? {NEW: ['NEW', 'CONFIRMED', 'CANCELLED'], CONFIRMED: ['CONFIRMED', 'COMPLETED', 'CANCELLED'],
        CANCELLED: ['CANCELLED']}[item.status] : ['NEW'];
    const code = item?.code ?? 'DON-' + crypto.randomUUID().slice(0, 8).toUpperCase();
    modal(item ? 'Редактирование пожертвования' : 'Новое пожертвование', form('donation-form', `<div class="form-grid">
        ${field('Код', input('code', code, item ? 'readonly' : 'maxlength="40" pattern="[A-Za-z0-9][A-Za-z0-9_.\\-]{0,39}" required'))}
        ${field('Донор', select('donorId', donors, item?.donorId, 'required'))}
        ${field('Назначение', input('purpose', item?.purpose, 'minlength="3" maxlength="150" required'), 'full')}
        ${field('Категория', select('category', categoryNames, item?.category))}
        ${field('Статус', select('status', Object.fromEntries(statuses.map(status => [status, statusNames[status]])), item?.status))}
        ${field('Сумма, ₽', input('amount', item?.amount, 'type="number" min="0.01" max="1000000" step="0.01" required'))}
        ${field('Теги через запятую', input('tags', item?.tags.join(', '), 'maxlength="700" placeholder="сбор, ежемесячно"'))}
        ${check('recurring', 'Регулярное пожертвование', item?.recurring)}</div>`));
    submit('donation-form', async element => {
        const raw = dataFrom(element);
        const data = {donorId: Number(raw.donorId), purpose: raw.purpose, category: raw.category, status: raw.status,
            amount: raw.amount, recurring: Boolean(raw.recurring), tags: raw.tags.split(',').map(tag => tag.trim()).filter(Boolean)};
        const saved = await request('/donations' + (item ? '/' + item.id : ''), {
            method: item ? 'PUT' : 'POST', body: item ? {version: item.version, data} : {code: raw.code, data}
        });
        closeDialog();
        render();
        report(item ? 'Пожертвование изменено' : 'Пожертвование создано');
        await showDetail(saved.id);
    });
}

function noteForm(note) {
    const donationId = state.detail.id;
    modal(note ? 'Редактирование заметки' : 'Новая заметка', form('note-form', `
        ${field('Текст заметки', `<textarea name="body" maxlength="2000" required>${escapeHtml(note?.body)}</textarea>`)}
        ${check('pinned', 'Закрепить заметку', note?.pinned)}`));
    submit('note-form', async element => {
        const raw = dataFrom(element);
        await request('/donations/' + donationId + '/notes' + (note ? '/' + note.id : ''),
            {method: note ? 'PUT' : 'POST', body: {body: raw.body, pinned: Boolean(raw.pinned)}});
        await showDetail(donationId);
        report('Заметка сохранена');
    });
}

function confirmAction(title, body, label, callback) {
    modal(title, form('confirm-form', `<p>${escapeHtml(body)}</p>`, label));
    submit('confirm-form', callback);
}

function bulkForm() {
    modal('Массовая операция', form('bulk-form', `<p class="muted">Выбрано записей · ${state.selected.size}</p>
        ${field('Операция', select('operation', operationNames, 'ARCHIVE'))}
        <div id="bulk-status" hidden>${field('Новый статус', select('status', statusNames, 'CONFIRMED'))}</div>
        <div id="bulk-tag" hidden>${field('Тег', input('tag', '', 'maxlength="32"'))}</div>`, 'Применить'));
    const element = document.getElementById('bulk-form');
    element.operation.addEventListener('change', () => {
        document.getElementById('bulk-status').hidden = element.operation.value !== 'SET_STATUS';
        document.getElementById('bulk-tag').hidden = !['ADD_TAG', 'REMOVE_TAG'].includes(element.operation.value);
    });
    submit('bulk-form', async formElement => {
        const raw = dataFrom(formElement);
        const result = await request('/donations/bulk', {method: 'POST', body: {ids: [...state.selected], operation: raw.operation,
            status: raw.operation === 'SET_STATUS' ? raw.status : null,
            tag: /_TAG$/.test(raw.operation) ? raw.tag.trim() : null}});
        state.selected.clear();
        render();
        modal('Результат операции', `<div class="stack"><p>Успешно · ${result.succeeded.length} · Ошибки · ${result.errors.length}</p>
            ${result.errors.length ? `<ul>${result.errors.map(error => `<li><span class="code">${escapeHtml(error.id)}</span> — ${escapeHtml(error.message)}</li>`).join('')}</ul>` : ''}
            <div>${button('Готово', 'close', 'primary')}</div></div>`);
    });
}

function csvForm() {
    state.csvId = null;
    modal('Импорт пожертвований', `<div class="stack">
        <p class="muted">CSV в UTF-8, до 1 000 строк. В колонке tags разделяйте теги символом |.</p>
        <p class="code">code,donorId,purpose,category,status,amount,recurring,tags</p>
        <form id="csv-form" class="stack">
        ${field('Режим импорта', select('mode', {INSERT_ONLY: 'Только новые записи', UPSERT: 'Добавить и обновить по коду'}, 'INSERT_ONLY'))}
        ${field('Файл CSV', '<input type="file" name="file" accept=".csv,text/csv" required>')}
        ${formError}<div>${save('Проверить CSV')}</div></form><div id="csv-result"></div></div>`);
    const csvElement = document.getElementById('csv-form');
    csvElement.addEventListener('change', () => {
        state.csvId = null;
        document.getElementById('csv-result').replaceChildren();
    });
    submit('csv-form', async element => {
        const data = new FormData(element);
        const mode = data.get('mode');
        const file = data.get('file');
        data.delete('mode');
        const current = document.getElementById('csv-result');
        current.replaceChildren();
        state.csvId = null;
        const result = await request('/donations/import/preview?mode=' + mode, {method: 'POST', body: data});
        if (!element.isConnected || element.mode.value !== mode || element.file.files[0] !== file) return;
        state.csvId = result.previewId;
        current.innerHTML = `<div class="stack"><p>Корректных строк · ${result.validRows} · Ошибок · ${result.invalidRows}</p>
            ${result.errors.length ? `<ul>${result.errors.map(error => `<li>Строка ${error.row} — ${escapeHtml(error.message)}</li>`).join('')}</ul>` : ''}
            ${result.previewId ? `<div>${button('Применить импорт', 'apply-csv', 'primary')}</div>` : ''}</div>`;
    });
}

const bars = (title, values, total, wide = '') => `<section class="panel ${wide}"><h2>${title}</h2><div class="bars">
    ${values.length ? values.map(([label, count]) => `<div class="bar-row"><span>${escapeHtml(label)}</span>
        <progress value="${count}" max="${Math.max(total, 1)}" aria-label="${escapeHtml(label)}"></progress><strong>${numbers.format(count)}</strong></div>`).join('') : '<p class="muted">Данных нет</p>'}
    </div></section>`;

async function analyticsView(epoch) {
    const result = await request('/analytics/summary');
    const by = (labels, values) => Object.entries(labels).map(([key, label]) => [label, values[key] || 0]);
    setView(epoch, `${metrics(result)}<div class="chart-grid">
        ${bars('По статусу', by(statusNames, result.byStatus), result.total)}
        ${bars('По приоритету', by(priorityNames, result.byPriority), result.total)}
        ${bars('По регулярности', [['Регулярные', result.recurring], ['Разовые', result.total - result.recurring]], result.total)}
        ${bars('По донору', result.byDonor.map(donor => [donor.name, donor.count]), result.total, 'wide')}
    </div>`);
}

async function donorsView(epoch) {
    const donors = await request('/donors');
    if (epoch !== state.epoch) return;
    state.donors = donors;
    const columns = ['Донор', 'Город', 'Телефон', 'Состояние'];
    if (isAdmin()) columns.push('Действия');
    const rows = donors.map(item => {
        const values = [`<strong>${escapeHtml(item.fullName)}</strong><span class="cell-sub">${escapeHtml(item.email)}</span>`,
            escapeHtml(item.city), escapeHtml(item.phone),
            item.active ? pill('Активен') : pill('Отключен', {}, 'archive')];
        if (isAdmin()) values.push(button('Изменить', 'edit-donor', 'small', '', item.id));
        return cells(...values);
    });
    setView(epoch, `<section class="panel">${table(columns, rows.join(''))}</section>`,
        isAdmin() ? button('Донор', 'new-donor', 'primary', 'plus') : '');
}

function donorForm(item) {
    modal(item ? 'Редактирование донора' : 'Новый донор', form('donor-form', `<div class="form-grid">
        ${field('ФИО', input('fullName', item?.fullName, 'minlength="3" maxlength="100" required'), 'full')}
        ${field('Электронная почта', input('email', item?.email, 'type="email" maxlength="100" required'))}
        ${field('Телефон', input('phone', item?.phone, 'type="tel" maxlength="20" required'))}
        ${field('Город', input('city', item?.city, 'maxlength="50" required'))}
        ${check('active', 'Активный донор', item?.active ?? true)}
        </div>`));
    submit('donor-form', async element => {
        const data = dataFrom(element);
        await request('/donors' + (item ? '/' + item.id : ''), {method: item ? 'PUT' : 'POST',
            body: {...data, active: Boolean(data.active)}});
        closeDialog();
        report('Донор сохранен');
        render();
    });
}

async function usersView(epoch) {
    const result = await request('/admin/users?' + query({page: state.userPage}));
    if (epoch !== state.epoch) return;
    state.users = result.content;
    const rows = result.content.map(item => cells(
        `<strong>${escapeHtml(item.name)}</strong><span class="cell-sub">${escapeHtml(item.email)}</span>`,
        `<div class="tags">${item.roles.map(role => pill(role, roleNames)).join('')}</div>`,
        item.active ? pill('Активен') : pill('Отключен', {}, 'archive'),
        item.mustChangePassword ? 'Требуется смена' : 'Задан',
        `<div class="actions">${button('Изменить', 'edit-user', 'small', '', item.id)}
        ${button('Сбросить пароль', 'reset-password', 'small', '', item.id)}</div>`
    ));
    setView(epoch, `<section class="panel">${table(['Пользователь', 'Роли', 'Состояние', 'Пароль', 'Действия'], rows.join(''))}
        ${pager(result, 'user')}</section>`, button('Пользователь', 'new-user', 'primary', 'plus'));
}

function userForm(item) {
    modal(item ? 'Редактирование пользователя' : 'Новый пользователь', form('user-form', `<div class="form-grid">
        ${field('Имя', input('name', item?.name, 'minlength="2" maxlength="100" required'))}
        ${field('Электронная почта', input('email', item?.email, 'type="email" maxlength="100" required'))}
        </div><div class="actions">${Object.entries(roleNames).map(([role, label]) => check(role, label,
            item ? item.roles.includes(role) : role === 'VIEWER')).join('')}</div>
        ${check('active', 'Активная учетная запись', item?.active ?? true)}`));
    submit('user-form', async element => {
        const data = dataFrom(element);
        const roles = Object.keys(roleNames).filter(role => data[role]);
        if (roles.length === 0) throw localError('Выберите хотя бы одну роль');
        const saved = await request('/admin/users' + (item ? '/' + item.id : ''), {method: item ? 'PUT' : 'POST',
            body: {email: data.email, name: data.name, active: Boolean(data.active), roles}});
        if (item?.id === user().id) state.tokens.user = saved;
        render();
        if (item) {
            closeDialog();
            report('Пользователь изменен');
        } else {
            showTemporary(saved);
        }
    });
}

function showTemporary(result) {
    modal('Временный пароль', `<div class="stack"><p>Передайте пароль пользователю ${escapeHtml(result.user.email)}. При входе система попросит его сменить.</p>
        <div class="copy-row">${input('temporary', result.temporaryPassword, 'id="temporary-value" readonly aria-label="Временный пароль"')}
        ${button('Копировать', 'copy-password')}</div></div>`);
}

async function auditView(epoch) {
    const result = await request('/admin/audit?' + query({...state.auditFilters, page: state.auditPage}));
    if (epoch !== state.epoch) return;
    const rows = result.content.map(item => cells(
        `<span class="nowrap">${escapeHtml(showDate(item.occurredAt))}</span>`,
        escapeHtml(item.actor), `<span class="code">${escapeHtml(item.eventType)}</span>`,
        `${escapeHtml(item.entityType)}${item.entityId ? `<span class="cell-sub code">${escapeHtml(item.entityId)}</span>` : ''}`,
        escapeHtml(item.details), `<span class="code">${escapeHtml(item.correlationId)}</span>`
    ));
    const af = state.auditFilters;
    setView(epoch, `<section class="panel"><form id="audit-form" class="filters"><div class="filter-row">
        <div class="search">${icon('search')}${input('q', af.q, 'aria-label="Поиск по пользователю или описанию" placeholder="Пользователь, событие или описание" maxlength="150"')}</div>
        ${input('eventType', af.eventType, 'aria-label="Точный тип события" placeholder="Например, LOGIN" maxlength="32"')}
        ${select('sort', {'occurredAt,desc': 'Сначала новые', 'occurredAt,asc': 'Сначала старые', 'actor,asc': 'По пользователю',
            'eventType,asc': 'По событию', 'entityType,asc': 'По типу записи'}, af.sort, 'aria-label="Сортировка"')}
        ${save('Найти')}</div>${formError}</form>
        ${table(['Время', 'Пользователь', 'Событие', 'Запись', 'Описание', 'ID запроса'], rows.join(''))}
        ${pager(result, 'audit')}</section>`);
    submit('audit-form', async element => {
        state.auditFilters = dataFrom(element);
        state.auditPage = 0;
        render();
    });
}

async function archive(archived) {
    const id = state.detail.id;
    await request('/donations/' + id + (archived ? '' : '/restore'), {method: archived ? 'DELETE' : 'POST'});
    state.selected.delete(id);
    closeDialog();
    report(archived ? 'Пожертвование перенесено в архив' : 'Пожертвование восстановлено');
    render();
}

async function downloadCsv() {
    const response = await request('/donations/export?' + query(donationQuery()), {raw: true});
    const url = URL.createObjectURL(await response.blob());
    const link = document.createElement('a');
    link.href = url;
    link.download = 'donations.csv';
    link.click();
    setTimeout(() => URL.revokeObjectURL(url), 5000);
}

function selectRecord(id, checked) {
    if (checked && state.selected.size >= 100 && !state.selected.has(id)) {
        return false;
    }
    if (checked) state.selected.add(id);
    else state.selected.delete(id);
    return true;
}

const views = {donations: donationsView, analytics: analyticsView, donors: donorsView, users: usersView, audit: auditView};

const actions = {
    close: closeDialog,
    async logout() {
        if (state.refreshing) await state.refreshing;
        if (!state.tokens) return;
        try {
            await request('/auth/logout', {method: 'POST', body: {refreshToken: state.tokens.refreshToken}}, false);
        } catch (err) {
            if (err.status !== 401) throw err;
            await refresh();
            await request('/auth/logout', {method: 'POST', body: {refreshToken: state.tokens.refreshToken}}, false);
        }
        clearSession();
    },
    password() {
        modal('Смена пароля', form('password-form', passwordFields(), 'Сменить пароль'));
        submit('password-form', changePassword);
    },
    page(id) {
        const [route, page] = id.split(':');
        state[route + 'Page'] = Number(page);
        render();
    },
    'reset-filters'() {
        state.filters = {archive: 'ACTIVE', sort: 'createdAt,desc', size: '20'};
        state.advanced = false;
        state.donationPage = 0;
        state.selected.clear();
        render();
    },
    'clear-selection'() {
        state.selected.clear();
        document.querySelectorAll('[data-pick]').forEach(box => { box.checked = false; });
        updateBulkBar();
    },
    detail: showDetail,
    'new-donation'() { donationForm(); },
    'edit-donation'() { donationForm(state.detail); },
    archive() { return archive(true); },
    restore() { return archive(false); },
    'delete-donation'() {
        const {id, code} = state.detail;
        confirmAction('Удалить пожертвование?', `Запись ${code} и ее заметки будут удалены без возможности восстановления.`,
            'Удалить окончательно', async () => {
                await request('/donations/' + id + '/permanent', {method: 'DELETE'});
                state.selected.delete(id);
                closeDialog();
                report('Пожертвование удалено');
                render();
            });
    },
    'new-note'() { noteForm(); },
    'edit-note'(id) { noteForm(state.notes.find(note => note.id === id)); },
    'delete-note'(id) {
        const donationId = state.detail.id;
        confirmAction('Удалить заметку?', 'Заметка будет удалена из истории пожертвования.', 'Удалить', async () => {
            await request('/donations/' + donationId + '/notes/' + id, {method: 'DELETE'});
            await showDetail(donationId);
            report('Заметка удалена');
        });
    },
    bulk: bulkForm,
    export: downloadCsv,
    import: csvForm,
    async 'apply-csv'() {
        const result = await request('/donations/import/apply', {method: 'POST', body: {previewId: state.csvId}});
        state.csvId = null;
        closeDialog();
        report(`Добавлено ${result.inserted}, обновлено ${result.updated}`);
        render();
    },
    'new-donor'() { donorForm(); },
    'edit-donor'(id) { donorForm(state.donors.find(item => item.id === Number(id))); },
    'new-user'() { userForm(); },
    'edit-user'(id) { userForm(state.users.find(item => item.id === id)); },
    'reset-password'(id) {
        const account = state.users.find(item => item.id === id);
        confirmAction('Сбросить пароль?', `Текущие сессии пользователя ${account.email} будут завершены.`,
            'Назначить временный пароль', async () => {
                const result = await request('/admin/users/' + id + '/reset-password', {method: 'POST'});
                if (id === user().id) clearSession();
                else render();
                showTemporary(result);
            });
    },
    async 'copy-password'() {
        const value = document.getElementById('temporary-value');
        await navigator.clipboard.writeText(value.value);
        value.select();
        report('Пароль скопирован');
    }
};

document.addEventListener('click', async event => {
    const target = event.target.closest('button[data-action]');
    if (!target) return;
    const action = actions[target.dataset.action];
    if (!action) return;
    target.disabled = true;
    dialog.querySelector('.action-error')?.remove();
    try {
        await action(target.dataset.id);
    } catch (err) {
        if (dialog.open) {
            const error = document.createElement('p');
            error.className = 'error-box action-error';
            error.setAttribute('role', 'alert');
            error.textContent = displayError(err);
            dialog.querySelector('.dialog-body').prepend(error);
        } else {
            report(displayError(err));
        }
    } finally {
        target.disabled = false;
    }
});

document.addEventListener('change', event => {
    const box = event.target;
    if (box.dataset.pick) {
        if (!selectRecord(box.dataset.pick, box.checked)) {
            box.checked = false;
            report('Для одной операции можно выбрать до 100 записей');
        }
        updateBulkBar();
    }
    if (box.id === 'pick-page') {
        let rejected = false;
        document.querySelectorAll('[data-pick]').forEach(item => {
            if (!selectRecord(item.dataset.pick, box.checked)) rejected = true;
            item.checked = state.selected.has(item.dataset.pick);
        });
        if (rejected) report('Для одной операции можно выбрать до 100 записей');
        updateBulkBar();
    }
});

dialog.addEventListener('close', () => {
    if (!dialog.open) dialog.replaceChildren();
});
window.addEventListener('hashchange', () => {
    closeDialog();
    render();
});
render();
