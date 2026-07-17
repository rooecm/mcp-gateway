// CSRF Token 读取（从 meta 标签）
function getCsrfToken() {
    const token = document.querySelector('meta[name="_csrf"]');
    const header = document.querySelector('meta[name="_csrf_header"]');
    return token ? { token: token.content, header: header.content } : null;
}

// AJAX 请求封装
async function apiRequest(url, method, body) {
    const csrf = getCsrfToken();
    const headers = { 'Content-Type': 'application/json' };
    if (csrf) headers[csrf.header] = csrf.token;
    const response = await fetch(url, { method, headers, body: JSON.stringify(body) });
    return response;
}

// 工具创建表单的协议切换
// 同时禁用隐藏区域内的表单字段，防止同名字段（如 endpoint、backendAuthType）
// 被同时提交导致后端取到错误的值
document.addEventListener('DOMContentLoaded', function() {
    const protocolSelect = document.getElementById('protocol');
    if (protocolSelect) {
        protocolSelect.addEventListener('change', function() {
            var isHttp = this.value === 'HTTP';
            document.querySelectorAll('.http-field').forEach(function(f) {
                f.style.display = isHttp ? '' : 'none';
                f.querySelectorAll('input, select, textarea').forEach(function(input) {
                    input.disabled = !isHttp;
                });
            });
            document.querySelectorAll('.mcp-native-field').forEach(function(f) {
                f.style.display = isHttp ? 'none' : '';
                f.querySelectorAll('input, select, textarea').forEach(function(input) {
                    input.disabled = isHttp;
                });
            });
        });
        protocolSelect.dispatchEvent(new Event('change'));
    }
});
