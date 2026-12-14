/**
 * 订单申诉：列表 → 证据详情 → 三档裁决（驳回 / 退全款 / 退部分）
 * 退款会真实落钱包流水，订单状态同步为「已退款」
 */
window.views = window.views || {};

var APPEAL_REASON = { 1: '计费异常', 2: '关锁异常', 3: '围栏误判', 4: '车辆故障', 5: '其他' };
var APPEAL_STATUS = {
    0: '<span class="tag warn">待处理</span>',
    1: '<span class="tag ok">已通过</span>',
    2: '<span class="tag gray">已驳回</span>'
};

function appealReasonText(t) { return APPEAL_REASON[t] || '其他'; }

function appealTime(s) {
    return s ? esc(String(s).replace('T', ' ').substring(0, 19)) : '-';
}

/** 金额统一保留两位小数，避免 1.5 / 1 这种展示 */
function appealMoney(v) {
    if (v === null || v === undefined || v === '') return '-';
    var n = Number(v);
    return isNaN(n) ? ('¥' + v) : ('¥' + n.toFixed(2));
}

/** Haversine 距离（米），与后端 GeoUtils 一致 */
function appealDistance(lng1, lat1, lng2, lat2) {
    var R = 6371393;
    var rad = function (d) { return d * Math.PI / 180; };
    var dLat = rad(lat2 - lat1);
    var dLng = rad(lng2 - lng1);
    var a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
        + Math.cos(rad(lat1)) * Math.cos(rad(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
    return 2 * R * Math.asin(Math.sqrt(a));
}

window.views.appeals = function () {
    if (state.appealDetailId) {
        return renderAppealDetail(state.appealDetailId);
    }
    return renderAppealList();
};

/** 列表：订单/用户、原因/说明、状态、退款/时间、处理入口 */
function renderAppealList() {
    return api('/api/appeals?pageNum=1&pageSize=50').then(function (page) {
        var rows = (page.records || []).map(function (a) {
            var action = '<button class="small" onclick="openAppealDetail(' + a.id + ')">'
                + (a.status === 0 ? '处理' : '查看') + '</button>';
            var orderCell = '<div class="nowrap"><strong>#' + a.orderId + '</strong></div>'
                + '<div class="ap-sub">用户 #' + a.userId + ' · 申诉 #' + a.id + '</div>';
            var reasonCell = '<div class="nowrap"><span class="tag">' + appealReasonText(a.reasonType) + '</span></div>'
                + '<div class="ap-desc">' + esc(a.reason || '-') + '</div>';
            var refundCell = '<div class="nowrap">' + appealMoney(a.refundAmount) + '</div>'
                + '<div class="ap-sub">' + appealTime(a.createTime) + '</div>';
            return [orderCell, reasonCell, APPEAL_STATUS[a.status] || '-', refundCell, action];
        });
        return '<div class="card"><h3>订单申诉（共 ' + page.total + ' 条）</h3>'
            + '<div class="ap-table">'
            + tableHtml(['订单 / 用户', '原因 / 说明', '状态', '退款 / 提交时间', '操作'], rows)
            + '</div></div>';
    });
}

function openAppealDetail(id) {
    state.appealDetailId = id;
    render();
}

function closeAppealDetail() {
    state.appealDetailId = null;
    render();
}

/** 证据详情：订单完整时序 + 围栏判定 + 裁决表单 */
function renderAppealDetail(id) {
    return Promise.all([
        api('/api/appeals/' + id),
        api('/api/stations/all')
    ]).then(function (res) {
        var appeal = res[0];
        var stations = res[1] || [];
        return api('/api/orders/' + appeal.orderId).then(function (order) {
            return buildAppealDetailHtml(appeal, order, stations);
        });
    });
}

function buildAppealDetailHtml(appeal, order, stations) {
    var nameMap = {};
    (stations || []).forEach(function (s) { nameMap[s.id] = s; });

    var startStation = nameMap[order.startStationId];
    var endStation = nameMap[order.endStationId];
    var startName = startStation ? startStation.name : ('站点' + order.startStationId);
    var endName = endStation ? endStation.name : (order.endStationId ? ('站点' + order.endStationId) : '未还车');

    // 围栏判定：用还车坐标到还车站点的距离对比围栏半径
    var fenceHtml = '<span class="tag gray">无还车坐标</span>';
    if (order.endStationId && order.endLongitude != null && order.endLatitude != null && endStation) {
        var radius = endStation.fenceRadius || 100;
        var d = appealDistance(Number(order.endLongitude), Number(order.endLatitude),
            Number(endStation.longitude), Number(endStation.latitude));
        var inside = d <= radius;
        fenceHtml = (inside
            ? '<span class="tag ok">围栏内</span>'
            : '<span class="tag warn">超出围栏</span>')
            + ' 距离 ' + Math.round(d) + ' 米 / 半径 ' + radius + ' 米';
    }

    var coord = function (lng, lat) {
        return (lng == null || lat == null) ? '-' : (Number(lng).toFixed(6) + ', ' + Number(lat).toFixed(6));
    };

    var timeline = [
        ['订单号', esc(order.orderNo || '-')],
        ['用户 / 车辆', order.userId + ' / ' + (order.bikeId == null ? '-' : order.bikeId)],
        ['取车站点', esc(startName)],
        ['取车坐标', coord(order.startLongitude, order.startLatitude)],
        ['开锁时间', appealTime(order.startTime)],
        ['还车站点', esc(endName)],
        ['还车坐标', coord(order.endLongitude, order.endLatitude)],
        ['关锁时间', appealTime(order.endTime)],
        ['骑行时长 / 金额', (order.duration || 0) + ' 分钟 / ' + appealMoney(order.amount)],
        ['围栏判定', fenceHtml]
    ];
    var timelineRows = timeline.map(function (r) {
        return '<tr><td style="width:180px;color:#64748b">' + r[0] + '</td><td>' + r[1] + '</td></tr>';
    }).join('');

    var imageHtml = '';
    if (appeal.image) {
        var src = /^https?:\/\//.test(appeal.image) ? appeal.image : appeal.image;
        imageHtml = '<div style="margin-top:8px"><div style="color:#64748b;margin-bottom:4px">用户上传照片</div>'
            + '<a href="' + esc(src) + '" target="_blank"><img src="' + esc(src)
            + '" style="max-width:260px;border-radius:6px;border:1px solid #e2e8f0"></a></div>';
    }

    var appealInfo = '<table><tbody>'
        + '<tr><td style="width:180px;color:#64748b">申诉原因</td><td>' + appealReasonText(appeal.reasonType) + '</td></tr>'
        + '<tr><td style="color:#64748b">问题说明</td><td>' + esc(appeal.reason || '-') + '</td></tr>'
        + '<tr><td style="color:#64748b">提交时间</td><td>' + appealTime(appeal.createTime) + '</td></tr>'
        + '<tr><td style="color:#64748b">当前状态</td><td>' + (APPEAL_STATUS[appeal.status] || '-') + '</td></tr>'
        + '</tbody></table>' + imageHtml;

    var decisionHtml = '';
    if (appeal.status === 0) {
        decisionHtml = '<div class="card"><h3>裁决</h3>'
            + '<div style="margin-bottom:10px;color:#64748b">处理说明（可选）</div>'
            + '<textarea id="handleNote" style="width:100%;min-height:70px;padding:8px;border:1px solid #cbd5e1;border-radius:6px" '
            + 'placeholder="例如：已核实计费无误，退款 1 元"></textarea>'
            + '<div style="margin-top:12px">'
            + '<span style="color:#64748b;margin-right:6px">部分退款金额 ¥</span>'
            + '<input id="refundAmount" type="number" min="0" step="0.01" style="width:110px;padding:6px;border:1px solid #cbd5e1;border-radius:6px">'
            + '</div>'
            + '<div style="margin-top:14px">'
            + '<button class="small danger" onclick="handleAppealReject(' + appeal.id + ')">驳回</button> '
            + '<button class="small success" onclick="handleAppealFull(' + appeal.id + ')">退全款 ' + appealMoney(order.amount) + '</button> '
            + '<button class="small" onclick="handleAppealPartial(' + appeal.id + ')">按金额退部分</button>'
            + '</div></div>';
    } else {
        decisionHtml = '<div class="card"><h3>处理结果</h3>'
            + '<div>状态：' + (APPEAL_STATUS[appeal.status] || '-') + '</div>'
            + '<div style="margin-top:6px">退款金额：' + appealMoney(appeal.refundAmount) + '</div>'
            + '<div style="margin-top:6px">处理说明：' + esc(appeal.handleResult || '-') + '</div>'
            + '<div style="margin-top:6px">处理人 ID：' + (appeal.handlerId == null ? '-' : appeal.handlerId) + '</div>'
            + '</div>';
    }

    return '<div class="card">'
        + '<button class="small" style="margin-bottom:10px" onclick="closeAppealDetail()">← 返回列表</button>'
        + '<h3>申诉证据 · 订单 #' + order.id + '</h3>'
        + '<table><tbody>' + timelineRows + '</tbody></table>'
        + '</div>'
        + '<div class="card"><h3>申诉内容</h3>' + appealInfo + '</div>'
        + decisionHtml;
}

function getHandleNote() {
    var el = document.getElementById('handleNote');
    return el ? el.value.trim() : '';
}

function doHandleAppeal(id, body) {
    api('/api/appeals/' + id + '/handle', 'PUT', body)
        .then(function () {
            alert('处理成功');
            state.appealDetailId = null;
            render();
        })
        .catch(function () { });
}

function handleAppealReject(id) {
    if (!confirm('确认驳回该申诉？')) return;
    doHandleAppeal(id, { decision: 1, handleResult: getHandleNote() || '申诉理由不充分，予以驳回' });
}

function handleAppealFull(id) {
    if (!confirm('确认退还订单全额？')) return;
    doHandleAppeal(id, { decision: 2, handleResult: getHandleNote() || '申诉通过，全额退款' });
}

function handleAppealPartial(id) {
    var el = document.getElementById('refundAmount');
    var amount = el ? parseFloat(el.value) : NaN;
    if (!(amount > 0)) {
        alert('请先填写有效的部分退款金额');
        return;
    }
    if (!confirm('确认部分退款 ¥' + amount.toFixed(2) + '？')) return;
    doHandleAppeal(id, {
        decision: 3,
        refundAmount: amount,
        handleResult: getHandleNote() || '申诉通过，部分退款'
    });
}
