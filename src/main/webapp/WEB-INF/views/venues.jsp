<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Danh sách Cơ sở & Sân / Phòng - Booking System</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/static/css/output.css">
</head>
<body class="min-h-screen bg-slate-50 font-sans text-slate-800 antialiased flex flex-col"
      data-ctx="${pageContext.request.contextPath}">

    <!-- Navbar -->
    <header class="sticky top-0 z-30 border-b border-slate-200 bg-white/90 backdrop-blur">
        <div class="mx-auto flex max-w-6xl items-center justify-between px-4 py-3.5 sm:px-6 lg:px-8">
            <a href="${pageContext.request.contextPath}/venues" class="flex items-center gap-2.5">
                <span class="flex h-9 w-9 items-center justify-center rounded-xl bg-blue-600 text-white shadow-sm">
                    <svg class="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                        <path stroke-linecap="round" stroke-linejoin="round"
                              d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z" />
                    </svg>
                </span>
                <span class="text-lg font-bold tracking-tight text-slate-900">Booking System</span>
            </a>

            <div class="flex items-center gap-3">
                <c:choose>
                    <c:when test="${pageContext.request.userPrincipal != null}">
                        <span class="hidden sm:inline-flex items-center gap-1.5 rounded-full bg-slate-100 px-3 py-1 text-xs font-medium text-slate-700">
                            <span class="h-2 w-2 rounded-full bg-emerald-500"></span>
                            <c:out value="${pageContext.request.userPrincipal.name}" />
                            <c:if test="${isAdmin}">
                                <span class="rounded bg-blue-600 px-1.5 py-0.5 text-[10px] font-bold uppercase text-white">Admin</span>
                            </c:if>
                        </span>
                        <form method="post" action="${pageContext.request.contextPath}/logout" class="m-0">
                            <c:if test="${not empty _csrf}">
                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
                            </c:if>
                            <button type="submit"
                                    class="rounded-lg border border-slate-300 bg-white px-3.5 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-100 transition cursor-pointer">
                                Đăng xuất
                            </button>
                        </form>
                    </c:when>
                    <c:otherwise>
                        <a href="${pageContext.request.contextPath}/login"
                           class="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-blue-700 transition">
                            Đăng nhập / Đăng ký
                        </a>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>
    </header>

    <!-- Nội dung chính -->
    <main class="mx-auto w-full max-w-6xl flex-1 px-4 py-8 sm:px-6 lg:px-8">

        <c:if test="${param.forbidden != null}">
            <div class="mb-6 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700" role="alert">
                Bạn không có quyền truy cập trang hoặc thực hiện thao tác vừa rồi.
            </div>
        </c:if>

        <c:if test="${param.notFound != null}">
            <div class="mb-6 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-800" role="alert">
                Không tìm thấy sân / phòng bạn yêu cầu. Vui lòng chọn từ danh sách bên dưới.
            </div>
        </c:if>

        <div id="manageAlertBox" class="hidden mb-6 rounded-xl border px-4 py-3 text-sm font-medium" role="alert"></div>

        <!-- Tiêu đề + Ô tìm kiếm + Nút thêm cơ sở (ADMIN/OWNER) -->
        <section class="mb-8 flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
            <div>
                <h1 class="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
                    Chọn cơ sở & khung giờ đặt lịch
                </h1>
                <p class="mt-1 text-sm text-slate-500">
                    Xem danh sách địa điểm, chọn sân hoặc phòng trống và giữ chỗ theo thời gian thực.
                </p>
            </div>

            <div class="flex w-full flex-col gap-2.5 sm:flex-row sm:items-center md:w-auto">
                <div class="relative w-full sm:w-72 md:w-80">
                    <svg class="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400"
                         fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                        <path stroke-linecap="round" stroke-linejoin="round"
                              d="M21 21l-4.35-4.35M17 11a6 6 0 11-12 0 6 6 0 0112 0z" />
                    </svg>
                    <input type="text" id="venueSearchInput"
                           placeholder="Tìm tên cơ sở, địa chỉ, tên sân..."
                           class="w-full rounded-xl border border-slate-300 bg-white py-2.5 pl-10 pr-4 text-sm text-slate-900 placeholder:text-slate-400 shadow-xs focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-500/20 transition">
                </div>

                <c:if test="${canManageVenues}">
                    <button type="button" id="openCreateVenueBtn"
                            class="inline-flex shrink-0 items-center justify-center gap-1.5 rounded-xl bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-emerald-700 transition cursor-pointer">
                        <svg class="h-4 w-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2.5">
                            <path stroke-linecap="round" stroke-linejoin="round" d="M12 4v16m8-8H4" />
                        </svg>
                        Thêm cơ sở
                    </button>
                </c:if>
            </div>
        </section>

        <!-- Danh sách cơ sở (Venues) -->
        <c:choose>
            <c:when test="${empty venues}">
                <div class="rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center">
                    <p class="text-base font-semibold text-slate-700">Chưa có cơ sở nào được mở đặt lịch</p>
                    <p class="mt-1 text-sm text-slate-500">
                        <c:choose>
                            <c:when test="${canManageVenues}">
                                Nhấn nút bên dưới để tạo cơ sở đầu tiên và thêm sân / phòng.
                            </c:when>
                            <c:otherwise>
                                Vui lòng quay lại sau khi quản trị viên mở cơ sở mới.
                            </c:otherwise>
                        </c:choose>
                    </p>
                    <c:if test="${canManageVenues}">
                        <button type="button" data-open-venue-modal="true"
                                class="mt-4 inline-flex items-center gap-1.5 rounded-xl bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-emerald-700 transition cursor-pointer">
                            + Tạo cơ sở đầu tiên
                        </button>
                    </c:if>
                </div>
            </c:when>

            <c:otherwise>
                <div id="venuesGrid" class="grid grid-cols-1 gap-6 lg:grid-cols-2">
                    <c:forEach var="venue" items="${venues}">
                        <c:set var="venueResources" value="${resourcesByVenueId[venue.venueId]}" />
                        <c:set var="canManageThisVenue" value="${manageableVenueIds.contains(venue.venueId)}" />

                        <article class="venue-card flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-6 shadow-sm hover:shadow-md transition"
                                 data-search="${venue.name} ${venue.address}">
                            <div>
                                <!-- Header của Venue -->
                                <div class="flex items-start justify-between gap-3">
                                    <div>
                                        <h2 class="text-lg font-bold text-slate-900">
                                            <c:out value="${venue.name}" />
                                        </h2>
                                        <p class="mt-1 flex items-center gap-1.5 text-sm text-slate-500">
                                            <svg class="h-4 w-4 shrink-0 text-slate-400" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                                                <path stroke-linecap="round" stroke-linejoin="round"
                                                      d="M17.657 16.657L13.414 20.9a1.998 1.998 0 01-2.827 0l-4.244-4.243a8 8 0 1111.314 0z" />
                                                <path stroke-linecap="round" stroke-linejoin="round"
                                                      d="M15 11a3 3 0 11-6 0 3 3 0 016 0z" />
                                            </svg>
                                            <span><c:out value="${venue.address}" /></span>
                                        </p>
                                        <p class="mt-1 text-xs text-slate-500">
                                            Giờ mở cửa:
                                            <span class="font-semibold text-slate-700">
                                                <c:out value="${venue.openTime}" /> - <c:out value="${venue.closeTime}" />
                                            </span>
                                        </p>
                                    </div>

                                    <span class="shrink-0 rounded-full bg-blue-50 px-2.5 py-1 text-xs font-semibold text-blue-700">
                                        ${not empty venueResources ? venueResources.size() : 0} sân / phòng
                                    </span>
                                </div>

                                <!-- Danh sách sân/phòng (Resources) thuộc Venue -->
                                <div class="mt-5 border-t border-slate-100 pt-4">
                                    <div class="mb-3 flex items-center justify-between gap-2">
                                        <h3 class="text-xs font-semibold uppercase tracking-wider text-slate-400">
                                            Danh sách sân / phòng
                                        </h3>

                                        <c:if test="${canManageThisVenue}">
                                            <button type="button"
                                                    class="btn-open-resource-modal inline-flex items-center gap-1 rounded-lg border border-emerald-200 bg-emerald-50 px-2.5 py-1 text-xs font-semibold text-emerald-700 hover:bg-emerald-100 transition cursor-pointer"
                                                    data-venue-id="${venue.venueId}"
                                                    data-venue-name="<c:out value='${venue.name}' />">
                                                + Thêm sân / phòng
                                            </button>
                                        </c:if>
                                    </div>

                                    <c:choose>
                                        <c:when test="${empty venueResources}">
                                            <p class="rounded-xl bg-slate-50 px-3.5 py-3 text-sm text-slate-500">
                                                Cơ sở này hiện chưa có sân hoặc phòng nào.
                                            </p>
                                        </c:when>
                                        <c:otherwise>
                                            <div class="space-y-2.5">
                                                <c:forEach var="res" items="${venueResources}">
                                                    <div class="resource-item flex flex-col gap-2.5 rounded-xl border border-slate-200/80 bg-slate-50/70 px-4 py-3 hover:border-blue-300 hover:bg-blue-50/30 transition sm:flex-row sm:items-center sm:justify-between"
                                                         data-resource-name="${res.name}">
                                                        <div class="min-w-0">
                                                            <div class="flex flex-wrap items-center gap-2">
                                                                <span class="truncate text-sm font-semibold text-slate-900">
                                                                    <c:out value="${res.name}" />
                                                                </span>
                                                                <c:choose>
                                                                    <c:when test="${res.available}">
                                                                        <span class="rounded-md bg-emerald-100 px-2 py-0.5 text-xs font-medium text-emerald-700">
                                                                            Sẵn sàng
                                                                        </span>
                                                                    </c:when>
                                                                    <c:otherwise>
                                                                        <span class="rounded-md bg-amber-100 px-2 py-0.5 text-xs font-medium text-amber-800">
                                                                            Bảo trì
                                                                        </span>
                                                                    </c:otherwise>
                                                                </c:choose>
                                                            </div>
                                                            <p class="mt-0.5 text-xs font-medium text-emerald-700">
                                                                <fmt:formatNumber value="${res.pricePerHour}" type="number" groupingUsed="true" /> đ / giờ
                                                            </p>
                                                        </div>

                                                        <div class="flex shrink-0 items-center gap-2">
                                                            <c:if test="${canManageThisVenue}">
                                                                <c:choose>
                                                                    <c:when test="${res.available}">
                                                                        <button type="button"
                                                                                class="btn-toggle-status rounded-lg border border-amber-300 bg-amber-50 px-2.5 py-2 text-xs font-semibold text-amber-800 hover:bg-amber-100 disabled:opacity-60 transition cursor-pointer"
                                                                                data-resource-id="${res.resourceId}"
                                                                                data-next-status="MAINTENANCE">
                                                                            Bảo trì
                                                                        </button>
                                                                    </c:when>
                                                                    <c:otherwise>
                                                                        <button type="button"
                                                                                class="btn-toggle-status rounded-lg border border-emerald-300 bg-emerald-50 px-2.5 py-2 text-xs font-semibold text-emerald-700 hover:bg-emerald-100 disabled:opacity-60 transition cursor-pointer"
                                                                                data-resource-id="${res.resourceId}"
                                                                                data-next-status="AVAILABLE">
                                                                            Mở lại
                                                                        </button>
                                                                    </c:otherwise>
                                                                </c:choose>
                                                            </c:if>

                                                            <c:choose>
                                                                <c:when test="${res.available}">
                                                                    <a href="${pageContext.request.contextPath}/bookings/${res.resourceId}"
                                                                       class="shrink-0 rounded-lg bg-blue-600 px-3.5 py-2 text-xs font-semibold text-white shadow-xs hover:bg-blue-700 transition">
                                                                        Đặt lịch &rarr;
                                                                    </a>
                                                                </c:when>
                                                                <c:otherwise>
                                                                    <span class="shrink-0 rounded-lg bg-slate-200 px-3.5 py-2 text-xs font-semibold text-slate-500 cursor-not-allowed">
                                                                        Tạm khóa
                                                                    </span>
                                                                </c:otherwise>
                                                            </c:choose>
                                                        </div>
                                                    </div>
                                                </c:forEach>
                                            </div>
                                        </c:otherwise>
                                    </c:choose>
                                </div>
                            </div>
                        </article>
                    </c:forEach>
                </div>

                <!-- Trạng thái khi lọc tìm kiếm không có kết quả -->
                <div id="emptySearchState" class="hidden rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center">
                    <p class="text-sm font-medium text-slate-700">Không tìm thấy cơ sở hoặc sân/phòng nào phù hợp.</p>
                    <button type="button" id="resetSearchBtn"
                            class="mt-3 rounded-lg border border-slate-300 px-3.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100 transition cursor-pointer">
                        Xóa từ khóa tìm kiếm
                    </button>
                </div>
            </c:otherwise>
        </c:choose>
    </main>

    <!-- Modals quản lý cơ sở & sân/phòng (chỉ render cho ADMIN/OWNER) -->
    <c:if test="${canManageVenues}">
        <!-- Modal 1: Thêm cơ sở mới -->
        <div id="venueModal" class="hidden fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4 backdrop-blur-xs">
            <div class="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl border border-slate-200" role="dialog" aria-modal="true" aria-labelledby="venueModalTitle">
                <div class="mb-4 flex items-center justify-between">
                    <h2 id="venueModalTitle" class="text-lg font-bold text-slate-900">Thêm cơ sở mới</h2>
                    <button type="button" data-close-modal="venueModal"
                            class="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-700 transition cursor-pointer" aria-label="Đóng">
                        <svg class="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                            <path stroke-linecap="round" stroke-linejoin="round" d="M6 18L18 6M6 6l12 12" />
                        </svg>
                    </button>
                </div>

                <div id="venueFormAlert" class="hidden mb-4 rounded-lg border px-3.5 py-2.5 text-sm" role="alert"></div>

                <form id="createVenueForm" class="space-y-4">
                    <div>
                        <label for="venueName" class="mb-1.5 block text-sm font-medium text-slate-700">Tên cơ sở</label>
                        <input type="text" id="venueName" required placeholder="VD: Cụm sân Thể Thao Ba Đình"
                               class="w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm text-slate-900 focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-500/20">
                    </div>

                    <div>
                        <label for="venueAddress" class="mb-1.5 block text-sm font-medium text-slate-700">Địa chỉ</label>
                        <input type="text" id="venueAddress" required placeholder="VD: Số 10 Đội Cấn, Ba Đình, Hà Nội"
                               class="w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm text-slate-900 focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-500/20">
                    </div>

                    <div class="grid grid-cols-2 gap-3">
                        <div>
                            <label for="venueOpenTime" class="mb-1.5 block text-sm font-medium text-slate-700">Giờ mở cửa</label>
                            <input type="time" id="venueOpenTime" value="06:00" required
                                   class="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-500/20">
                        </div>
                        <div>
                            <label for="venueCloseTime" class="mb-1.5 block text-sm font-medium text-slate-700">Giờ đóng cửa</label>
                            <input type="time" id="venueCloseTime" value="22:00" required
                                   class="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-500/20">
                        </div>
                    </div>

                    <div class="flex items-center justify-end gap-2.5 pt-2">
                        <button type="button" data-close-modal="venueModal"
                                class="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100 transition cursor-pointer">
                            Hủy
                        </button>
                        <button type="submit" id="submitVenueBtn"
                                class="rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-60 transition cursor-pointer">
                            Lưu cơ sở
                        </button>
                    </div>
                </form>
            </div>
        </div>

        <!-- Modal 2: Thêm sân / phòng mới -->
        <div id="resourceModal" class="hidden fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4 backdrop-blur-xs">
            <div class="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl border border-slate-200" role="dialog" aria-modal="true" aria-labelledby="resourceModalTitle">
                <div class="mb-4 flex items-start justify-between gap-2">
                    <div>
                        <h2 id="resourceModalTitle" class="text-lg font-bold text-slate-900">Thêm sân / phòng mới</h2>
                        <p class="mt-0.5 text-xs text-slate-500">
                            Cơ sở: <span id="resourceVenueName" class="font-semibold text-slate-700"></span>
                        </p>
                    </div>
                    <button type="button" data-close-modal="resourceModal"
                            class="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-700 transition cursor-pointer" aria-label="Đóng">
                        <svg class="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                            <path stroke-linecap="round" stroke-linejoin="round" d="M6 18L18 6M6 6l12 12" />
                        </svg>
                    </button>
                </div>

                <div id="resourceFormAlert" class="hidden mb-4 rounded-lg border px-3.5 py-2.5 text-sm" role="alert"></div>

                <form id="createResourceForm" class="space-y-4">
                    <input type="hidden" id="resourceVenueId">

                    <div>
                        <label for="resourceName" class="mb-1.5 block text-sm font-medium text-slate-700">Tên sân / phòng</label>
                        <input type="text" id="resourceName" required placeholder="VD: Sân bóng 5 người - Sân C1"
                               class="w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm text-slate-900 focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-500/20">
                    </div>

                    <div>
                        <label for="resourcePrice" class="mb-1.5 block text-sm font-medium text-slate-700">Đơn giá mỗi giờ (VNĐ)</label>
                        <input type="number" id="resourcePrice" min="1000" step="1000" required placeholder="VD: 200000"
                               class="w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm text-slate-900 focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-500/20">
                    </div>

                    <div class="flex items-center justify-end gap-2.5 pt-2">
                        <button type="button" data-close-modal="resourceModal"
                                class="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100 transition cursor-pointer">
                            Hủy
                        </button>
                        <button type="submit" id="submitResourceBtn"
                                class="rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-60 transition cursor-pointer">
                            Lưu sân / phòng
                        </button>
                    </div>
                </form>
            </div>
        </div>
    </c:if>

    <!-- Footer -->
    <footer class="border-t border-slate-200 bg-white py-4 text-center text-xs text-slate-500">
        Booking System &mdash; Spring Boot 3 &bull; Real-time WebSocket
    </footer>

    <script src="${pageContext.request.contextPath}/static/js/venues.js"></script>
</body>
</html>
