/**
 * 数据看板：运营核心指标总览 + 车辆状态分布 + 站点负荷率
 */
window.views = window.views || {};

window.views.dashboard = function () {
    return Promise.all([
        api('/api/stats/overview'),
        api('/api/stations/all'),
        api('/api/config/amap')
    ]).then(function (result) {
        var d = result[0];
        var stations = result[1] || [];
        var amap = result[2] || {};

        function stat(label, value) {
            return '<div class="stat"><div class="label">' + label + '</div><div class="value">' + value + '</div></div>';
        }

        var cards = '<div class="stats">'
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

        // 车辆状态分布：可用 / 故障 / 其他（使用中 + 维修中）
        var others = Math.max(0, d.bikeTotal - d.bikeAvailable - d.bikeFault);
        var donut = donutChart([
            { label: '可用', value: d.bikeAvailable, color: '#67c23a' },
            { label: '故障', value: d.bikeFault, color: '#f56c6c' },
            { label: '使用中 / 维修中', value: others, color: '#909399' }
        ], d.bikeTotal + ' 辆');

        // 站点负荷率：≥80% 橙色预警，≤20% 灰色
        var bars = stations.map(function (s) {
            var rate = s.capacity > 0 ? Math.round(s.currentCount / s.capacity * 100) : 0;
            var color = rate >= 80 ? '#e6a23c' : (rate <= 20 ? '#909399' : '#409eff');
            return {
                label: s.name,
                value: rate,
                color: color,
                text: s.currentCount + ' / ' + s.capacity + '  ' + rate + '%'
            };
        });

        return cards
            + caseReferenceHtml()
            + stationMapHtml(stations, amap)
            + '<div class="card"><h3>车辆状态分布</h3>' + donut + '</div>'
            + '<div class="card"><h3>站点负荷率</h3>' + barChart(bars) + '</div>';
    });
};
