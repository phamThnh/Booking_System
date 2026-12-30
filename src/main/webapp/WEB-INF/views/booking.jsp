<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Đặt lịch sân / phòng - Booking System</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/static/css/output.css">
    <script src="https://cdn.jsdelivr.net/npm/sockjs-client@1/dist/sockjs.min.js"></script>
    <script src="https://cdn.jsdelivr.net/npm/stompjs@2.3.3/lib/stomp.min.js"></script>
</head>
<body class="bg-slate-50 text-slate-800 min-h-screen">

<div id="booking-app"
     class="max-w-6xl mx-auto px-4 py-8 space-y-6"
     data-context-path="${pageContext.request.contextPath}"
     data-resource-id="${not empty resource.resourceId ? resource.resourceId : 1}"
     data-resource-available="${not empty resource ? resource.available : true}"
     data-open-time="${not empty venue.openTime ? venue.openTime : '06:00'}"
     data-close-time="${not empty venue.closeTime ? venue.closeTime : '22:00'}"
     data-price-per-hour="${not empty resource.pricePerHour ? resource.pricePerHour : 100000}">

    <!-- Thanh tiêu đề & trạng thái WebSocket -->
    <div class="bg-white rounded-xl shadow-sm border border-slate-200 p-6 flex flex-col md:flex-row md:items-center md:justify-between gap-4">
        <div>
            <p class="text-sm text-slate-500">
                <c:out value="${not empty venue.name ? venue.name : 'Cơ sở đặt lịch'}" />
            </p>
            <h1 class="text-2xl font-bold text-slate-900">
                <c:out value="${not empty resource.name ? resource.name : 'Sân / Phòng'}" />
            </h1>
            <p class="text-sm text-slate-600 mt-1">
                Giờ mở cửa:
                <span class="font-semibold">${not empty venue.openTime ? venue.openTime : '06:00'} - ${not empty venue.closeTime ? venue.closeTime : '22:00'}</span>
                &bull;
                Đơn giá:
                <span id="pricePerHourLabel" class="font-semibold text-blue-600"></span>/giờ
            </p>
        </div>

        <div class="flex items-center gap-3">
            <span id="wsStatusBadge"
                  class="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-medium bg-amber-100 text-amber-800">
                <span class="w-2 h-2 rounded-full bg-amber-500"></span>
                Đang kết nối realtime...
            </span>
            <a href="${pageContext.request.contextPath}/venues"
               class="px-4 py-2 text-sm font-medium text-slate-700 bg-slate-100 hover:bg-slate-200 rounded-lg transition">
                Quay lại
            </a>
        </div>
    </div>

    <c:if test="${not empty resource and not resource.available}">
        <div class="rounded-lg p-4 text-sm font-medium border bg-amber-50 border-amber-300 text-amber-800">
            Sân / phòng này hiện đang trong trạng thái bảo trì (MAINTENANCE) và tạm thời không nhận đặt lịch mới.
        </div>
    </c:if>

    <!-- Khu vực thông báo lỗi / thành công -->
    <div id="alertBox" class="hidden rounded-lg p-4 text-sm font-medium border"></div>

    <!-- Lưới khung giờ + Form đặt lịch -->
    <div class="grid grid-cols-1 lg:grid-cols-3 gap-6">

        <!-- Cột trái (2/3): Lưới khung giờ theo ngày -->
        <div class="lg:col-span-2 bg-white rounded-xl shadow-sm border border-slate-200 p-6">
            <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 mb-5">
                <div>
                    <h2 class="text-lg font-semibold text-slate-900">Lịch khung giờ theo ngày</h2>
                    <p class="text-xs text-slate-500 mt-0.5">Nhấn vào ô màu xanh để tự điền nhanh vào form đặt lịch</p>
                </div>
                <div class="flex items-center gap-2">
                    <label for="bookingDate" class="text-sm font-medium text-slate-700">Chọn ngày:</label>
                    <input type="date" id="bookingDate"
                           class="border border-slate-300 rounded-lg px-3 py-1.5 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500">
                </div>
            </div>

            <!-- Chú thích màu -->
            <div class="flex flex-wrap items-center gap-4 text-xs text-slate-600 mb-4">
                <span class="inline-flex items-center gap-1.5">
                    <span class="w-3.5 h-3.5 rounded bg-emerald-100 border border-emerald-500"></span>
                    Trống (Có thể đặt)
                </span>
                <span class="inline-flex items-center gap-1.5">
                    <span class="w-3.5 h-3.5 rounded bg-red-100 border border-red-500"></span>
                    Đã đặt / Đang giữ chỗ
                </span>
                <span class="inline-flex items-center gap-1.5">
                    <span class="w-3.5 h-3.5 rounded bg-blue-600 border border-blue-700"></span>
                    Đang chọn
                </span>
            </div>

            <!-- Grid slot sẽ được render động bởi booking.js -->
            <div id="slotGrid" class="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 gap-3"></div>
        </div>

        <!-- Cột phải (1/3): Form chọn giờ đặt lịch -->
        <div class="bg-white rounded-xl shadow-sm border border-slate-200 p-6 h-fit">
            <h2 class="text-lg font-semibold text-slate-900 mb-4">Tạo đơn đặt lịch</h2>

            <form id="bookingForm" class="space-y-4">
                <div>
                    <label for="startTimeInput" class="block text-sm font-medium text-slate-700 mb-1">
                        Giờ bắt đầu
                    </label>
                    <input type="time" id="startTimeInput" step="1800" required
                           class="w-full border border-slate-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500">
                </div>

                <div>
                    <label for="endTimeInput" class="block text-sm font-medium text-slate-700 mb-1">
                        Giờ kết thúc
                    </label>
                    <input type="time" id="endTimeInput" step="1800" required
                           class="w-full border border-slate-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500">
                </div>

                <div class="bg-slate-50 border border-slate-200 rounded-lg p-3 flex items-center justify-between">
                    <span class="text-sm text-slate-600">Tạm tính:</span>
                    <span id="estimatedPrice" class="text-base font-bold text-blue-600">0 ₫</span>
                </div>

                <button type="submit" id="submitBookingBtn"
                        class="w-full py-2.5 px-4 bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white font-semibold rounded-lg text-sm transition cursor-pointer">
                    Đặt lịch ngay
                </button>

                <p class="text-xs text-slate-500">
                    Đơn mới sẽ ở trạng thái <strong>PENDING</strong> và tự động hủy nếu không thanh toán trong thời gian quy định.
                </p>
            </form>
        </div>
    </div>

    <!-- Bảng lịch sử đặt lịch -->
    <div class="bg-white rounded-xl shadow-sm border border-slate-200 p-6">
        <div class="flex items-center justify-between mb-4">
            <h2 class="text-lg font-semibold text-slate-900">Lịch sử đặt lịch của bạn</h2>
            <button type="button" id="refreshHistoryBtn"
                    class="px-3 py-1.5 text-xs font-medium text-slate-700 bg-slate-100 hover:bg-slate-200 rounded-lg transition cursor-pointer">
                Làm mới
            </button>
        </div>

        <div id="historyAlertBox" class="hidden mb-4 rounded-lg p-3.5 text-sm font-medium border"></div>

        <div class="overflow-x-auto">
            <table class="w-full text-sm text-left border-collapse">
                <thead>
                <tr class="border-b border-slate-200 bg-slate-50 text-slate-600 text-xs uppercase">
                    <th class="py-3 px-4">Mã đơn</th>
                    <th class="py-3 px-4">Sân / Phòng</th>
                    <th class="py-3 px-4">Ngày &amp; Khung giờ</th>
                    <th class="py-3 px-4 text-right">Tổng tiền</th>
                    <th class="py-3 px-4 text-center">Trạng thái</th>
                    <th class="py-3 px-4 text-center">Thanh toán</th>
                    <th class="py-3 px-4 text-right">Thao tác</th>
                </tr>
                </thead>
                <tbody id="bookingHistoryBody" class="divide-y divide-slate-100">
                <tr>
                    <td colspan="7" class="py-6 text-center text-slate-400">Đang tải lịch sử đặt lịch...</td>
                </tr>
                </tbody>
            </table>
        </div>
    </div>
</div>

<script src="${pageContext.request.contextPath}/static/js/booking.js"></script>
</body>
</html>
