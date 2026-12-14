/**
 * 订单管理：骑行订单查询
 * 结算在还车时由服务端自动完成（扣减虚拟账户余额），后台仅做查询展示
 */
window.views = window.views || {};

window.views.orders = function () {
    return api('/api/orders?pageNum=1&pageSize=50').then(function (page) {
        var rows = page.records.map(function (o) {
            var statusText = o.status === 0 ? '<span class="tag">骑行中</span>'
                : o.status === 1 ? '<span class="tag ok">已完成</span>'
                    : o.status === 3 ? '<span class="tag warn">待支付</span>'
                    : '<span class="tag gray">已取消</span>';
            return [
                esc(o.orderNo), o.userId, o.bikeId,
                o.startStationId + ' → ' + (o.endStationId || '-'),
                statusText,
                (o.duration || 0) + ' 分钟',
                '¥' + (o.amount === null ? '0.00' : o.amount),
                esc((o.startTime || '').replace('T', ' ').substring(0, 19))
            ];
        });
        return '<div class="card"><h3>骑行订单（共 ' + page.total + ' 笔）</h3>'
            + tableHtml(['订单号', '用户ID', '车辆ID', '起点→终点', '状态', '时长', '金额', '开始时间'], rows)
            + '</div>';
    });
};
