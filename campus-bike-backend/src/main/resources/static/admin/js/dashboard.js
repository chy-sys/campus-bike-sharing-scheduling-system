/**
 * 数据看板：运营核心指标总览
 */
window.views = window.views || {};

window.views.dashboard = function () {
    return api('/api/stats/overview').then(function (d) {
        function stat(label, value) {
            return '<div class="stat"><div class="label">' + label + '</div><div class="value">' + value + '</div></div>';
        }
        return '<div class="stats">'
            + stat('用户总数', d.userTotal)
            + stat('站点总数', d.stationTotal)
            + stat('车辆总数', d.bikeTotal)
            + stat('可用车辆', d.bikeAvailable)
            + stat('故障车辆', d.bikeFault)
            + stat('车辆周转率', d.bikeTurnoverRate)
            + stat('车辆故障率', (d.faultRate * 100).toFixed(1) + '%')
            + stat('订单总数', d.orderTotal)
            + stat('今日订单', d.orderToday)
            + stat('订单总金额', '¥' + d.orderAmountTotal)
            + stat('调度任务数', d.dispatchTotal)
            + stat('今日调度', d.dispatchToday)
            + stat('报修工单数', d.repairTotal)
            + stat('工单办结率', (d.repairFinishRate * 100).toFixed(1) + '%')
            + '</div>';
    });
};
