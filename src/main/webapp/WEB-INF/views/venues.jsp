<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Danh sách Cơ sở & Sân / Phòng - Booking System</title>
    <link rel="stylesheet" href="../../static/css/output.css">
</head>
<body class="min-h-screen bg-slate-50 font-sans text-slate-800 antialiased flex flex-col">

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

        <!-- Tiêu đề + Ô tìm kiếm -->
        <section class="mb-8 flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
            <div>
                <h1 class="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
                    Chọn cơ sở & khung giờ đặt lịch
                </h1>
                <p class="mt-1 text-sm text-slate-500">
                    Xem danh sách địa điểm, chọn sân hoặc phòng trống và giữ chỗ theo thời gian thực.
                </p>
            </div>

            <div class="relative w-full md:w-80">
                <svg class="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400"
                     fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                    <path stroke-linecap="round" stroke-linejoin="round"
                          d="M21 21l-4.35-4.35M17 11a6 6 0 11-12 0 6 6 0 0112 0z" />
                </svg>
                <input type="text" id="venueSearchInput"
                       placeholder="Tìm tên cơ sở, địa chỉ, loại sân..."
                       class="w-full rounded-xl border border-slate-300 bg-white py-2.5 pl-10 pr-4 text-sm text-slate-900 placeholder:text-slate-400 shadow-xs focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-500/20 transition">
            </div>
        </section>

        <!-- Danh sách cơ sở (Venues) -->
        <c:choose>
            <c:when test="${empty venues}">
                <div class="rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center">
                    <p class="text-base font-semibold text-slate-700">Chưa có cơ sở nào được mở đặt lịch</p>
                    <p class="mt-1 text-sm text-slate-500">Vui lòng thêm dữ liệu vào bảng venues hoặc quay lại sau.</p>
                </div>
            </c:when>

            <c:otherwise>
                <div id="venuesGrid" class="grid grid-cols-1 gap-6 lg:grid-cols-2">
                    <c:forEach var="venue" items="${venues}">
                        <c:set var="venueResources" value="${resourcesByVenueId[venue.venueId]}" />

                        <article class="venue-card flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-6 shadow-sm hover:shadow-md transition"
                                 data-search="${venue.name} ${venue.address} ${venue.description}">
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
                                    </div>

                                    <span class="shrink-0 rounded-full bg-blue-50 px-2.5 py-1 text-xs font-semibold text-blue-700">
                                        ${not empty venueResources ? venueResources.size() : 0} sân / phòng
                                    </span>
                                </div>

                                <c:if test="${not empty venue.description}">
                                    <p class="mt-3 text-sm leading-relaxed text-slate-600">
                                        <c:out value="${venue.description}" />
                                    </p>
                                </c:if>

                                <!-- Danh sách sân/phòng (Resources) thuộc Venue -->
                                <div class="mt-5 border-t border-slate-100 pt-4">
                                    <h3 class="mb-3 text-xs font-semibold uppercase tracking-wider text-slate-400">
                                        Danh sách sân / phòng
                                    </h3>

                                    <c:choose>
                                        <c:when test="${empty venueResources}">
                                            <p class="rounded-xl bg-slate-50 px-3.5 py-3 text-sm text-slate-500">
                                                Cơ sở này hiện chưa có sân hoặc phòng nào.
                                            </p>
                                        </c:when>
                                        <c:otherwise>
                                            <div class="space-y-2.5">
                                                <c:forEach var="res" items="${venueResources}">
                                                    <div class="resource-item flex items-center justify-between gap-3 rounded-xl border border-slate-200/80 bg-slate-50/70 px-4 py-3 hover:border-blue-300 hover:bg-blue-50/30 transition"
                                                         data-resource-name="${res.name} ${res.type}">
                                                        <div class="min-w-0">
                                                            <div class="flex flex-wrap items-center gap-2">
                                                                <span class="truncate text-sm font-semibold text-slate-900">
                                                                    <c:out value="${res.name}" />
                                                                </span>
                                                                <c:if test="${not empty res.type}">
                                                                    <span class="rounded-md bg-slate-200/80 px-2 py-0.5 text-xs font-medium text-slate-700">
                                                                        <c:out value="${res.type}" />
                                                                    </span>
                                                                </c:if>
                                                            </div>
                                                            <p class="mt-0.5 text-xs font-medium text-emerald-700">
                                                                <fmt:formatNumber value="${res.pricePerHour}" type="number" groupingUsed="true" /> đ / giờ
                                                            </p>
                                                        </div>

                                                        <a href="${pageContext.request.contextPath}/bookings/${res.resourceId}"
                                                           class="shrink-0 rounded-lg bg-blue-600 px-3.5 py-2 text-xs font-semibold text-white shadow-xs hover:bg-blue-700 transition">
                                                            Đặt lịch &rarr;
                                                        </a>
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

    <!-- Footer -->
    <footer class="border-t border-slate-200 bg-white py-4 text-center text-xs text-slate-500">
        Booking System &mdash; Spring Boot 3 &bull; Real-time WebSocket
    </footer>

    <script>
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
    </script>
</body>
</html>