/**
 * 公共函数：菜单渲染、模块切换、表格与转义、登录校验与登出
 * 各业务模块在 window.views 上注册自己的渲染函数
 */
var state = {
    tab: 'dashboard',
    /** 当前正在编辑的记录 ID，null 表示未处于编辑态 */
    editBikeId: null,
    editStationId: null,
    /** 当前查看的申诉详情 ID，null 表示列表态 */
    appealDetailId: null
};

var TABS = [
    { key: 'dashboard', name: '数据看板' },
    { key: 'users', name: '账号管理' },
    { key: 'bikes', name: '车辆管理' },
    { key: 'stations', name: '站点管理' },
    { key: 'orders', name: '订单管理' },
    { key: 'appeals', name: '订单申诉' },
    { key: 'wallet', name: '钱包流水' },
    { key: 'dispatch', name: '调度任务' },
    { key: 'smart', name: '调度建议' },
    { key: 'parking', name: '电子围栏' },
    { key: 'repairs', name: '运维工单' }
];

/** HTML 转义，防止用户输入破坏页面结构 */
function esc(value) {
    if (value === null || value === undefined) return '';
    return String(value).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
}

/** 表格渲染，rows 为空时显示空态 */
function tableHtml(headers, rows) {
    if (!rows.length) return '<div class="empty">暂无数据</div>';
    var head = headers.map(function (h) { return '<th>' + h + '</th>'; }).join('');
    var bodyHtml = rows.map(function (row) {
        return '<tr>' + row.map(function (cell) { return '<td>' + cell + '</td>'; }).join('') + '</tr>';
    }).join('');
    return '<table><thead><tr>' + head + '</tr></thead><tbody>' + bodyHtml + '</tbody></table>';
}

function renderNav() {
    document.getElementById('nav').innerHTML = TABS.map(function (t) {
        return '<button class="' + (state.tab === t.key ? 'active' : '')
            + '" onclick="switchTab(\'' + t.key + '\')">' + t.name + '</button>';
    }).join('');
}

function switchTab(key) {
    state.tab = key;
    // 切换菜单时退出编辑态，避免表单残留
    state.editBikeId = null;
    state.editStationId = null;
    state.appealDetailId = null;
    renderNav();
    render();
}

/** 渲染当前模块，业务模块的渲染函数注册在 window.views 上 */
function render() {
    var content = document.getElementById('content');
    var view = (window.views || {})[state.tab];
    if (!view) {
        content.innerHTML = '<div class="card"><div class="empty">模块未加载</div></div>';
        return;
    }
    content.innerHTML = '<div class="card"><div class="empty">加载中...</div></div>';
    window.pendingAfterRender = null;
    view().then(function (html) {
        content.innerHTML = html;
        var after = window.pendingAfterRender;
        window.pendingAfterRender = null;
        if (typeof after === 'function') {
            try { after(); } catch (e) { console.error(e); }
        }
    }).catch(function () {
        window.pendingAfterRender = null;
        content.innerHTML = '<div class="card"><div class="empty">加载失败</div></div>';
    });
}

function doLogout() {
    clearToken();
    location.replace('login.html');
}

/** 入口：校验登录态，未登录跳回登录页 */
function initApp() {
    if (!getToken()) {
        location.replace('login.html');
        return;
    }
    document.getElementById('adminName').textContent = getUserName() + '（管理员）';
    renderNav();
    render();
}
