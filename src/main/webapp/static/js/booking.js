(() => {
    const appEl = document.getElementById("booking-app");
    if (!appEl) return;

    const CONTEXT_PATH = appEl.dataset.contextPath || "";
    const RESOURCE_ID = Number(appEl.dataset.resourceId);
    const RESOURCE_AVAILABLE = appEl.dataset.resourceAvailable !== "false";
    const OPEN_TIME = (appEl.dataset.openTime || "06:00").slice(0, 5);
    const CLOSE_TIME = (appEl.dataset.closeTime || "22:00").slice(0, 5);
    const PRICE_PER_HOUR = Number(appEl.dataset.pricePerHour || 0);

    const dateInput = document.getElementById("bookingDate");
    const slotGrid = document.getElementById("slotGrid");
    const bookingForm = document.getElementById("bookingForm");
    const startTimeInput = document.getElementById("startTimeInput");
    const endTimeInput = document.getElementById("endTimeInput");
    const estimatedPriceEl = document.getElementById("estimatedPrice");
    const pricePerHourLabel = document.getElementById("pricePerHourLabel");
    const submitBookingBtn = document.getElementById("submitBookingBtn");
    const historyBody = document.getElementById("bookingHistoryBody");
    const refreshHistoryBtn = document.getElementById("refreshHistoryBtn");
    const alertBox = document.getElementById("alertBox");
    const historyAlertBox = document.getElementById("historyAlertBox");
    const wsStatusBadge = document.getElementById("wsStatusBadge");

    let stompClient = null;
    let currentSubscription = null;
    let reconnectTimer = null;

    // ==================== TIỆN ÍCH CHUNG ====================

    function escapeHtml(value) {
        return String(value ?? "")
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }

    function formatCurrency(amount) {
        return new Intl.NumberFormat("vi-VN", {
            style: "currency",
            currency: "VND",
            maximumFractionDigits: 0
        }).format(Number(amount || 0));
    }

    function getTodayIsoDate() {
        const now = new Date();
        const year = now.getFullYear();
        const month = String(now.getMonth() + 1).padStart(2, "0");
        const day = String(now.getDate()).padStart(2, "0");
        return `${year}-${month}-${day}`;
    }

    function timeToMinutes(hhmm) {
        const [h, m] = hhmm.split(":").map(Number);
        return h * 60 + m;
    }

    function minutesToTime(totalMinutes) {
        const h = String(Math.floor(totalMinutes / 60)).padStart(2, "0");
        const m = String(totalMinutes % 60).padStart(2, "0");
        return `${h}:${m}`;
    }

    function extractDatePart(isoDateTime) {
        if (!isoDateTime) return "";
        return String(isoDateTime).slice(0, 10);
    }

    function extractTimePart(isoDateTime) {
        if (!isoDateTime) return "";
        const str = String(isoDateTime);
        const separator = str.includes("T") ? "T" : " ";
        const timePart = str.split(separator)[1] || "";
        return timePart.slice(0, 5);
    }

    function showBoxAlert(boxEl, message, type = "info", baseClass = "rounded-lg p-4 text-sm font-medium border") {
        if (!boxEl) return;
        const styles = {
            success: "bg-emerald-50 border-emerald-300 text-emerald-800",
            error: "bg-red-50 border-red-300 text-red-800",
            info: "bg-blue-50 border-blue-300 text-blue-800"
        };
        boxEl.className = `${baseClass} ${styles[type] || styles.info}`;
        boxEl.textContent = message;
        boxEl.classList.remove("hidden");
    }

    function showAlert(message, type = "info") {
        showBoxAlert(alertBox, message, type, "rounded-lg p-4 text-sm font-medium border");
    }

    function hideAlert() {
        alertBox.classList.add("hidden");
    }

    function showHistoryAlert(message, type = "info") {
        showBoxAlert(historyAlertBox, message, type, "mb-4 rounded-lg p-3.5 text-sm font-medium border");
    }

    function hideHistoryAlert() {
        if (historyAlertBox) {
            historyAlertBox.classList.add("hidden");
        }
    }

    function setWsStatus(connected) {
        if (connected) {
            wsStatusBadge.className = "inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-medium bg-emerald-100 text-emerald-800";
            wsStatusBadge.innerHTML = '<span class="w-2 h-2 rounded-full bg-emerald-500"></span>Realtime đã kết nối';
        } else {
            wsStatusBadge.className = "inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-medium bg-red-100 text-red-800";
            wsStatusBadge.innerHTML = '<span class="w-2 h-2 rounded-full bg-red-500"></span>Mất kết nối realtime';
        }
    }

    async function apiRequest(url, options = {}) {
        const response = await fetch(`${CONTEXT_PATH}${url}`, {
            credentials: "same-origin",
            ...options,
            headers: {
                "Content-Type": "application/json",
                ...(options.headers || {})
            }
        });

        let payload = null;
        const contentType = response.headers.get("content-type") || "";
        if (contentType.includes("application/json")) {
            payload = await response.json();
        }

        if (!response.ok) {
            if (response.status === 401) {
                throw new Error("Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.");
            }
            const errMsg = payload?.message || `Yêu cầu thất bại (HTTP ${response.status})`;
            throw new Error(errMsg);
        }

        // Hỗ trợ cả response trả trực tiếp dữ liệu lẫn ApiResponse { success, data }
        return payload && Object.prototype.hasOwnProperty.call(payload, "data")
            ? payload.data
            : payload;
    }

    // ==================== LƯỚI KHUNG GIỜ (DOM) ====================

    function renderBaseSlotGrid() {
        slotGrid.innerHTML = "";
        const openMin = timeToMinutes(OPEN_TIME);
        const closeMin = timeToMinutes(CLOSE_TIME);

        for (let t = openMin; t + 60 <= closeMin; t += 60) {
            const startStr = minutesToTime(t);
            const endStr = minutesToTime(t + 60);

            const btn = document.createElement("button");
            btn.type = "button";
            btn.dataset.start = startStr;
            btn.dataset.end = endStr;
            btn.dataset.status = "AVAILABLE";

            applySlotCellStyle(btn, false);

            btn.addEventListener("click", () => {
                if (btn.dataset.status === "BOOKED" || !RESOURCE_AVAILABLE) return;
                startTimeInput.value = startStr;
                endTimeInput.value = endStr;
                highlightSelectedSlots();
                updateEstimatedPrice();
            });

            slotGrid.appendChild(btn);
        }
    }

    function applySlotCellStyle(cell, isBooked) {
        const startStr = cell.dataset.start;
        const endStr = cell.dataset.end;

        if (isBooked) {
            cell.dataset.status = "BOOKED";
            cell.disabled = true;
            cell.className = [
                "slot-cell rounded-lg border px-3 py-3 text-center transition",
                "bg-red-100 border-red-400 text-red-700 cursor-not-allowed opacity-90"
            ].join(" ");
            cell.innerHTML = `
                <div class="font-semibold text-sm">${startStr} - ${endStr}</div>
                <div class="text-xs mt-0.5">Đã đặt / Đang giữ</div>
            `;
        } else {
            cell.dataset.status = "AVAILABLE";
            cell.disabled = !RESOURCE_AVAILABLE;
            cell.className = [
                "slot-cell rounded-lg border px-3 py-3 text-center transition",
                RESOURCE_AVAILABLE
                    ? "cursor-pointer bg-emerald-50 border-emerald-400 text-emerald-800 hover:bg-emerald-100"
                    : "cursor-not-allowed bg-slate-100 border-slate-300 text-slate-500 opacity-80"
            ].join(" ");
            cell.innerHTML = `
                <div class="font-semibold text-sm">${startStr} - ${endStr}</div>
                <div class="text-xs mt-0.5">${RESOURCE_AVAILABLE ? "Trống" : "Bảo trì"}</div>
            `;
        }
    }

    function highlightSelectedSlots() {
        const selectedStart = startTimeInput.value;
        const selectedEnd = endTimeInput.value;
        const hasRange = selectedStart && selectedEnd && timeToMinutes(selectedStart) < timeToMinutes(selectedEnd);

        const selStartMin = hasRange ? timeToMinutes(selectedStart) : -1;
        const selEndMin = hasRange ? timeToMinutes(selectedEnd) : -1;

        slotGrid.querySelectorAll(".slot-cell").forEach((cell) => {
            if (cell.dataset.status === "BOOKED") return;

            const cellStart = timeToMinutes(cell.dataset.start);
            const cellEnd = timeToMinutes(cell.dataset.end);
            const isSelected = hasRange && cellStart < selEndMin && cellEnd > selStartMin;

            if (isSelected) {
                cell.className = [
                    "slot-cell rounded-lg border px-3 py-3 text-center transition cursor-pointer",
                    "bg-blue-600 border-blue-700 text-white shadow-sm"
                ].join(" ");
                cell.innerHTML = `
                    <div class="font-semibold text-sm">${cell.dataset.start} - ${cell.dataset.end}</div>
                    <div class="text-xs mt-0.5">Đang chọn</div>
                `;
            } else {
                applySlotCellStyle(cell, false);
            }
        });
    }

    function updateEstimatedPrice() {
        const start = startTimeInput.value;
        const end = endTimeInput.value;
        if (!start || !end) {
            estimatedPriceEl.textContent = formatCurrency(0);
            return;
        }

        const diffMin = timeToMinutes(end) - timeToMinutes(start);
        if (diffMin <= 0) {
            estimatedPriceEl.textContent = "Khung giờ không hợp lệ";
            return;
        }

        const total = Math.round((diffMin / 60) * PRICE_PER_HOUR);
        estimatedPriceEl.textContent = formatCurrency(total);
    }

    // ==================== 6 HÀM CHÍNH THEO ĐẶC TẢ ====================

    async function loadAvailability(resourceId, date) {
        renderBaseSlotGrid();
        try {
            const bookings = await apiRequest(
                `/api/v1/resources/${resourceId}/availability?date=${encodeURIComponent(date)}`,
                { method: "GET" }
            );

            if (!Array.isArray(bookings)) return;

            const cells = slotGrid.querySelectorAll(".slot-cell");
            bookings.forEach((b) => {
                const bStartMin = timeToMinutes(extractTimePart(b.startTime));
                const bEndMin = timeToMinutes(extractTimePart(b.endTime));

                cells.forEach((cell) => {
                    const cellStartMin = timeToMinutes(cell.dataset.start);
                    const cellEndMin = timeToMinutes(cell.dataset.end);
                    if (cellStartMin < bEndMin && cellEndMin > bStartMin) {
                        applySlotCellStyle(cell, true);
                    }
                });
            });

            highlightSelectedSlots();
        } catch (error) {
            showAlert(error.message, "error");
        }
    }

    function connectWebSocket(resourceId) {
        if (reconnectTimer) {
            clearTimeout(reconnectTimer);
            reconnectTimer = null;
        }

        if (stompClient && stompClient.connected) {
            if (currentSubscription) currentSubscription.unsubscribe();
            currentSubscription = stompClient.subscribe(
                `/topic/resources/${resourceId}/slots`,
                (frame) => {
                    const event = JSON.parse(frame.body);
                    handleSlotUpdate(event);
                }
            );
            return;
        }

        const socket = new SockJS(`${CONTEXT_PATH}/ws`);
        stompClient = Stomp.over(socket);
        stompClient.debug = null; // Tắt log debug ồn ào trên console

        stompClient.connect(
            {},
            () => {
                setWsStatus(true);
                currentSubscription = stompClient.subscribe(
                    `/topic/resources/${resourceId}/slots`,
                    (frame) => {
                        const event = JSON.parse(frame.body);
                        handleSlotUpdate(event);
                    }
                );
            },
            () => {
                setWsStatus(false);
                // Tự động kết nối lại sau 5 giây nếu mất mạng
                reconnectTimer = setTimeout(() => connectWebSocket(resourceId), 5000);
            }
        );
    }

    function handleSlotUpdate(event) {
        if (!event) return;
        if (Number(event.resourceId) !== RESOURCE_ID) return;

        // Chỉ cập nhật DOM nếu sự kiện rơi đúng ngày người dùng đang xem
        const eventDate = extractDatePart(event.startTime);
        if (eventDate && eventDate !== dateInput.value) return;

        const eventStartMin = timeToMinutes(extractTimePart(event.startTime));
        const eventEndMin = timeToMinutes(extractTimePart(event.endTime));
        const action = String(event.eventType || event.action || event.status || event.type || "").toUpperCase();
        const isBooked = action === "BOOKED" || action === "CONFIRMED";

        slotGrid.querySelectorAll(".slot-cell").forEach((cell) => {
            const cellStartMin = timeToMinutes(cell.dataset.start);
            const cellEndMin = timeToMinutes(cell.dataset.end);

            if (cellStartMin < eventEndMin && cellEndMin > eventStartMin) {
                applySlotCellStyle(cell, isBooked);
            }
        });

        if (!isBooked) {
            // Đồng bộ lại từ server khi nhả slot để đảm bảo chính xác nếu có booking lẻ phút chồng lấn
            loadAvailability(RESOURCE_ID, dateInput.value);
        }
    }

    async function submitBooking(resourceId, startTime, endTime) {
        hideAlert();
        hideHistoryAlert();
        submitBookingBtn.disabled = true;
        submitBookingBtn.textContent = "Đang xử lý...";

        try {
            const created = await apiRequest("/api/v1/bookings", {
                method: "POST",
                body: JSON.stringify({
                    resourceId: Number(resourceId),
                    startTime,
                    endTime
                })
            });

            showAlert(
                `Đặt lịch thành công! Mã đơn: ${created.bookingCode}. Vui lòng thanh toán để xác nhận.`,
                "success"
            );

            await Promise.all([
                loadAvailability(resourceId, dateInput.value),
                loadBookingHistory()
            ]);
            return created;
        } catch (error) {
            showAlert(error.message, "error");
            return null;
        } finally {
            submitBookingBtn.disabled = !RESOURCE_AVAILABLE;
            submitBookingBtn.textContent = "Đặt lịch ngay";
        }
    }

    async function cancelBooking(bookingId, triggerBtn = null) {
        if (!confirm("Bạn có chắc muốn hủy đơn đặt lịch này không?")) return null;
        hideAlert();
        hideHistoryAlert();

        const originalText = triggerBtn ? triggerBtn.textContent : "";
        if (triggerBtn) {
            triggerBtn.disabled = true;
            triggerBtn.textContent = "Đang hủy...";
        }

        try {
            const updated = await apiRequest(`/api/v1/bookings/${bookingId}/cancel`, {
                method: "PATCH"
            });

            const msg = `Đã hủy đơn ${updated.bookingCode} và giải phóng khung giờ.`;
            showAlert(msg, "info");
            showHistoryAlert(msg, "info");

            await Promise.all([
                loadAvailability(RESOURCE_ID, dateInput.value),
                loadBookingHistory()
            ]);
            return updated;
        } catch (error) {
            showAlert(error.message, "error");
            showHistoryAlert(error.message, "error");
            return null;
        } finally {
            if (triggerBtn && triggerBtn.isConnected) {
                triggerBtn.disabled = false;
                triggerBtn.textContent = originalText || "Hủy";
            }
        }
    }

    async function payMockBooking(bookingId, triggerBtn = null) {
        hideAlert();
        hideHistoryAlert();

        const originalText = triggerBtn ? triggerBtn.textContent : "";
        if (triggerBtn) {
            triggerBtn.disabled = true;
            triggerBtn.textContent = "Đang xử lý...";
        }

        try {
            const updated = await apiRequest(`/api/v1/bookings/${bookingId}/pay-mock`, {
                method: "POST"
            });

            const msg = `Thanh toán giả lập thành công! Đơn ${updated.bookingCode} đã chuyển sang CONFIRMED.`;
            showAlert(msg, "success");
            showHistoryAlert(msg, "success");
            await loadBookingHistory();
            return updated;
        } catch (error) {
            showAlert(error.message, "error");
            showHistoryAlert(error.message, "error");
            return null;
        } finally {
            if (triggerBtn && triggerBtn.isConnected) {
                triggerBtn.disabled = false;
                triggerBtn.textContent = originalText || "Thanh toán giả lập";
            }
        }
    }

    // ==================== BẢNG LỊCH SỬ ĐẶT LỊCH ====================

    function renderStatusBadge(status) {
        const map = {
            PENDING: "bg-amber-100 text-amber-800",
            CONFIRMED: "bg-emerald-100 text-emerald-800",
            CANCELLED: "bg-slate-200 text-slate-600"
        };
        const cls = map[status] || "bg-slate-100 text-slate-700";
        return `<span class="inline-block px-2.5 py-0.5 rounded-full text-xs font-semibold ${cls}">${escapeHtml(status)}</span>`;
    }

    function renderPaymentBadge(paymentStatus) {
        const isPaid = paymentStatus === "PAID";
        const cls = isPaid ? "bg-emerald-100 text-emerald-800" : "bg-red-100 text-red-700";
        return `<span class="inline-block px-2.5 py-0.5 rounded-full text-xs font-semibold ${cls}">${escapeHtml(paymentStatus)}</span>`;
    }

    async function loadBookingHistory() {
        try {
            const bookings = await apiRequest("/api/v1/bookings/my-bookings", { method: "GET" });
            if (!Array.isArray(bookings) || bookings.length === 0) {
                historyBody.innerHTML = `
                    <tr>
                        <td colspan="7" class="py-6 text-center text-slate-400">
                            Bạn chưa có đơn đặt lịch nào.
                        </td>
                    </tr>`;
                return;
            }

            historyBody.innerHTML = bookings.map((b) => {
                const id = b.bookingId ?? b.id;
                const dateStr = extractDatePart(b.startTime);
                const timeRange = `${extractTimePart(b.startTime)} - ${extractTimePart(b.endTime)}`;
                const canPay = b.status === "PENDING" && b.paymentStatus !== "PAID";
                const canCancel = b.status === "PENDING" || b.status === "CONFIRMED";

                return `
                    <tr class="hover:bg-slate-50">
                        <td class="py-3 px-4 font-semibold text-slate-900">${escapeHtml(b.bookingCode)}</td>
                        <td class="py-3 px-4">${escapeHtml(b.resourceName || ("Sân #" + b.resourceId))}</td>
                        <td class="py-3 px-4">
                            <div class="font-medium">${escapeHtml(dateStr)}</div>
                            <div class="text-xs text-slate-500">${escapeHtml(timeRange)}</div>
                        </td>
                        <td class="py-3 px-4 text-right font-semibold">${formatCurrency(b.totalPrice)}</td>
                        <td class="py-3 px-4 text-center">${renderStatusBadge(b.status)}</td>
                        <td class="py-3 px-4 text-center">${renderPaymentBadge(b.paymentStatus)}</td>
                        <td class="py-3 px-4 text-right space-x-2 whitespace-nowrap">
                            ${canPay
                    ? `<button type="button" data-action="pay" data-id="${escapeHtml(id)}"
                                           class="px-3 py-1 bg-emerald-600 hover:bg-emerald-700 disabled:opacity-50 text-white text-xs font-medium rounded-md transition cursor-pointer">
                                       Thanh toán giả lập
                                   </button>`
                    : ""}
                            ${canCancel
                    ? `<button type="button" data-action="cancel" data-id="${escapeHtml(id)}"
                                           class="px-3 py-1 bg-red-50 hover:bg-red-100 disabled:opacity-50 text-red-700 border border-red-200 text-xs font-medium rounded-md transition cursor-pointer">
                                       Hủy
                                   </button>`
                    : `<span class="text-xs text-slate-400">—</span>`}
                        </td>
                    </tr>`;
            }).join("");
        } catch (error) {
            historyBody.innerHTML = `
                <tr>
                    <td colspan="7" class="py-6 text-center text-red-500">
                        ${escapeHtml(error.message)}
                    </td>
                </tr>`;
        }
    }

    // ==================== GẮN SỰ KIỆN & KHỞI CHẠY ====================

    pricePerHourLabel.textContent = formatCurrency(PRICE_PER_HOUR);
    dateInput.value = getTodayIsoDate();
    if (!RESOURCE_AVAILABLE) {
        submitBookingBtn.disabled = true;
    }

    dateInput.addEventListener("change", () => {
        if (dateInput.value) {
            loadAvailability(RESOURCE_ID, dateInput.value);
        }
    });

    startTimeInput.addEventListener("input", () => {
        highlightSelectedSlots();
        updateEstimatedPrice();
    });

    endTimeInput.addEventListener("input", () => {
        highlightSelectedSlots();
        updateEstimatedPrice();
    });

    bookingForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        if (!RESOURCE_AVAILABLE) {
            showAlert("Sân/phòng này hiện đang bảo trì, không thể đặt lịch.", "error");
            return;
        }
        const date = dateInput.value;
        const start = startTimeInput.value;
        const end = endTimeInput.value;

        if (!date || !start || !end) {
            showAlert("Vui lòng chọn đầy đủ ngày, giờ bắt đầu và giờ kết thúc.", "error");
            return;
        }
        if (timeToMinutes(start) >= timeToMinutes(end)) {
            showAlert("Giờ kết thúc phải sau giờ bắt đầu.", "error");
            return;
        }

        const startDateTime = `${date}T${start}:00`;
        const endDateTime = `${date}T${end}:00`;
        await submitBooking(RESOURCE_ID, startDateTime, endDateTime);
    });

    historyBody.addEventListener("click", (e) => {
        const btn = e.target.closest("button[data-action]");
        if (!btn) return;
        const bookingId = Number(btn.dataset.id);
        if (btn.dataset.action === "pay") {
            payMockBooking(bookingId, btn);
        } else if (btn.dataset.action === "cancel") {
            cancelBooking(bookingId, btn);
        }
    });

    refreshHistoryBtn.addEventListener("click", loadBookingHistory);

    window.addEventListener("beforeunload", () => {
        if (reconnectTimer) clearTimeout(reconnectTimer);
        if (stompClient && stompClient.connected) {
            stompClient.disconnect();
        }
    });

    // Expose ra global nếu cần gọi thử trực tiếp từ console/JSP
    window.BookingApp = {
        loadAvailability,
        connectWebSocket,
        handleSlotUpdate,
        submitBooking,
        cancelBooking,
        payMockBooking
    };

    // Khởi tạo trang
    loadAvailability(RESOURCE_ID, dateInput.value);
    connectWebSocket(RESOURCE_ID);
    loadBookingHistory();
})();
