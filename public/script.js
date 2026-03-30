const API_BASE = 'http://localhost:8080/api';
const DELETE_PASSWORD = '1234';
let apartments = [];
let requests = [];
let selectedApartmentId = null;
let selectedDeleteId = null;
let activeMatchesRequestId = null;

document.addEventListener('DOMContentLoaded', async () => {
    setupEventListeners();
    await refreshData();
});

function setupEventListeners() {
    document.getElementById('apartment-form').addEventListener('submit', handleAddApartment);
    document.getElementById('exchange-form').addEventListener('submit', handleExchangeSubmit);
    document.getElementById('delete-form').addEventListener('submit', handleDeleteSubmit);
    document.getElementById('apartment-search-button').addEventListener('click', renderApartments);
    document.getElementById('apartment-search-reset').addEventListener('click', resetApartmentFilters);
    document.getElementById('apartment-search').addEventListener('input', renderApartments);
    document.getElementById('apartment-rooms-filter').addEventListener('change', renderApartments);
    document.getElementById('apartment-floor-filter').addEventListener('input', renderApartments);
    document.getElementById('apartment-max-area-filter').addEventListener('input', renderApartments);

    bindModalClose('.close', closeModal);
    bindModalClose('.close-exchange', closeExchangeModal);
    bindModalClose('.close-delete', closeDeleteModal);
    bindModalClose('.close-matches', closeMatchesModal);

    window.addEventListener('click', (event) => {
        if (event.target === document.getElementById('apartment-modal')) closeModal();
        if (event.target === document.getElementById('exchange-modal')) closeExchangeModal();
        if (event.target === document.getElementById('delete-modal')) closeDeleteModal();
        if (event.target === document.getElementById('matches-modal')) closeMatchesModal();
    });

    document.querySelectorAll('a[href^="#"]').forEach((anchor) => {
        anchor.addEventListener('click', function (event) {
            event.preventDefault();
            const target = document.querySelector(this.getAttribute('href'));
            if (target) {
                target.scrollIntoView({ behavior: 'smooth' });
            }
        });
    });
}

function bindModalClose(selector, callback) {
    const element = document.querySelector(selector);
    if (element) {
        element.addEventListener('click', callback);
    }
}

async function refreshData() {
    await Promise.all([loadApartments(), loadRequests()]);
}

async function handleAddApartment(event) {
    event.preventDefault();

    const apartment = {
        rooms: parseInt(document.getElementById('rooms').value, 10),
        area: parseFloat(document.getElementById('area').value),
        floor: parseInt(document.getElementById('floor').value, 10),
        district: document.getElementById('district').value.trim(),
        description: document.getElementById('description').value.trim(),
        photos: []
    };

    try {
        const response = await fetch(`${API_BASE}/apartments`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(apartment)
        });

        const payload = await parseJson(response);
        if (!response.ok) {
            throw new Error(getApiError(payload, 'Помилка при додаванні квартири'));
        }

        document.getElementById('apartment-form').reset();
        await loadApartments();
        showMessage('Квартиру успішно додано до каталогу.', 'success');
    } catch (error) {
        console.error(error);
        showMessage(error.message, 'error');
    }
}

async function loadApartments() {
    try {
        const response = await fetch(`${API_BASE}/apartments`);
        const data = await parseJson(response);

        if (!response.ok) {
            throw new Error(getApiError(data, 'Помилка при завантаженні квартир'));
        }

        apartments = Array.isArray(data) ? data : [];
        renderApartments();
    } catch (error) {
        console.error(error);
        document.getElementById('apartments-list').innerHTML = '<div class="error-message">Помилка при завантаженні квартир</div>';
    }
}

function renderApartments() {
    const list = document.getElementById('apartments-list');
    const filteredApartments = getFilteredApartments();

    if (apartments.length === 0) {
        updateApartmentSearchSummary(0, 0);
        list.innerHTML = '<div class="loading">Наразі немає квартир. Будьте першим, хто додасть пропозицію.</div>';
        return;
    }

    updateApartmentSearchSummary(filteredApartments.length, apartments.length);

    if (filteredApartments.length === 0) {
        list.innerHTML = '<div class="loading">За вказаними параметрами квартири не знайдені.</div>';
        return;
    }

    list.innerHTML = filteredApartments.map((apartment) => `
        <div class="apartment-card">
            <div class="apartment-image">🏠</div>
            <div class="apartment-info">
                <h3>${escapeHtml(formatApartmentTitle(apartment))}</h3>
                <p style="color: #666; margin-bottom: 0.5rem;">${escapeHtml(apartment.district || 'Район не вказано')}</p>
                <div class="apartment-details">
                    <div class="detail-item">
                        <strong>ПОВЕРХ</strong>
                        ${apartment.floor}
                    </div>
                    <div class="detail-item">
                        <strong>ПЛОЩА</strong>
                        ${apartment.area} м²
                    </div>
                </div>
                ${apartment.description ? `<p style="font-size: 0.9rem; color: #666; margin: 1rem 0;">${escapeHtml(apartment.description)}</p>` : ''}
                <div class="apartment-actions">
                    <button class="btn-view" onclick="viewApartmentDetails(${apartment.id})">Переглянути</button>
                    <button class="btn-delete" onclick="showDeleteModal(${apartment.id}, '${escapeHtml(formatApartmentTitle(apartment))}')">Видалити</button>
                </div>
            </div>
        </div>
    `).join('');
}

function getFilteredApartments() {
    const query = document.getElementById('apartment-search').value.trim().toLowerCase();
    const roomsFilter = document.getElementById('apartment-rooms-filter').value;
    const maxFloorFilter = parseOptionalNumber(document.getElementById('apartment-floor-filter').value);
    const maxAreaFilter = parseOptionalNumber(document.getElementById('apartment-max-area-filter').value);

    return apartments.filter((apartment) => {
        const district = String(apartment.district || '').toLowerCase();
        const description = String(apartment.description || '').toLowerCase();
        const matchesQuery = !query || district.includes(query) || description.includes(query);

        const matchesRooms = !roomsFilter || (
            roomsFilter === '4'
                ? apartment.rooms >= 4
                : apartment.rooms === parseInt(roomsFilter, 10)
        );

        const matchesFloor = maxFloorFilter === null || apartment.floor <= maxFloorFilter;
        const matchesArea = maxAreaFilter === null || apartment.area <= maxAreaFilter;

        return matchesQuery && matchesRooms && matchesFloor && matchesArea;
    });
}

function resetApartmentFilters() {
    document.getElementById('apartment-search').value = '';
    document.getElementById('apartment-rooms-filter').value = '';
    document.getElementById('apartment-floor-filter').value = '';
    document.getElementById('apartment-max-area-filter').value = '';
    renderApartments();
}

function updateApartmentSearchSummary(filteredCount, totalCount) {
    const summary = document.getElementById('apartment-search-summary');
    if (!summary) return;

    if (totalCount === 0) {
        summary.textContent = 'Каталог поки порожній. Додайте першу квартиру, щоб скористатися пошуком.';
        return;
    }

    if (filteredCount === totalCount) {
        summary.textContent = `Показано всі квартири каталогу: ${totalCount}.`;
        return;
    }

    summary.textContent = `Знайдено ${filteredCount} з ${totalCount} квартир за поточними параметрами.`;
}

function viewApartmentDetails(id) {
    const apartment = apartments.find((item) => item.id === id);
    if (!apartment) return;

    const modalBody = document.getElementById('modal-body');
    modalBody.innerHTML = `
        <h2>${escapeHtml(apartment.rooms + ' кімнат у районі ' + (apartment.district || 'без району'))}</h2>
        <div style="height: 300px; background: linear-gradient(135deg, #667eea 0%, #764ba2 100%); border-radius: 10px; margin-bottom: 1.5rem; display: flex; align-items: center; justify-content: center; font-size: 5rem;">
            🏠
        </div>
        <div style="background: #f5f7fa; padding: 1.5rem; border-radius: 10px; margin-bottom: 1.5rem;">
            <h3 style="color: #667eea; margin-bottom: 1rem;">Характеристики</h3>
            <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 1rem;">
                <div>
                    <strong style="color: #667eea;">Кімнати:</strong>
                    <p>${apartment.rooms}</p>
                </div>
                <div>
                    <strong style="color: #667eea;">Площа:</strong>
                    <p>${apartment.area} м²</p>
                </div>
                <div>
                    <strong style="color: #667eea;">Поверх:</strong>
                    <p>${apartment.floor}</p>
                </div>
                <div>
                    <strong style="color: #667eea;">Район:</strong>
                    <p>${escapeHtml(apartment.district || 'Не вказано')}</p>
                </div>
            </div>
        </div>
        ${apartment.description ? `
            <div>
                <h3 style="color: #667eea; margin-bottom: 0.5rem;">Опис</h3>
                <p>${escapeHtml(apartment.description)}</p>
            </div>
        ` : ''}
        <div style="margin-top: 1.5rem;">
            <button class="btn-primary" style="width: 100%; padding: 1rem;" onclick="showExchangeModal(${apartment.id})">
                Запропонувати обмін
            </button>
        </div>
    `;

    showModal();
}

function showExchangeModal(apartmentId) {
    const apartment = apartments.find((item) => item.id === apartmentId);
    if (!apartment) return;

    selectedApartmentId = apartmentId;
    document.getElementById('selected-apt-info').textContent = formatApartmentDetails(apartment);
    document.getElementById('exchange-form').reset();
    closeModal();
    document.getElementById('exchange-modal').classList.add('show');
}

function closeExchangeModal() {
    document.getElementById('exchange-modal').classList.remove('show');
}

async function handleExchangeSubmit(event) {
    event.preventDefault();

    const desiredApartment = apartments.find((item) => item.id === selectedApartmentId);
    if (!desiredApartment) {
        showMessage('Не вдалося отримати вибрану квартиру для створення заявки.', 'error');
        return;
    }

    const exchangeRequest = {
        desired: {
            id: desiredApartment.id,
            rooms: desiredApartment.rooms,
            area: desiredApartment.area,
            floor: desiredApartment.floor,
            district: desiredApartment.district,
            description: desiredApartment.description || '',
            photos: desiredApartment.photos || []
        },
        available: {
            rooms: parseInt(document.getElementById('exchange-rooms').value, 10),
            area: parseFloat(document.getElementById('exchange-area').value),
            floor: parseInt(document.getElementById('exchange-floor').value, 10),
            district: document.getElementById('exchange-district').value.trim(),
            description: document.getElementById('exchange-description').value.trim(),
            photos: []
        }
    };

    try {
        const response = await fetch(`${API_BASE}/requests`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(exchangeRequest)
        });

        const payload = await parseJson(response);
        if (!response.ok) {
            throw new Error(getApiError(payload, 'Помилка при відправленні заявки'));
        }

        const createdRequest = payload.request || null;
        const matchesCount = createdRequest ? createdRequest.matchesCount || 0 : 0;

        closeExchangeModal();
        await loadRequests();

        if (matchesCount > 0 && createdRequest) {
            showMessage(`Заявку створено. Знайдено ${matchesCount} відповідн${matchesCount === 1 ? 'ість' : 'остей'}.`, 'success');
            await openMatchesModal(createdRequest.id);
        } else {
            showMessage('Заявку створено. Поки що відповідностей не знайдено.', 'info');
        }
    } catch (error) {
        console.error(error);
        showMessage(error.message, 'error');
    }
}

function showDeleteModal(apartmentId, apartmentInfo) {
    selectedDeleteId = apartmentId;
    document.getElementById('delete-apt-info').textContent = `Видалити квартиру: ${apartmentInfo}?`;
    document.getElementById('delete-modal').classList.add('show');
}

function closeDeleteModal() {
    document.getElementById('delete-modal').classList.remove('show');
    document.getElementById('delete-password').value = '';
    selectedDeleteId = null;
}

async function handleDeleteSubmit(event) {
    event.preventDefault();

    const password = document.getElementById('delete-password').value;
    if (password !== DELETE_PASSWORD) {
        showMessage('Невірний пароль для видалення.', 'error');
        return;
    }

    try {
        const response = await fetch(`${API_BASE}/apartments/${selectedDeleteId}`, {
            method: 'DELETE'
        });

        const payload = await parseJson(response);
        if (!response.ok) {
            throw new Error(getApiError(payload, 'Помилка при видаленні квартири'));
        }

        closeDeleteModal();
        await refreshData();
        showMessage('Квартиру видалено з каталогу.', 'success');
    } catch (error) {
        console.error(error);
        showMessage(error.message, 'error');
    }
}

async function loadRequests() {
    try {
        const response = await fetch(`${API_BASE}/requests`);
        const data = await parseJson(response);

        if (!response.ok) {
            throw new Error(getApiError(data, 'Помилка при завантаженні заявок'));
        }

        requests = Array.isArray(data) ? data : [];
        renderRequests();
    } catch (error) {
        console.error(error);
        document.getElementById('requests-list').innerHTML = '<div class="error-message">Помилка при завантаженні заявок</div>';
    }
}

function renderRequests() {
    const list = document.getElementById('requests-list');

    if (requests.length === 0) {
        list.innerHTML = '<div class="loading">Заявок поки немає. Створіть нову заявку з картки квартири.</div>';
        return;
    }

    list.innerHTML = requests.map((request) => requestCardMarkup(request)).join('');
}

function requestCardMarkup(request) {
    const matchesCount = request.matchesCount || 0;
    const matchBadgeClass = matchesCount > 0 ? 'match-badge match-badge--active' : 'match-badge';

    return `
        <div class="request-card">
            <div class="request-header">
                <h3>Заявка #${request.id}</h3>
                <span class="${matchBadgeClass}">Збігів: ${matchesCount}</span>
            </div>
            <div class="request-apartments">
                <div>
                    <h4>Бажана квартира</h4>
                    <div class="request-apartment-info">
                        <strong>${escapeHtml(formatApartmentTitle(request.desired))}</strong>
                        <div>Район: ${escapeHtml(request.desired.district || 'Не вказано')}</div>
                        <div>Поверх: ${request.desired.floor}</div>
                        <div>Площа: ${request.desired.area} м²</div>
                        ${request.desired.description ? `<div class="request-note">${escapeHtml(request.desired.description)}</div>` : ''}
                    </div>
                </div>
                <div>
                    <h4>Наявна квартира</h4>
                    <div class="request-apartment-info">
                        <strong>${escapeHtml(formatApartmentTitle(request.available))}</strong>
                        <div>Район: ${escapeHtml(request.available.district || 'Не вказано')}</div>
                        <div>Поверх: ${request.available.floor}</div>
                        <div>Площа: ${request.available.area} м²</div>
                        ${request.available.description ? `<div class="request-note">${escapeHtml(request.available.description)}</div>` : ''}
                    </div>
                </div>
            </div>
            <div class="request-meta">
                <span>Створено: ${formatDate(request.createdAt)}</span>
                <span>Пошук активний за 3 критеріями: кімнати, поверх, площа до 10%</span>
            </div>
            <div class="request-actions">
                <button class="btn-search" onclick="openMatchesModal(${request.id})">Пошук відповідностей</button>
                <button class="btn-accept" onclick="acceptExchange(${request.id})">Погодитись</button>
                <button class="btn-reject" onclick="rejectExchange(${request.id})">Відхилити</button>
            </div>
        </div>
    `;
}

async function openMatchesModal(requestId) {
    activeMatchesRequestId = requestId;
    document.getElementById('matches-summary').textContent = `Виконується пошук відповідностей для заявки #${requestId}...`;
    document.getElementById('matches-list').innerHTML = '<div class="loading">Шукаємо відповідності...</div>';
    document.getElementById('matches-modal').classList.add('show');

    try {
        const response = await fetch(`${API_BASE}/requests/${requestId}/matches`);
        const data = await parseJson(response);

        if (!response.ok) {
            throw new Error(getApiError(data, 'Помилка при пошуку відповідностей'));
        }

        renderMatches(requestId, Array.isArray(data) ? data : []);
    } catch (error) {
        console.error(error);
        document.getElementById('matches-summary').textContent = error.message;
        document.getElementById('matches-list').innerHTML = '<div class="error-message">Не вдалося завантажити результати пошуку.</div>';
    }
}

function renderMatches(requestId, matches) {
    const request = requests.find((item) => item.id === requestId);
    const summary = document.getElementById('matches-summary');
    const list = document.getElementById('matches-list');

    if (request) {
        summary.textContent = `Заявка #${requestId}: ${formatApartmentTitle(request.available)} -> ${formatApartmentTitle(request.desired)}. Знайдено збігів: ${matches.length}.`;
    } else {
        summary.textContent = `Знайдено збігів: ${matches.length}.`;
    }

    if (matches.length === 0) {
        list.innerHTML = '<div class="match-empty">Для цієї заявки поки немає відповідних варіантів обміну.</div>';
        return;
    }

    list.innerHTML = matches.map((match) => matchCardMarkup(match, requestId)).join('');
}

function matchCardMarkup(match, baseRequestId) {
    return `
        <div class="match-card">
            <div class="request-header">
                <h3>Знайдена заявка #${match.id}</h3>
                <span class="match-badge match-badge--active">Готова до обміну</span>
            </div>
            <div class="request-apartments">
                <div>
                    <h4>Бажана квартира</h4>
                    <div class="request-apartment-info">
                        <strong>${escapeHtml(formatApartmentTitle(match.desired))}</strong>
                        <div>Район: ${escapeHtml(match.desired.district || 'Не вказано')}</div>
                        <div>Поверх: ${match.desired.floor}</div>
                        <div>Площа: ${match.desired.area} м²</div>
                    </div>
                </div>
                <div>
                    <h4>Наявна квартира</h4>
                    <div class="request-apartment-info">
                        <strong>${escapeHtml(formatApartmentTitle(match.available))}</strong>
                        <div>Район: ${escapeHtml(match.available.district || 'Не вказано')}</div>
                        <div>Поверх: ${match.available.floor}</div>
                        <div>Площа: ${match.available.area} м²</div>
                    </div>
                </div>
            </div>
            <div class="request-actions">
                <button class="btn-search" onclick="acceptMatchedExchange(${baseRequestId}, ${match.id})">Завершити обмін цієї пари</button>
                <button class="btn-secondary" onclick="closeMatchesModal()">Закрити</button>
            </div>
        </div>
    `;
}

function closeMatchesModal() {
    document.getElementById('matches-modal').classList.remove('show');
    activeMatchesRequestId = null;
}

function showModal() {
    document.getElementById('apartment-modal').classList.add('show');
}

function closeModal() {
    document.getElementById('apartment-modal').classList.remove('show');
}

async function acceptMatchedExchange(requestId, matchedRequestId) {
    const confirmed = confirm(`Завершити обмін між заявками #${requestId} та #${matchedRequestId}?`);
    if (!confirmed) return;

    try {
        const response = await fetch(`${API_BASE}/requests/${requestId}/matches/${matchedRequestId}/complete`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({})
        });

        const payload = await parseJson(response);
        if (!response.ok) {
            throw new Error(getApiError(payload, 'Помилка при завершенні обміну'));
        }

        closeMatchesModal();
        await refreshData();
        showMessage('Пару заявок успішно погоджено, обмін завершено.', 'success');
    } catch (error) {
        console.error(error);
        showMessage(error.message, 'error');
    }
}

async function acceptExchange(requestId) {
    const request = requests.find((item) => item.id === requestId);
    if (!request) return;

    const confirmed = confirm(`Погодити заявку #${requestId} і завершити обмін для обраної квартири?`);
    if (!confirmed) return;

    try {
        if (request.desired && request.desired.id) {
            const apartmentResponse = await fetch(`${API_BASE}/apartments/${request.desired.id}`, {
                method: 'DELETE'
            });
            if (!apartmentResponse.ok) {
                const apartmentPayload = await parseJson(apartmentResponse);
                throw new Error(getApiError(apartmentPayload, 'Не вдалося вилучити квартиру з каталогу'));
            }
        }

        const requestResponse = await fetch(`${API_BASE}/requests/${requestId}`, {
            method: 'DELETE'
        });
        const payload = await parseJson(requestResponse);
        if (!requestResponse.ok) {
            throw new Error(getApiError(payload, 'Не вдалося оновити заявку'));
        }

        if (activeMatchesRequestId === requestId) {
            closeMatchesModal();
        }

        await refreshData();
        showMessage('Заявку погоджено та вилучено з картотеки.', 'success');
    } catch (error) {
        console.error(error);
        showMessage(error.message, 'error');
    }
}

function rejectExchange(requestId) {
    deleteExchangeRequest(requestId);
}

async function deleteExchangeRequest(requestId) {
    try {
        const response = await fetch(`${API_BASE}/requests/${requestId}`, {
            method: 'DELETE'
        });

        const payload = await parseJson(response);
        if (!response.ok) {
            throw new Error(getApiError(payload, 'Помилка при видаленні заявки'));
        }

        if (activeMatchesRequestId === requestId) {
            closeMatchesModal();
        }

        await loadRequests();
        showMessage('Заявку видалено з картотеки.', 'info');
    } catch (error) {
        console.error(error);
        showMessage(error.message, 'error');
    }
}

function showMessage(text, type) {
    const messageDiv = document.createElement('div');
    messageDiv.className = `${type}-message`;
    messageDiv.textContent = text;
    messageDiv.style.position = 'fixed';
    messageDiv.style.top = '20px';
    messageDiv.style.right = '20px';
    messageDiv.style.zIndex = '9999';
    messageDiv.style.maxWidth = '420px';
    messageDiv.style.animation = 'slideIn 0.3s ease';

    document.body.appendChild(messageDiv);
    setTimeout(() => messageDiv.remove(), 3500);
}

async function parseJson(response) {
    const text = await response.text();
    if (!text) {
        return {};
    }

    try {
        return JSON.parse(text);
    } catch (error) {
        return {};
    }
}

function getApiError(payload, fallback) {
    if (payload && typeof payload === 'object' && payload.error) {
        return payload.error;
    }
    return fallback;
}

function formatApartmentTitle(apartment) {
    return `${apartment.rooms} кім. • ${apartment.area} м²`;
}

function formatApartmentDetails(apartment) {
    return `${formatApartmentTitle(apartment)}, поверх ${apartment.floor}, ${apartment.district || 'район не вказано'}`;
}

function formatDate(timestamp) {
    if (!timestamp) {
        return 'дата відсутня';
    }
    return new Date(timestamp).toLocaleString('uk-UA');
}

function escapeHtml(value) {
    return String(value || '')
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;')
        .replaceAll("'", '&#39;');
}

function parseOptionalNumber(value) {
    if (!value || !String(value).trim()) {
        return null;
    }

    const parsed = Number(value);
    return Number.isFinite(parsed) ? parsed : null;
}
