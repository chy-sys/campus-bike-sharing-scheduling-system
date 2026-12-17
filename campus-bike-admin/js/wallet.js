/**
 * 虚拟钱包：管理员查看全量收支流水
 */
window.views = window.views || {};

window.views.wallet = function () {
    return api('/api/wallet/all?pageNum=1&pageSize=100').then(function (page) {
        var typeMap = {
            RECHARGE: '<span class="tag ok">充值</span>',
            PAY: '<span class="tag">骑行消费</span>',
            REFUND: '<span class="tag warn">退款</span>',
            FINE: '<span class="tag gray">违停扣费</span>'
        };
        var records = page.records || [];
        var rows = records.map(function (t) {
            var amount = Number(t.amount || 0);
            var amountText = (amount > 0 ? '+' : '') + amount.toFixed(2);
            return [
                t.id, t.userId, typeMap[t.type] || esc(t.type || '-'),
                amountText, Number(t.balanceAfter || 0).toFixed(2),
                esc(t.bizNo || ''), t.orderId || '-',
                esc(t.remark || '-'),
                esc((t.createTime || '').replace('T', ' ').substring(0, 19))
            ];
        });
        var totalIn = records.reduce(function (s, t) { return s + Math.max(0, Number(t.amount || 0)); }, 0);
        var totalOut = records.reduce(function (s, t) { return s + Math.min(0, Number(t.amount || 0)); }, 0);
        var stats = '<div class="stats">'
            + '<div class="stat"><div class="label">流水总数</div><div class="value">' + page.total + '</div></div>'
            + '<div class="stat"><div class="label">累计入账</div><div class="value">¥' + totalIn.toFixed(2) + '</div></div>'
            + '<div class="stat"><div class="label">累计出账</div><div class="value">¥' + Math.abs(totalOut).toFixed(2) + '</div></div>'
            + '</div>';
        return stats + '<div class="card"><h3>钱包流水（共 ' + page.total + ' 条）</h3>'
            + tableHtml(['ID', '用户ID', '类型', '金额', '变动后余额', '业务流水号', '订单ID', '备注', '时间'], rows)
            + '</div>';
    });
};
