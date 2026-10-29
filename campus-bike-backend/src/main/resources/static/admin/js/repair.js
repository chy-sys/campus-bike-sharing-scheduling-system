/**
 * 运维工单：报修工单列表、受理、办结（已修复 / 无法修复）
 */
window.views = window.views || {};

window.views.repairs = function () {
    return api('/api/repairs?pageNum=1&pageSize=50').then(function (page) {
        var faultNames = { 1: '刹车失灵', 2: '轮胎损坏', 3: '链条故障', 4: '电量不足', 5: '其他' };
        var rows = page.records.map(function (r) {
            var statusText = r.status === 0 ? '<span class="tag gray">待处理</span>'
                : r.status === 1 ? '<span class="tag warn">处理中</span>'
                    : r.status === 2 ? '<span class="tag ok">已修复</span>'
                        : '<span class="tag gray">无法修复</span>';
            var action = '';
            if (r.status === 0) {
                action = '<button class="small" onclick="repairAssign(' + r.id + ')">受理</button>';
            } else if (r.status === 1) {
                action = '<button class="small success" onclick="repairFinish(' + r.id + ',true)">标记已修复</button> '
                    + '<button class="small danger" onclick="repairFinish(' + r.id + ',false)">无法修复</button>';
            } else {
                action = '-';
            }
            var img = r.images
                ? '<a href="' + esc(r.images) + '" target="_blank">查看照片</a>'
                : '-';
            return [
                '#' + r.id, r.bikeId, faultNames[r.faultType] || '其他',
                esc(r.description || ''), statusText, img,
                esc((r.createTime || '').replace('T', ' ').substring(0, 19)),
                action
            ];
        });
        return '<div class="card"><h3>报修工单（共 ' + page.total + ' 个）</h3>'
            + tableHtml(['工单', '车辆ID', '故障类型', '描述', '状态', '照片', '提交时间', '操作'], rows)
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
