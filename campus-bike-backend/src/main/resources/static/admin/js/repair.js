/**
 * 运维工单：故障分级、超时预警、受理、办结与用户评价展示
 */
window.views = window.views || {};

window.views.repairs = function () {
    return Promise.all([
        api('/api/repairs?pageNum=1&pageSize=100'),
        api('/api/repairs/overdue')
    ]).then(function (result) {
        var page = result[0];
        var overdue = result[1] || [];
        var faultNames = { 1: '刹车失灵', 2: '轮胎损坏', 3: '链条故障', 4: '电量不足', 5: '其他' };
        var rows = (page.records || []).map(function (r) {
            var statusText = r.status === 0 ? '<span class="tag gray">待处理</span>'
                : r.status === 1 ? '<span class="tag warn">处理中</span>'
                    : r.status === 2 ? '<span class="tag ok">已修复</span>'
                        : '<span class="tag gray">无法修复</span>';
            var priority = r.priorityLevel === 2 ? '<span class="tag warn">紧急</span>' : '<span class="tag">一般</span>';
            var deadline = r.deadlineAt ? esc(String(r.deadlineAt).replace('T', ' ').substring(0, 19)) : '-';
            var isOverdue = overdue.some(function (o) { return o.id === r.id; });
            if (isOverdue) deadline = '<span class="tag warn">超时 ' + deadline + '</span>';
            var rating = r.ratingScore ? r.ratingScore + ' 分' : '-';
            var auto = r.autoAssigned === 1 ? '<span class="tag">自动派单</span>' : '人工';
            var action = '';
            if (r.status === 0) {
                action = '<button class="small" onclick="repairAssign(' + r.id + ')">受理</button>';
            } else if (r.status === 1) {
                action = '<button class="small success" onclick="repairFinish(' + r.id + ',true)">标记已修复</button> '
                    + '<button class="small danger" onclick="repairFinish(' + r.id + ',false)">无法修复</button>';
            } else {
                action = '-';
            }
            return [
                '#' + r.id, r.bikeId, faultNames[r.faultType] || '其他', priority,
                esc(r.description || ''), statusText, auto, deadline, rating, action
            ];
        });
        var stats = '<div class="stats">'
            + '<div class="stat"><div class="label">工单总数</div><div class="value">' + page.total + '</div></div>'
            + '<div class="stat"><div class="label">超时预警</div><div class="value">' + overdue.length + '</div></div>'
            + '</div>';
        return stats + '<div class="card"><h3>报修工单（共 ' + page.total + ' 个）</h3>'
            + tableHtml(['工单', '车辆ID', '故障类型', '级别', '描述', '状态', '派单', '截止时间', '评价', '操作'], rows)
            + '</div>';
    });
};

function repairAssign(id) {
    api('/api/repairs/' + id + '/assign', 'PUT').then(function () { render(); }).catch(function () { });
}

function repairFinish(id, fixed) {
    api('/api/repairs/' + id + '/finish', 'PUT', {
        fixed: fixed,
        handleResult: fixed ? '现场检修完成，车辆恢复可用' : '车辆损坏严重，无法修复'
    }).then(function () { render(); }).catch(function () { });
}
