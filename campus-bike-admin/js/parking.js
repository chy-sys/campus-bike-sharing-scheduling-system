/**
 * 电子围栏：禁停区配置，还车时按站点围栏半径与禁停区规则校验
 */
window.views = window.views || {};

window.views.parking = function () {
    return api('/api/parking/zones?pageNum=1&pageSize=50').then(function (page) {
        var rows = (page.records || []).map(function (z) {
            return [
                z.id, esc(z.name), z.longitude, z.latitude, z.radius + ' 米',
                Number(z.fineAmount || 0).toFixed(2),
                z.enabled === 1 ? '<span class="tag ok">启用</span>' : '<span class="tag gray">停用</span>',
                '<button class="small" onclick="toggleZone(' + z.id + ',' + z.enabled + ')">' + (z.enabled === 1 ? '停用' : '启用') + '</button> '
                + '<button class="small danger" onclick="deleteZone(' + z.id + ')">删除</button>'
            ];
        });
        var form = '<div class="card"><h3>新增禁停区</h3><div class="form-grid">'
            + '<div><label>名称</label><input id="pzName" placeholder="如 图书馆正门禁停区"></div>'
            + '<div><label>经度</label><input id="pzLng" value="108.290000"></div>'
            + '<div><label>纬度</label><input id="pzLat" value="22.844000"></div>'
            + '<div><label>半径（米）</label><input id="pzRadius" value="50"></div>'
            + '<div><label>违停扣费</label><input id="pzFine" value="2.00"></div>'
            + '<div><button onclick="createZone()">新增</button></div>'
            + '</div></div>';
        return form + '<div class="card"><h3>禁停区列表（共 ' + page.total + ' 个）</h3>'
            + tableHtml(['ID', '名称', '经度', '纬度', '半径', '扣费', '状态', '操作'], rows)
            + '</div>';
    });
};

function createZone() {
    api('/api/parking/zones', 'POST', {
        name: document.getElementById('pzName').value.trim(),
        longitude: parseFloat(document.getElementById('pzLng').value),
        latitude: parseFloat(document.getElementById('pzLat').value),
        radius: parseInt(document.getElementById('pzRadius').value, 10),
        fineAmount: parseFloat(document.getElementById('pzFine').value),
        enabled: 1
    }).then(function () { alert('新增成功'); render(); }).catch(function () { });
}

function toggleZone(id, enabled) {
    api('/api/parking/zones', 'PUT', { id: id, enabled: enabled === 1 ? 0 : 1 })
        .then(function () { render(); }).catch(function () { });
}

function deleteZone(id) {
    if (!confirm('确认删除该禁停区？')) return;
    api('/api/parking/zones/' + id, 'DELETE').then(function () { render(); }).catch(function () { });
}
