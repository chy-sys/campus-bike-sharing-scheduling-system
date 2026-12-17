/**
 * 调度任务：智能建议一键采纳、手动创建、任务进度推进
 */
window.views = window.views || {};

window.views.dispatch = function () {
    return Promise.all([
        api('/api/dispatch/suggest'),
        api('/api/dispatch/tasks?pageNum=1&pageSize=50')
    ]).then(function (result) {
        var suggestList = result[0] || [];
        var page = result[1];

        var suggestRows = suggestList.map(function (s) {
            return [
                esc(s.fromStationName), Math.round(s.fromRate * 100) + '%',
                esc(s.toStationName), Math.round(s.toRate * 100) + '%',
                s.bikeCount + ' 辆',
                '<button class="small success" onclick="createDispatch(' + s.fromStationId + ','
                + s.toStationId + ',' + s.bikeCount + ')">一键创建</button>'
            ];
        });

        var taskRows = page.records.map(function (t) {
            var statusText = t.status === 0 ? '<span class="tag">待调度</span>'
                : t.status === 1 ? '<span class="tag warn">进行中</span>'
                    : t.status === 2 ? '<span class="tag ok">已完成</span>'
                        : '<span class="tag gray">已取消</span>';
            var action = '';
            if (t.status === 0) {
                action = '<button class="small" onclick="dispatchAction(' + t.id + ',\'start\')">开始</button> '
                    + '<button class="small danger" onclick="dispatchAction(' + t.id + ',\'cancel\')">取消</button>';
            } else if (t.status === 1) {
                action = '<button class="small success" onclick="dispatchAction(' + t.id + ',\'finish\')">完成</button> '
                    + '<button class="small danger" onclick="dispatchAction(' + t.id + ',\'cancel\')">取消</button>';
            } else {
                action = '-';
            }
            return [
                '#' + t.id, t.fromStationId + ' → ' + t.toStationId,
                t.bikeCount + ' 辆', statusText,
                esc(t.remark || '-'), action
            ];
        });

        var form = '<div class="card"><h3>手动创建调度任务</h3><div class="form-grid">'
            + '<div><label>调出站点ID</label><input id="dpFrom" placeholder="如 2"></div>'
            + '<div><label>调入站点ID</label><input id="dpTo" placeholder="如 3"></div>'
            + '<div><label>调度数量</label><input id="dpCount" value="5"></div>'
            + '<div><label>备注</label><input id="dpRemark" placeholder="可选"></div>'
            + '<div><button onclick="createDispatchManually()">创建任务</button></div>'
            + '</div></div>';

        return '<div class="card"><h3>智能调度建议</h3>'
            + (suggestRows.length
                ? tableHtml(['调出站点', '负荷率', '调入站点', '负荷率', '建议数量', '操作'], suggestRows)
                : '<div class="empty">当前各站点负荷均衡，无需调度</div>')
            + '</div>'
            + form
            + '<div class="card"><h3>调度任务列表（共 ' + page.total + ' 个）</h3>'
            + tableHtml(['任务', '调出 → 调入', '数量', '状态', '备注', '操作'], taskRows)
            + '</div>';
    });
};

/** 采纳系统建议，直接创建调度任务 */
function createDispatch(from, to, count) {
    api('/api/dispatch/tasks', 'POST', {
        fromStationId: from, toStationId: to, bikeCount: count, remark: '后台采纳调度建议'
    }).then(function () { alert('调度任务已创建'); render(); }).catch(function () { });
}

function createDispatchManually() {
    var from = parseInt(document.getElementById('dpFrom').value, 10);
    var to = parseInt(document.getElementById('dpTo').value, 10);
    var count = parseInt(document.getElementById('dpCount').value, 10);
    if (!from || !to || !count) { alert('请填写完整的站点与数量'); return; }
    if (from === to) { alert('调出与调入站点不能相同'); return; }
    api('/api/dispatch/tasks', 'POST', {
        fromStationId: from, toStationId: to, bikeCount: count,
        remark: document.getElementById('dpRemark').value.trim()
    }).then(function () { alert('任务创建成功'); render(); }).catch(function () { });
}

function dispatchAction(id, action) {
    api('/api/dispatch/tasks/' + id + '/' + action, 'PUT').then(function () { render(); }).catch(function () { });
}
