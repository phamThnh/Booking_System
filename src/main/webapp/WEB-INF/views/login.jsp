<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Đăng nhập & Đăng ký - Booking System</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/static/css/output.css">
</head>
<body class="min-h-screen bg-slate-100 font-sans text-slate-800 antialiased flex items-center justify-center p-4">

    <main class="w-full max-w-md bg-white rounded-2xl shadow-lg border border-slate-200 overflow-hidden">
        <!-- Header -->
        <div class="px-6 pt-8 pb-5 text-center">
            <div class="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-xl bg-blue-600 text-white shadow-sm">
                <svg class="h-6 w-6" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                    <path stroke-linecap="round" stroke-linejoin="round"
                          d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z" />
                </svg>
            </div>
            <h1 class="text-2xl font-bold tracking-tight text-slate-900">Hệ thống Đặt lịch</h1>
            <p class="mt-1 text-sm text-slate-500">Đăng nhập hoặc tạo tài khoản để đặt sân, phòng</p>
        </div>

        <!-- Tabs chuyển đổi -->
        <div class="mx-6 mb-6 grid grid-cols-2 rounded-xl bg-slate-100 p-1" role="tablist">
            <button id="login-tab" type="button" role="tab" aria-selected="true" aria-controls="login-pane"
                    class="rounded-lg py-2 text-sm font-semibold transition-all duration-150 cursor-pointer bg-white text-blue-600 shadow-sm">
                Đăng nhập
            </button>
            <button id="register-tab" type="button" role="tab" aria-selected="false" aria-controls="register-pane"
                    class="rounded-lg py-2 text-sm font-semibold transition-all duration-150 cursor-pointer text-slate-600 hover:text-slate-900">
                Đăng ký
            </button>
        </div>

        <div class="px-6 pb-8">
            <!-- TAB 1: ĐĂNG NHẬP (Spring Security formLogin) -->
            <section id="login-pane" role="tabpanel" aria-labelledby="login-tab">
                <c:if test="${param.error != null}">
                    <div class="mb-4 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700" role="alert">
                        Email hoặc mật khẩu không chính xác.
                    </div>
                </c:if>

                <c:if test="${param.logout != null}">
                    <div class="mb-4 rounded-lg border border-blue-200 bg-blue-50 px-4 py-3 text-sm text-blue-700" role="alert">
                        Bạn đã đăng xuất thành công.
                    </div>
                </c:if>

                <div id="registerSuccessAlert"
                     class="hidden mb-4 rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700"
                     role="alert"></div>

                <form method="post" action="${pageContext.request.contextPath}/login" class="space-y-4">
                    <c:if test="${not empty _csrf}">
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
                    </c:if>

                    <div>
                        <label for="loginEmail" class="block text-sm font-medium text-slate-700 mb-1.5">Email</label>
                        <input type="email" id="loginEmail" name="email" placeholder="example@email.com"
                               required autofocus
                               class="w-full rounded-lg border border-slate-300 bg-white px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-500/20 transition">
                    </div>

                    <div>
                        <label for="loginPassword" class="block text-sm font-medium text-slate-700 mb-1.5">Mật khẩu</label>
                        <input type="password" id="loginPassword" name="password" placeholder="Nhập mật khẩu"
                               required
                               class="w-full rounded-lg border border-slate-300 bg-white px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-500/20 transition">
                    </div>

                    <button type="submit"
                            class="w-full rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-blue-700 focus:outline-none focus:ring-2 focus:ring-blue-500/50 transition cursor-pointer">
                        Đăng nhập
                    </button>
                </form>
            </section>

            <!-- TAB 2: ĐĂNG KÝ (Fetch JSON tới AuthController) -->
            <section id="register-pane" role="tabpanel" aria-labelledby="register-tab" class="hidden">
                <div id="registerAlert" class="hidden mb-4 rounded-lg px-4 py-3 text-sm" role="alert"></div>

                <form id="registerForm" novalidate class="space-y-4">
                    <div>
                        <label for="regFullName" class="block text-sm font-medium text-slate-700 mb-1.5">Họ và tên</label>
                        <input type="text" id="regFullName" placeholder="Nguyễn Văn A" required
                               class="w-full rounded-lg border border-slate-300 bg-white px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-500/20 transition">
                    </div>

                    <div>
                        <label for="regEmail" class="block text-sm font-medium text-slate-700 mb-1.5">Email</label>
                        <input type="email" id="regEmail" placeholder="example@email.com" required
                               class="w-full rounded-lg border border-slate-300 bg-white px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-500/20 transition">
                    </div>

                    <div>
                        <label for="regPassword" class="block text-sm font-medium text-slate-700 mb-1.5">Mật khẩu</label>
                        <input type="password" id="regPassword" placeholder="Tối thiểu 6 ký tự" required
                               class="w-full rounded-lg border border-slate-300 bg-white px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-500/20 transition">
                    </div>

                    <div>
                        <label for="regConfirmPassword" class="block text-sm font-medium text-slate-700 mb-1.5">Xác nhận mật khẩu</label>
                        <input type="password" id="regConfirmPassword" placeholder="Nhập lại mật khẩu" required
                               class="w-full rounded-lg border border-slate-300 bg-white px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-500/20 transition">
                    </div>

                    <button type="submit" id="registerBtn"
                            class="w-full rounded-lg bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-emerald-700 focus:outline-none focus:ring-2 focus:ring-emerald-500/50 disabled:cursor-not-allowed disabled:opacity-60 transition cursor-pointer">
                        Tạo tài khoản
                    </button>
                </form>
            </section>

            <!-- Quay lại danh sách cơ sở -->
            <div class="mt-6 text-center">
                <a href="${pageContext.request.contextPath}/venues"
                   class="text-sm font-medium text-slate-500 hover:text-blue-600 transition">
                    &larr; Quay lại danh sách sân / phòng
                </a>
            </div>
        </div>
    </main>

    <script>
        // Dùng cộng chuỗi (+) thay vì template literal để tránh Jasper hiểu nhầm biến EL phía server
        const ctx = '${pageContext.request.contextPath}';

        const loginTab = document.getElementById('login-tab');
        const registerTab = document.getElementById('register-tab');
        const loginPane = document.getElementById('login-pane');
        const registerPane = document.getElementById('register-pane');

        const registerForm = document.getElementById('registerForm');
        const registerAlert = document.getElementById('registerAlert');
        const registerBtn = document.getElementById('registerBtn');
        const registerSuccessAlert = document.getElementById('registerSuccessAlert');

        // Khai báo trọn vẹn tên class tĩnh để Tailwind CLI quét đầy đủ vào output.css
        const TAB_ACTIVE_CLASSES = ['bg-white', 'text-blue-600', 'shadow-sm'];
        const TAB_INACTIVE_CLASSES = ['text-slate-600', 'hover:text-slate-900'];

        const ALERT_BASE = 'mb-4 rounded-lg border px-4 py-3 text-sm';
        const ALERT_STYLES = {
            danger: ALERT_BASE + ' border-red-200 bg-red-50 text-red-700',
            success: ALERT_BASE + ' border-emerald-200 bg-emerald-50 text-emerald-700'
        };

        function setTabActive(tabEl, isActive) {
            tabEl.setAttribute('aria-selected', isActive ? 'true' : 'false');
            if (isActive) {
                tabEl.classList.remove(...TAB_INACTIVE_CLASSES);
                tabEl.classList.add(...TAB_ACTIVE_CLASSES);
            } else {
                tabEl.classList.remove(...TAB_ACTIVE_CLASSES);
                tabEl.classList.add(...TAB_INACTIVE_CLASSES);
            }
        }

        function switchTab(target) {
            const isLogin = target === 'login';
            loginPane.classList.toggle('hidden', !isLogin);
            registerPane.classList.toggle('hidden', isLogin);
            setTabActive(loginTab, isLogin);
            setTabActive(registerTab, !isLogin);

            if (!isLogin) {
                registerSuccessAlert.classList.add('hidden');
            }
        }

        loginTab.addEventListener('click', function () {
            switchTab('login');
        });
        registerTab.addEventListener('click', function () {
            switchTab('register');
        });

        function showAlert(el, type, message) {
            el.className = ALERT_STYLES[type] || ALERT_STYLES.danger;
            el.textContent = message;
        }

        function extractErrorMessage(data) {
            if (data && data.message) return data.message;
            if (data && data.errors) {
                if (typeof data.errors === 'object') {
                    return Object.values(data.errors).join(' | ');
                }
                return String(data.errors);
            }
            return 'Đăng ký thất bại. Vui lòng kiểm tra lại thông tin.';
        }

        registerForm.addEventListener('submit', async function (e) {
            e.preventDefault();
            registerAlert.classList.add('hidden');

            const payload = {
                fullName: document.getElementById('regFullName').value.trim(),
                email: document.getElementById('regEmail').value.trim(),
                password: document.getElementById('regPassword').value,
                confirmPassword: document.getElementById('regConfirmPassword').value
            };

            if (!payload.fullName || !payload.email || !payload.password || !payload.confirmPassword) {
                showAlert(registerAlert, 'danger', 'Vui lòng nhập đầy đủ các trường thông tin.');
                return;
            }
            if (payload.password !== payload.confirmPassword) {
                showAlert(registerAlert, 'danger', 'Mật khẩu xác nhận không chính xác.');
                return;
            }

            registerBtn.disabled = true;
            registerBtn.textContent = 'Đang tạo tài khoản...';

            try {
                const res = await fetch(ctx + '/api/v1/auth/register', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(payload)
                });
                const data = await res.json().catch(function () { return {}; });

                if (res.ok && data.success) {
                    registerForm.reset();
                    document.getElementById('loginEmail').value = payload.email;
                    document.getElementById('loginPassword').value = '';
                    showAlert(registerSuccessAlert, 'success', data.message || 'Đăng ký thành công. Vui lòng đăng nhập.');
                    switchTab('login');
                    document.getElementById('loginPassword').focus();
                } else {
                    showAlert(registerAlert, 'danger', extractErrorMessage(data));
                }
            } catch (err) {
                showAlert(registerAlert, 'danger', 'Không thể kết nối tới máy chủ. Vui lòng thử lại.');
            } finally {
                registerBtn.disabled = false;
                registerBtn.textContent = 'Tạo tài khoản';
            }
        });
    </script>
</body>
</html>
