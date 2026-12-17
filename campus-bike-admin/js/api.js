/**
 * 接口统一封装：token 注入、错误提示、登录态失效跳转
 */
var TOKEN_KEY = 'bike_admin_token';
var USER_KEY = 'bike_admin_user';

/**
 * 后端接口基础地址，由 js/config.js 提供
 */
var API_BASE = (window.API_BASE || 'http://localhost:8001').replace(/\/+$/, '');

/** 拼接后端接口/资源完整地址 */
function apiUrl(path) {
    if (!path) return API_BASE;
    if (/^(https?:)?\/\//.test(path)) return path;
    return API_BASE + (path.charAt(0) === '/' ? path : '/' + path);
}

/** 解析后端返回的相对资源地址（如 /uploads/xxx.jpg） */
function resolveUrl(url) {
    if (!url) return url;
    if (/^(https?:)?\/\//.test(url) || /^data:/.test(url)) return url;
    return apiUrl(url);
}

function getToken() {
    return localStorage.getItem(TOKEN_KEY) || '';
}

function setToken(token) {
    localStorage.setItem(TOKEN_KEY, token);
}

function clearToken() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
}

function getUserName() {
    return localStorage.getItem(USER_KEY) || '';
}

function setUserName(name) {
    localStorage.setItem(USER_KEY, name);
}

/**
 * 请求后端接口，自动携带 JWT
 * @param path 接口路径
 * @param method GET/POST/PUT/DELETE，默认 GET
 * @param body 请求体对象，GET 时传 undefined
 * @returns Promise<data> 仅返回 data 部分；非 200 会提示并 reject
 */
function api(path, method, body) {
    method = method || 'GET';
    var headers = {};
    if (getToken()) {
        headers['Authorization'] = 'Bearer ' + getToken();
    }
    if (body) {
        headers['Content-Type'] = 'application/json';
    }
    return fetch(apiUrl(path), {
        method: method,
        headers: headers,
        body: body ? JSON.stringify(body) : undefined
    }).then(function (r) {
        return r.json();
    }).then(function (json) {
        // 登录过期：清空登录态并回到登录页
        if (json.code === 401) {
            clearToken();
            location.replace('login.html');
            throw new Error('登录已过期');
        }
        if (json.code !== 200) {
            alert(json.msg || '操作失败');
            throw new Error(json.msg);
        }
        return json.data;
    });
}
