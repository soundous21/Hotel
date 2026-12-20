// The View: draws every page in the browser from the JSON the Java controllers send.

const state = { user: null, cfg: { hotelName: 'Hotel', currency: 'DA' } };
const $app = document.getElementById('app');
let adminFilter = { q: '', status: '' };

// ---------- small helpers ----------
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const money = n => Number(n).toLocaleString('en-US', { maximumFractionDigits: 0 }) + ' ' + state.cfg.currency;
const fdate = d => new Date(d + 'T00:00:00').toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' });
const label = s => { const t = String(s).toLowerCase().replace(/_/g, ' '); return t.charAt(0).toUpperCase() + t.slice(1); };
const badge = s => `<span class="badge b-${String(s).toLowerCase()}">${label(s)}</span>`;
const today = () => new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10);
const queryOf = () => new URLSearchParams(location.hash.split('?')[1] || '');

function toast(msg, bad) {
    const t = document.getElementById('toast');
    t.textContent = msg;
    t.className = 'show' + (bad ? ' bad' : '');
    clearTimeout(toast.timer);
    toast.timer = setTimeout(() => { t.className = ''; }, 3200);
}

/** Runs fn(formData) when a form is submitted and shows any error as a toast. */
function onSubmit(formId, fn) {
    document.getElementById(formId).onsubmit = async e => {
        e.preventDefault();
        try { await fn(Object.fromEntries(new FormData(e.target))); } catch (err) { toast(err.message, true); }
    };
}

function requireLogin() {
    if (!state.user) { location.hash = '#/login'; return false; }
    return true;
}

// ---------- navigation bar ----------
function renderNav() {
    const u = state.user;
    document.getElementById('nav').innerHTML = `
        <a class="brand" href="#/">${esc(state.cfg.hotelName)}</a>
        <a href="#/">Rooms</a><a href="#/menu">Menu</a>
        ${u ? '<a href="#/my/reservations">My reservations</a><a href="#/my/orders">My orders</a><a href="#/my/notifications">Notifications<span class="dot" id="bell"></span></a>' : ''}
        ${u && u.admin ? '<a href="#/admin">Admin</a>' : ''}
        ${u ? `<span class="who">${esc(u.fullName)}</span><a href="#" id="logout">Log out</a>`
            : '<a href="#/login">Log in</a><a class="btn btn-sm" href="#/register">Sign up</a>'}`;
    const logout = document.getElementById('logout');
    refreshBell();
    if (logout) {
        logout.onclick = async e => {
            e.preventDefault();
            await API.post('/api/logout');
            state.user = null;
            renderNav();
            location.hash = '#/';
            route();
        };
    }
}

// ---------- pages: public ----------
async function viewRooms() {
    const q = queryOf();
    const checkIn = q.get('checkIn') || '', checkOut = q.get('checkOut') || '';
    const rooms = await API.get('/api/rooms' + (checkIn && checkOut ? `?checkIn=${checkIn}&checkOut=${checkOut}` : ''));
    $app.innerHTML = `
        <section class="hero">
            <h1>${esc(state.cfg.hotelName)}</h1>
            <p>Find your room and book in a minute.</p>
            <form id="search" class="search">
                <label>Check-in<input type="date" name="checkIn" value="${checkIn}" min="${today()}" required></label>
                <label>Check-out<input type="date" name="checkOut" value="${checkOut}" min="${today()}" required></label>
                <button class="btn">Search rooms</button>
            </form>
        </section>
        <div class="grid">${rooms.map(roomCard).join('') || '<p class="muted">No room is free for these dates.</p>'}</div>`;
    onSubmit('search', d => { location.hash = `#/?checkIn=${d.checkIn}&checkOut=${d.checkOut}`; });
}

const roomCard = r => `
    <article class="card">
        <div class="room-img t-${r.type.toLowerCase()}">${label(r.type)}</div>
        <div class="pad">
            <h3>Room ${esc(r.number)}</h3>
            <p class="muted">${esc(r.description || '')}</p>
            <p class="meta">Up to ${r.capacity} guest(s)</p>
            <div class="row">
                <strong>${money(r.pricePerNight)} <small class="muted">/ night</small></strong>
                <a class="btn btn-sm" href="#/rooms/${r.id}">View &amp; book</a>
            </div>
        </div>
    </article>`;

async function viewRoom(id) {
    const room = await API.get('/api/rooms/' + id);
    $app.innerHTML = `
        <div class="two">
            <div class="card">
                <div class="room-img t-${room.type.toLowerCase()}" style="height:200px">${label(room.type)}</div>
                <div class="pad">
                    <h2>Room ${esc(room.number)}</h2>
                    <p>${esc(room.description || '')}</p>
                    <p class="meta">Up to ${room.capacity} guest(s)</p>
                    <strong>${money(room.pricePerNight)} <small class="muted">/ night</small></strong>
                    <p><button class="btn btn-sm btn-out" data-action="watchRoom" data-id="${room.id}">Notify me when this room is free</button></p>
                </div>
            </div>
            <div class="card pad">
                <h3>Book this room</h3>
                <form id="book" class="form">
                    <label>Check-in<input type="date" name="checkIn" min="${today()}" required></label>
                    <label>Check-out<input type="date" name="checkOut" min="${today()}" required></label>
                    <label>Guests<input type="number" name="guests" min="1" max="${room.capacity}" value="1" required></label>
                    <label>Special requests<textarea name="specialRequests" maxlength="500"></textarea></label>
                    <p id="total" class="muted"></p>
                    <button class="btn">${state.user ? 'Reserve' : 'Log in to reserve'}</button>
                </form>
            </div>
        </div>`;
    const form = document.getElementById('book');
    const showTotal = () => {
        const nights = Math.round((new Date(form.checkOut.value) - new Date(form.checkIn.value)) / 864e5);
        document.getElementById('total').textContent = nights > 0 ? `${nights} night(s) = ${money(nights * room.pricePerNight)}` : '';
    };
    form.checkIn.onchange = form.checkOut.onchange = showTotal;
    onSubmit('book', async d => {
        if (!requireLogin()) return;
        await API.post('/api/reservations', { ...d, roomId: room.id });
        toast('Reservation received. We will confirm it shortly.');
        location.hash = '#/my/reservations';
    });
}

async function viewMenu() {
    const menu = await API.get('/api/menu');
    const mine = state.user ? (await API.get('/api/my/reservations')).filter(r => r.orderable) : [];
    const wanted = queryOf().get('reservation');
    const groups = {};
    menu.forEach(m => (groups[m.category] = groups[m.category] || []).push(m));

    const dish = m => `
        <div class="dish ${m.available ? '' : 'off'}">
            <div><strong>${esc(m.name)}</strong><br><span class="muted">${esc(m.description || '')}</span></div>
            <div class="row"><strong>${money(m.price)}</strong>
                ${state.user && mine.length && m.available ? `<input type="number" min="0" max="20" value="0" data-price="${m.price}" data-id="${m.id}">` : (m.available ? '' : '<span class="muted">Unavailable</span>')}
            </div>
        </div>`;

    $app.innerHTML = `
        <h2>Room service menu</h2>
        ${!state.user ? '<p class="muted"><a href="#/login">Log in</a> to order.</p>'
            : (!mine.length ? '<p class="muted">You can order room service once you have checked in.</p>' : '')}
        <form id="order">
            <div class="card pad">
                ${Object.keys(groups).map(g => `<div class="menu-group"><h3>${label(g)}</h3>${groups[g].map(dish).join('')}</div>`).join('')}
            </div>
            ${state.user && mine.length ? `
            <div class="card pad form" style="margin-top:16px">
                <label>Deliver to reservation
                    <select name="reservationId">${mine.map(r => `<option value="${r.id}" ${String(r.id) === wanted ? 'selected' : ''}>#${r.id} · Room ${esc(r.room.number)} · ${fdate(r.checkIn)}</option>`).join('')}</select>
                </label>
                <label>Notes<textarea name="notes" maxlength="500"></textarea></label>
                <div class="row"><strong id="sum">Total: ${money(0)}</strong><button class="btn">Place order</button></div>
            </div>` : ''}
        </form>`;

    const form = document.getElementById('order');
    const qtyInputs = () => [...form.querySelectorAll('input[data-id]')];
    form.oninput = () => {
        const sum = document.getElementById('sum');
        if (sum) sum.textContent = 'Total: ' + money(qtyInputs().reduce((t, i) => t + Number(i.value || 0) * Number(i.dataset.price), 0));
    };
    form.onsubmit = async e => {
        e.preventDefault();
        try {
            const items = qtyInputs().filter(i => Number(i.value) > 0).map(i => `${i.dataset.id}:${i.value}`).join(',');
            if (!items) throw new Error('Choose at least one item.');
            await API.post('/api/orders', { reservationId: form.reservationId.value, notes: form.notes.value, items });
            toast('Order placed.');
            location.hash = '#/my/orders';
        } catch (err) { toast(err.message, true); }
    };
}

function viewLogin() {
    $app.innerHTML = `
        <div class="card pad narrow">
            <h2>Log in</h2>
            <form id="f" class="form">
                <label>Email<input name="email" type="email" required></label>
                <label>Password<input name="password" type="password" required></label>
                <button class="btn">Log in</button>
            </form>
            <p class="muted">No account? <a href="#/register">Sign up</a>.<br>Demo: guest@hotel.com / guest123 · admin@hotel.com / admin123</p>
        </div>`;
    onSubmit('f', async d => {
        await API.post('/api/login', d);
        await loadUser();
        location.hash = state.user.admin ? '#/admin' : '#/';
    });
}

function viewRegister() {
    $app.innerHTML = `
        <div class="card pad narrow">
            <h2>Create an account</h2>
            <form id="f" class="form">
                <label>Full name<input name="fullName" required></label>
                <label>Email<input name="email" type="email" required></label>
                <label>Phone<input name="phone"></label>
                <label>Password (6 characters minimum)<input name="password" type="password" minlength="6" required></label>
                <button class="btn">Sign up</button>
            </form>
        </div>`;
    onSubmit('f', async d => {
        await API.post('/api/register', d);
        await loadUser();
        location.hash = '#/';
    });
}

// ---------- pages: guest ----------
async function viewMyReservations() {
    if (!requireLogin()) return;
    const list = await API.get('/api/my/reservations');
    $app.innerHTML = '<h2>My reservations</h2>' + (list.length ? `
        <div class="card table-wrap"><table>
            <thead><tr><th>#</th><th>Room</th><th>Stay</th><th>Guests</th><th>Total</th><th>Status</th><th></th></tr></thead>
            <tbody>${list.map(r => `
                <tr>
                    <td>${r.id}</td>
                    <td>${esc(r.room.number)} <span class="muted">${label(r.room.type)}</span></td>
                    <td>${fdate(r.checkIn)} → ${fdate(r.checkOut)}<br><span class="muted">${r.nights} night(s)</span></td>
                    <td>${r.guests}</td>
                    <td>${money(r.totalPrice)}</td>
                    <td>${badge(r.status)}</td>
                    <td class="actions">
                        ${r.orderable ? `<a class="btn btn-sm" href="#/menu?reservation=${r.id}">Room service</a>` : ''}
                        ${r.cancellableByGuest ? `<button class="btn btn-sm btn-out" data-action="cancelReservation" data-id="${r.id}">Cancel</button>` : ''}
                    </td>
                </tr>`).join('')}
            </tbody></table></div>`
        : '<p class="muted">No reservation yet. <a href="#/">Find a room</a>.</p>');
}

async function viewMyOrders() {
    if (!requireLogin()) return;
    const list = await API.get('/api/my/orders');
    $app.innerHTML = '<h2>My orders</h2>' + (list.length ? list.map(o => `
        <div class="card pad" style="margin-bottom:14px">
            <div class="row"><strong>Order #${o.id} · Room ${esc(o.roomNumber)}</strong>${badge(o.status)}</div>
            <ul>${o.items.map(i => `<li>${i.quantity} × ${esc(i.name)} <span class="muted">${money(i.lineTotal)}</span></li>`).join('')}</ul>
            ${o.notes ? `<p class="muted">Note: ${esc(o.notes)}</p>` : ''}
            <div class="row"><strong>${money(o.totalPrice)}</strong>
                ${o.cancellableByGuest ? `<button class="btn btn-sm btn-out" data-action="cancelOrder" data-id="${o.id}">Cancel</button>` : ''}
            </div>
        </div>`).join('') : '<p class="muted">No order yet. <a href="#/menu">See the menu</a>.</p>');
}

async function refreshBell() {
    const bell = document.getElementById('bell');
    if (!bell || !state.user) return;
    try {
        const { count } = await API.get('/api/my/notifications/unread');
        bell.textContent = count;
        bell.style.display = count > 0 ? 'inline-block' : 'none';
    } catch (e) { /* the counter is optional, ignore errors */ }
}

async function viewMyNotifications() {
    if (!requireLogin()) return;
    const list = await API.get('/api/my/notifications');
    const unread = list.filter(n => !n.read).length;
    $app.innerHTML = '<div class="row"><h2>Notifications</h2>'
        + (unread ? '<button class="btn btn-sm btn-out" data-action="markRead">Mark all as read</button>' : '') + '</div>'
        + (list.length ? list.map(n => `
            <div class="card pad notif ${n.read ? '' : 'unread'}">
                <strong>${esc(n.message)}</strong>
                <div class="muted">${new Date(n.createdAt).toLocaleString('en-GB')}</div>
            </div>`).join('') : '<p class="muted">No notifications yet.</p>');
}

// ---------- pages: admin ----------
const adminTabs = [['dashboard', 'Dashboard'], ['reservations', 'Reservations'], ['orders', 'Orders'], ['rooms', 'Rooms'], ['menu', 'Menu']];

async function viewAdmin(tab = 'dashboard') {
    if (!requireLogin()) return;
    if (!state.user.admin) { $app.innerHTML = '<p class="error">Admins only.</p>'; return; }
    const views = { dashboard: adminDashboard, reservations: adminReservations, orders: adminOrders, rooms: adminRooms, menu: adminMenu };
    const content = await (views[tab] || adminDashboard)();
    $app.innerHTML = `<div class="tabs">${adminTabs.map(([key, name]) => `<a href="#/admin/${key}" class="${key === tab ? 'active' : ''}">${name}</a>`).join('')}</div>${content}`;
    if (tab === 'reservations') {
        onSubmit('filter', async d => { adminFilter = { q: d.q, status: d.status }; route(); });
    }
    if (tab === 'rooms') {
        onSubmit('newRoom', async d => { await API.post('/api/admin/rooms', d); toast('Room added.'); route(); });
    }
}

const statusSelect = (kind, id, current, transitions) => {
    const next = transitions[current] || [];
    return next.length
        ? `<select data-status="${kind}" data-id="${id}"><option value="">Move to…</option>${next.map(s => `<option value="${s}">${label(s)}</option>`).join('')}</select>`
        : '<span class="muted">Final</span>';
};

async function adminDashboard() {
    const s = await API.get('/api/admin/dashboard');
    const stat = (value, name) => `<div class="stat"><b>${value}</b><span>${name}</span></div>`;
    return `
        <div class="stats">
            ${stat(money(s.revenue), 'Revenue (not cancelled)')}
            ${stat(s.occupancy + '%', 'Occupancy now')}
            ${stat(s.inHouse + ' / ' + s.rooms, 'Guests in house / rooms')}
            ${stat(s.pending, 'Pending reservations')}
            ${stat(s.checkInsToday, 'Check-ins today')}
            ${stat(s.activeOrders, 'Active room-service orders')}
            ${stat(s.guests, 'Registered guests')}
        </div>
        <h3>Latest reservations</h3>
        <div class="card table-wrap"><table>
            <thead><tr><th>#</th><th>Guest</th><th>Room</th><th>Stay</th><th>Status</th></tr></thead>
            <tbody>${s.recent.map(r => `<tr><td>${r.id}</td><td>${esc(r.user.fullName)}</td><td>${esc(r.room.number)}</td>
                <td>${fdate(r.checkIn)} → ${fdate(r.checkOut)}</td><td>${badge(r.status)}</td></tr>`).join('')}</tbody>
        </table></div>`;
}

async function adminReservations() {
    const url = `/api/admin/reservations?q=${encodeURIComponent(adminFilter.q)}&status=${adminFilter.status}`;
    const { reservations, transitions } = await API.get(url);
    return `
        <form id="filter" class="filters">
            <input name="q" value="${esc(adminFilter.q)}" placeholder="Search guest name, email or room number...">
            <select name="status"><option value="">All statuses</option>
                ${Object.keys(transitions).map(s => `<option value="${s}" ${s === adminFilter.status ? 'selected' : ''}>${label(s)}</option>`).join('')}
            </select>
            <button class="btn btn-sm btn-dark">Search</button>
        </form>
        <div class="card table-wrap"><table>
            <thead><tr><th>#</th><th>Guest</th><th>Room</th><th>Stay</th><th>Total</th><th>Status</th><th>Change</th></tr></thead>
            <tbody>${reservations.map(r => `
                <tr>
                    <td>${r.id}</td>
                    <td><strong>${esc(r.user.fullName)}</strong><br><span class="muted">${esc(r.user.email)}</span>
                        ${r.specialRequests ? `<br><span class="muted">Request: ${esc(r.specialRequests)}</span>` : ''}</td>
                    <td>${esc(r.room.number)} <span class="muted">${label(r.room.type)}</span></td>
                    <td>${fdate(r.checkIn)} → ${fdate(r.checkOut)}<br><span class="muted">${r.nights} night(s), ${r.guests} guest(s)</span></td>
                    <td>${money(r.totalPrice)}</td>
                    <td>${badge(r.status)}</td>
                    <td>${statusSelect('reservations', r.id, r.status, transitions)}</td>
                </tr>`).join('') || '<tr><td colspan="7" class="muted">No reservations found.</td></tr>'}
            </tbody></table></div>`;
}

async function adminOrders() {
    const { orders, transitions } = await API.get('/api/admin/orders');
    return `
        <div class="card table-wrap"><table>
            <thead><tr><th>#</th><th>Guest / room</th><th>Items</th><th>Total</th><th>Status</th><th>Change</th></tr></thead>
            <tbody>${orders.map(o => `
                <tr>
                    <td>${o.id}</td>
                    <td>${esc(o.guestName)}<br><span class="muted">Room ${esc(o.roomNumber)}</span></td>
                    <td>${o.items.map(i => `${i.quantity} × ${esc(i.name)}`).join('<br>')}${o.notes ? `<br><span class="muted">Note: ${esc(o.notes)}</span>` : ''}</td>
                    <td>${money(o.totalPrice)}</td>
                    <td>${badge(o.status)}</td>
                    <td>${statusSelect('orders', o.id, o.status, transitions)}</td>
                </tr>`).join('') || '<tr><td colspan="6" class="muted">No orders yet.</td></tr>'}
            </tbody></table></div>`;
}

async function adminRooms() {
    const rooms = await API.get('/api/admin/rooms');
    return `
        <div class="card table-wrap"><table>
            <thead><tr><th>Room</th><th>Type</th><th>Price / night</th><th>Capacity</th><th>Status</th><th></th></tr></thead>
            <tbody>${rooms.map(r => `
                <tr>
                    <td>${esc(r.number)}</td><td>${label(r.type)}</td><td>${money(r.pricePerNight)}</td><td>${r.capacity}</td>
                    <td>${r.active ? '<span class="badge b-delivered">Open</span>' : '<span class="badge b-cancelled">Closed</span>'}</td>
                    <td><button class="btn btn-sm btn-out" data-action="toggleRoom" data-id="${r.id}">${r.active ? 'Close' : 'Open'}</button></td>
                </tr>`).join('')}
            </tbody></table></div>
        <div class="card pad" style="margin-top:20px">
            <h3>Add a room</h3>
            <form id="newRoom" class="form">
                <label>Number<input name="number" required></label>
                <label>Type<select name="type">${['SINGLE', 'DOUBLE', 'FAMILY', 'SUITE'].map(t => `<option value="${t}">${label(t)}</option>`).join('')}</select></label>
                <label>Price per night<input name="pricePerNight" type="number" min="1" required></label>
                <label>Capacity<input name="capacity" type="number" min="1" value="2" required></label>
                <label>Description<textarea name="description" maxlength="1000"></textarea></label>
                <button class="btn">Add room</button>
            </form>
        </div>`;
}

async function adminMenu() {
    const menu = await API.get('/api/menu');
    return `
        <div class="card table-wrap"><table>
            <thead><tr><th>Item</th><th>Category</th><th>Price</th><th>Status</th><th></th></tr></thead>
            <tbody>${menu.map(m => `
                <tr>
                    <td>${esc(m.name)}</td><td>${label(m.category)}</td><td>${money(m.price)}</td>
                    <td>${m.available ? '<span class="badge b-delivered">Available</span>' : '<span class="badge b-cancelled">Hidden</span>'}</td>
                    <td><button class="btn btn-sm btn-out" data-action="toggleMenu" data-id="${m.id}">${m.available ? 'Hide' : 'Show'}</button></td>
                </tr>`).join('')}
            </tbody></table></div>`;
}

// ---------- button and dropdown actions (one listener for the whole page) ----------
const actions = {
    cancelReservation: id => confirm('Cancel this reservation?') && API.post(`/api/my/reservations/${id}/cancel`),
    cancelOrder: id => confirm('Cancel this order?') && API.post(`/api/my/orders/${id}/cancel`),
    watchRoom: async id => { await API.post(`/api/rooms/${id}/watch`); toast('We will notify you when this room is free.'); },
    toggleRoom: id => API.post(`/api/admin/rooms/${id}/toggle`),
    toggleMenu: id => API.post(`/api/admin/menu/${id}/toggle`),
    markRead: () => API.post('/api/my/notifications/read')
};

$app.addEventListener('click', async e => {
    const button = e.target.closest('[data-action]');
    if (!button) return;
    try {
        const done = await actions[button.dataset.action](button.dataset.id);
        if (done) { toast('Done.'); route(); }
    } catch (err) { toast(err.message, true); }
});

$app.addEventListener('change', async e => {
    const select = e.target.closest('[data-status]');
    if (!select || !select.value) return;
    try {
        await API.post(`/api/admin/${select.dataset.status}/${select.dataset.id}/status`, { status: select.value });
        toast('Status updated.');
        route();
    } catch (err) { toast(err.message, true); select.value = ''; }
});

// ---------- routing: which page for which address ----------
const routes = [
    [/^#\/?$/, viewRooms],
    [/^#\/rooms\/(\d+)$/, viewRoom],
    [/^#\/menu$/, viewMenu],
    [/^#\/login$/, viewLogin],
    [/^#\/register$/, viewRegister],
    [/^#\/my\/reservations$/, viewMyReservations],
    [/^#\/my\/orders$/, viewMyOrders],
    [/^#\/my\/notifications$/, viewMyNotifications],
    [/^#\/admin(?:\/(\w+))?$/, viewAdmin]
];

async function route() {
    const hash = location.hash.split('?')[0] || '#/';
    for (const [pattern, view] of routes) {
        const match = hash.match(pattern);
        if (match) {
            try { await view(...match.slice(1)); }
            catch (err) { $app.innerHTML = `<div class="card pad"><p class="error">${esc(err.message)}</p></div>`; }
            refreshBell();
            return;
        }
    }
    $app.innerHTML = '<p>Page not found.</p>';
}

async function loadUser() {
    state.user = (await API.get('/api/me')).user;
    renderNav();
}

(async function start() {
    state.cfg = await API.get('/api/config');
    document.title = state.cfg.hotelName;
    await loadUser();
    window.addEventListener('hashchange', route);
    setInterval(refreshBell, 30000);   // the counter updates by itself every 30 seconds
    route();
})();
