(function () {
    'use strict';

    const ctx = (document.body.getAttribute('data-ctx') || '').replace(/\/$/, '');

    // ===== Tìm kiếm cơ sở & sân / phòng =====
    const searchInput = document.getElementById('venueSearchInput');
    const venueCards = document.querySelectorAll('.venue-card');
    const emptySearchState = document.getElementById('emptySearchState');
    const resetSearchBtn = document.getElementById('resetSearchBtn');

    function filterVenues() {
        if (!searchInput || venueCards.length === 0) return;
        const keyword = searchInput.value.trim().toLowerCase();
        let visibleCount = 0;

        venueCards.forEach(function (card) {
            const venueText = (card.getAttribute('data-search') || '').toLowerCase();
            let resourceText = '';
            card.querySelectorAll('.resource-item').forEach(function (item) {
                resourceText += ' ' + (item.getAttribute('data-resource-name') || '').toLowerCase();
            });

            const matched = !keyword || (venueText + resourceText).indexOf(keyword) !== -1;
            card.classList.toggle('hidden', !matched);
            if (matched) visibleCount++;
        });

        if (emptySearchState) {
            emptySearchState.classList.toggle('hidden', visibleCount > 0);
        }
    }

    if (searchInput) {
        searchInput.addEventListener('input', filterVenues);
    }
    if (resetSearchBtn) {
        resetSearchBtn.addEventListener('click', function () {
            searchInput.value = '';
            filterVenues();
            searchInput.focus();
        });
    }

    // ===== Helpers hiển thị thông báo & lỗi =====
    const ALERT_STYLES = {
        success: 'mb-4 rounded-lg border border-emerald-200 bg-emerald-50 px-3.5 py-2.5 text-sm font-medium text-emerald-700',
        error: 'mb-4 rounded-lg border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm font-medium text-red-700'
    };

    const PAGE_ALERT_STYLES = {
        success: 'mb-6 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-700',
        error: 'mb-6 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm font-medium text-red-700'
    };

    function showAlert(el, type, message, isPageAlert) {
        if (!el) return;
        const styles = isPageAlert ? PAGE_ALERT_STYLES : ALERT_STYLES;
        el.className = styles[type] || styles.error;
        el.textContent = message;
    }

    function hideAlert(el) {
        if (!el) return;
        el.classList.add('hidden');
        el.textContent = '';
    }

    function extractErrorMessage(data, fallback) {
        if (data && data.errors && typeof data.errors === 'object') {
            const values = Object.values(data.errors).filter(Boolean);
            if (values.length > 0) return values.join(' | ');
        }
        if (data && data.message) return data.message;
        return fallback;
    }

    async function apiJson(url, options) {
        const res = await fetch(ctx + url, Object.assign({
            credentials: 'same-origin'
        }, options));
        const data = await res.json().catch(function () { return {}; });
        if (!res.ok) {
            throw new Error(extractErrorMessage(data, 'Thao tác thất bại (HTTP ' + res.status + ').'));
        }
        return data;
    }

    // ===== Quản lý modal =====
    const venueModal = document.getElementById('venueModal');
    const resourceModal = document.getElementById('resourceModal');
    const manageAlertBox = document.getElementById('manageAlertBox');

    function openModal(modal) {
        if (!modal) return;
        modal.classList.remove('hidden');
    }

    function closeModal(modal) {
        if (!modal) return;
        modal.classList.add('hidden');
    }

    document.querySelectorAll('[data-close-modal]').forEach(function (btn) {
        btn.addEventListener('click', function () {
            const id = btn.getAttribute('data-close-modal');
            closeModal(document.getElementById(id));
        });
    });

    [venueModal, resourceModal].forEach(function (modal) {
        if (!modal) return;
        modal.addEventListener('click', function (e) {
            if (e.target === modal) closeModal(modal);
        });
    });

    document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape') {
            closeModal(venueModal);
            closeModal(resourceModal);
        }
    });

    // Hiển thị thông báo sau khi reload trang
    const FLASH_KEY = 'venuesFlashMessage';
    try {
        const flash = sessionStorage.getItem(FLASH_KEY);
        if (flash) {
            sessionStorage.removeItem(FLASH_KEY);
            showAlert(manageAlertBox, 'success', flash, true);
        }
    } catch (e) {
        // Bỏ qua nếu sessionStorage bị khóa
    }

    function reloadWithMessage(message) {
        try {
            sessionStorage.setItem(FLASH_KEY, message);
        } catch (e) {
            // Bỏ qua
        }
        window.location.reload();
    }

    // ===== Tạo cơ sở mới (POST /api/v1/venues) =====
    const venueFormAlert = document.getElementById('venueFormAlert');
    const createVenueForm = document.getElementById('createVenueForm');
    const submitVenueBtn = document.getElementById('submitVenueBtn');

    function openVenueModal() {
        hideAlert(venueFormAlert);
        if (createVenueForm) createVenueForm.reset();
        const openTimeEl = document.getElementById('venueOpenTime');
        const closeTimeEl = document.getElementById('venueCloseTime');
        if (openTimeEl && !openTimeEl.value) openTimeEl.value = '06:00';
        if (closeTimeEl && !closeTimeEl.value) closeTimeEl.value = '22:00';
        openModal(venueModal);
        const nameEl = document.getElementById('venueName');
        if (nameEl) nameEl.focus();
    }

    const openCreateVenueBtn = document.getElementById('openCreateVenueBtn');
    if (openCreateVenueBtn) {
        openCreateVenueBtn.addEventListener('click', openVenueModal);
    }
    document.querySelectorAll('[data-open-venue-modal]').forEach(function (btn) {
        btn.addEventListener('click', openVenueModal);
    });

    if (createVenueForm) {
        createVenueForm.addEventListener('submit', async function (e) {
            e.preventDefault();
            hideAlert(venueFormAlert);

            const payload = {
                name: document.getElementById('venueName').value.trim(),
                address: document.getElementById('venueAddress').value.trim(),
                openTime: document.getElementById('venueOpenTime').value,
                closeTime: document.getElementById('venueCloseTime').value
            };

            if (!payload.name || !payload.address || !payload.openTime || !payload.closeTime) {
                showAlert(venueFormAlert, 'error', 'Vui lòng nhập đầy đủ thông tin cơ sở.', false);
                return;
            }
            if (payload.openTime >= payload.closeTime) {
                showAlert(venueFormAlert, 'error', 'Giờ mở cửa phải trước giờ đóng cửa.', false);
                return;
            }

            submitVenueBtn.disabled = true;
            submitVenueBtn.textContent = 'Đang lưu...';
            try {
                const created = await apiJson('/api/v1/venues', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(payload)
                });
                closeModal(venueModal);
                reloadWithMessage('Đã thêm cơ sở "' + (created.name || payload.name) + '" thành công.');
            } catch (err) {
                showAlert(venueFormAlert, 'error', err.message, false);
            } finally {
                submitVenueBtn.disabled = false;
                submitVenueBtn.textContent = 'Lưu cơ sở';
            }
        });
    }

    // ===== Thêm sân / phòng mới (POST /api/v1/venues/{venueId}/resources) =====
    const resourceFormAlert = document.getElementById('resourceFormAlert');
    const createResourceForm = document.getElementById('createResourceForm');
    const submitResourceBtn = document.getElementById('submitResourceBtn');
    const resourceVenueIdInput = document.getElementById('resourceVenueId');
    const resourceVenueNameSpan = document.getElementById('resourceVenueName');

    document.querySelectorAll('.btn-open-resource-modal').forEach(function (btn) {
        btn.addEventListener('click', function () {
            const venueId = btn.getAttribute('data-venue-id');
            const venueName = btn.getAttribute('data-venue-name') || '';
            hideAlert(resourceFormAlert);
            if (createResourceForm) createResourceForm.reset();
            if (resourceVenueIdInput) resourceVenueIdInput.value = venueId;
            if (resourceVenueNameSpan) resourceVenueNameSpan.textContent = venueName;
            openModal(resourceModal);
            const nameEl = document.getElementById('resourceName');
            if (nameEl) nameEl.focus();
        });
    });

    if (createResourceForm) {
        createResourceForm.addEventListener('submit', async function (e) {
            e.preventDefault();
            hideAlert(resourceFormAlert);

            const venueId = resourceVenueIdInput.value;
            const name = document.getElementById('resourceName').value.trim();
            const price = Number(document.getElementById('resourcePrice').value);

            if (!venueId || !name || !Number.isFinite(price) || price <= 0) {
                showAlert(resourceFormAlert, 'error', 'Vui lòng nhập tên sân/phòng và đơn giá lớn hơn 0.', false);
                return;
            }

            submitResourceBtn.disabled = true;
            submitResourceBtn.textContent = 'Đang lưu...';
            try {
                const created = await apiJson('/api/v1/venues/' + encodeURIComponent(venueId) + '/resources', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        name: name,
                        pricePerHour: price
                    })
                });
                closeModal(resourceModal);
                reloadWithMessage('Đã thêm sân/phòng "' + (created.name || name) + '" thành công.');
            } catch (err) {
                showAlert(resourceFormAlert, 'error', err.message, false);
            } finally {
                submitResourceBtn.disabled = false;
                submitResourceBtn.textContent = 'Lưu sân / phòng';
            }
        });
    }

    // ===== Đổi trạng thái sân / phòng (PATCH /api/v1/resources/{resourceId}/status) =====
    document.querySelectorAll('.btn-toggle-status').forEach(function (btn) {
        btn.addEventListener('click', async function () {
            const resourceId = btn.getAttribute('data-resource-id');
            const nextStatus = btn.getAttribute('data-next-status');
            if (!resourceId || !nextStatus) return;

            btn.disabled = true;
            hideAlert(manageAlertBox);
            try {
                const updated = await apiJson(
                    '/api/v1/resources/' + encodeURIComponent(resourceId) + '/status?status=' + encodeURIComponent(nextStatus),
                    { method: 'PATCH' }
                );
                const statusText = nextStatus === 'AVAILABLE' ? 'Sẵn sàng' : 'Bảo trì';
                reloadWithMessage('Đã chuyển "' + (updated.name || 'Sân/phòng') + '" sang trạng thái ' + statusText + '.');
            } catch (err) {
                showAlert(manageAlertBox, 'error', err.message, true);
                btn.disabled = false;
            }
        });
    });
})();
