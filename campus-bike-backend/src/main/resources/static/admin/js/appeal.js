/**
 * 订单申诉：审核通过后自动向用户钱包退款
 */
window.views = window.views || {};

window.views.appeals = function () {
    return api('/api/appeals?pageNum=1&pageSize=50').then(function (page) {
        var statusMap = {
            0: '<span class="tag warn">待处理</span>',
            1: '<span class="tag ok">已通过</span>',
            2: '<span class="tag gray">已驳回</span>'
        };
        var rows = (page.records || []).map(function (a) {
            var action = a.status === 0
                ? '<button class="small success" onclick="handleAppeal(' + a.id + ',true)">通过并退款</button> '
                  + '<button class="small danger" onclick="handleAppeal(' + a.id + ',false)">驳回</button>'
                : '-';
            return [
                '#' + a.id, a.orderId, a.userId, esc(a.reason || ''),
                statusMap[a.status] || '-', esc(a.handleResult || '-'),
                esc((a.createTime || '').replace('T', ' ').substring(0, 19)), action
            ];
        });
        return '<div class="card"><h3>订单申诉（共 ' + page.total + ' 条）</h3>'
            + tableHtml(['申诉ID', '订单ID', '用户ID', '申诉理由', '状态', '处理结果', '提交时间', '操作'], rows)
            + '</div>';
    });
};

function handleAppeal(id, approve) {
    var result = approve ? '审核通过，已按订单金额退款' : '申诉理由不充分，予以驳回';
    api('/api/appeals/' + id + '/handle', 'PUT', { approve: approve, handleResult: result })
        .then(function () { alert('处理成功'); render(); })
        .catch(function () { });
}
