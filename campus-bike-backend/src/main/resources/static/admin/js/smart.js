/**
 * 智能调度：需求预测、贪心自动建单、潮汐预案、效果评估与运维路线
 */
window.views = window.views || {};

window.views.smart = function () {
    return Promise.all([
        api('/api/dispatch/smart/forecast'),
        api('/api/dispatch/smart/tidal-plans'),
        api('/api/dispatch/smart/route'),
        api('/api/dispatch/smart/evaluation'),
        api('/api/stations/all')
    ]).then(function (result) {
        var forecast = result[0] || [];
        var plans = result[1] || [];
        var route = result[2] || [];
        var eval = result[3] || {};
        var stations = result[4] || [];

        var options = stations.map(function (s) {
            return '<option value="' + s.id + '">' + esc(s.name) + '</option>';
        }).join('');

        var actions = '<div class="card"><h3>智能调度操作</h3>'
            + '<div class="form-grid">'
            + '<div><label>预案名称</label><input id="spName" value="早高峰宿舍区预置"></div>'
            + '<div><label>时段</label><input id="spWindow" value="07:30-09:00"></div>'
            + '<div><label>调出站点</label><select id="spFrom">' + options + '</select></div>'
            + '<div><label>调入站点</label><select id="spTo">' + options + '</select></div>'
            + '<div><label>数量</label><input id="spCount" value="5"></div>'
            + '</div>'
            + '<div style="margin-top:14px">'
            + '<button onclick="smartForecast()">刷新需求预测</button> '
            + '<button class="success" onclick="smartAutoCreate()">一键自动调度</button> '
            + '<button onclick="smartCreatePlan()">生成潮汐预案</button> '
            + '<button onclick="smartRefreshRoute()">刷新运维路线</button> '
            + '<button onclick="smartRefreshEvaluation()">刷新效果评估</button>'
            + '</div></div>';

        var evalCard = '<div class="stats">'
            + stat('任务总数', eval.totalTasks || 0)
            + stat('已完成', eval.finishedTasks || 0)
            + stat('平均调度量', eval.avgBikesMoved || 0)
            + stat('失衡度(前)', eval.imbalanceBefore || 0)
            + stat('失衡度(后)', eval.imbalanceAfter || 0)
            + stat('改善比例', (eval.improvementPercent || 0) + '%')
            + '</div><p class="case-note">' + esc(eval.remark || '') + '</p>';

        var forecastRows = forecast.map(function (f) {
            var peak = f.peakLevel === 2 ? '<span class="tag warn">高峰</span>'
                : f.peakLevel === 1 ? '<span class="tag">平峰</span>' : '<span class="tag gray">低峰</span>';
            return [f.hourSlot + ':00', esc(f.stationName), f.avgOrders, peak,
                f.currentCount + '/' + f.capacity, Number(f.currentRate || 0).toFixed(2), esc(f.advice || '')];
        });

        var planRows = plans.map(function (p) {
            var text = p.status === 0 ? '<span class="tag warn">待执行</span>'
                : p.status === 1 ? '<span class="tag ok">已执行</span>' : '<span class="tag gray">已取消</span>';
            return [p.id, esc(p.planName), esc(p.timeWindow), esc(stationName(stations, p.fromStationId)),
                esc(stationName(stations, p.toStationId)), p.bikeCount, text,
                p.status === 0 ? '<button class="small success" onclick="smartExecutePlan(' + p.id + ')">执行</button>' : '-'];
        });

        var routeRows = route.map(function (r) {
            return [r.sequence, esc(r.stationName), esc(r.action), r.longitude, r.latitude];
        });

        return actions
            + '<div class="card"><h3>调度效果评估</h3>' + evalCard + '</div>'
            + '<div class="card"><h3>站点需求预测（按历史订单小时聚合）</h3>'
            + tableHtml(['时段', '站点', '历史骑行量', '峰值等级', '当前在站/容量', '当前负荷率', '建议'], forecastRows)
            + '</div>'
            + '<div class="card"><h3>潮汐调度预案</h3>'
            + tableHtml(['ID', '预案名称', '时段', '调出站点', '调入站点', '数量', '状态', '操作'], planRows)
            + '</div>'
            + '<div class="card"><h3>运维配送路线（最近邻）</h3>'
            + tableHtml(['顺序', '站点', '动作', '经度', '纬度'], routeRows)
            + '</div>';
    });
};

function stat(label, value) {
    return '<div class="stat"><div class="label">' + label + '</div><div class="value">' + value + '</div></div>';
}

function stationName(stations, id) {
    for (var i = 0; i < stations.length; i++) {
        if (stations[i].id === id) return stations[i].name;
    }
    return id;
}

function smartForecast() { render(); }
function smartRefreshRoute() { render(); }
function smartRefreshEvaluation() { render(); }

function smartAutoCreate() {
    api('/api/dispatch/smart/auto-create', 'POST').then(function (data) {
        alert('自动生成 ' + (data.created || 0) + ' 条调度任务');
        render();
    }).catch(function () { });
}

function smartCreatePlan() {
    api('/api/dispatch/smart/tidal-plans', 'POST', {
        planName: document.getElementById('spName').value.trim(),
        timeWindow: document.getElementById('spWindow').value.trim(),
        fromStationId: Number(document.getElementById('spFrom').value),
        toStationId: Number(document.getElementById('spTo').value),
        bikeCount: parseInt(document.getElementById('spCount').value, 10)
    }).then(function () { alert('预案已生成'); render(); }).catch(function () { });
}

function smartExecutePlan(id) {
    api('/api/dispatch/smart/tidal-plans/' + id + '/execute', 'PUT').then(function () {
        alert('预案已执行，调度任务已生成');
        render();
    }).catch(function () { });
}
