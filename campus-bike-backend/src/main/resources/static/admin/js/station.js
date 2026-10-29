/**
 * 站点管理：站点列表、新增、删除与负荷率展示
 */
window.views = window.views || {};

window.views.stations = function () {
    return api('/api/stations?pageNum=1&pageSize=100').then(function (page) {
        var rows = page.records.map(function (s) {
            var rate = s.capacity > 0 ? Math.round(s.currentCount / s.capacity * 100) : 0;
            var tagClass = rate >= 80 ? 'warn' : (rate <= 20 ? 'gray' : 'ok');
            return [
                s.id, esc(s.name), esc(s.area || '-'), s.currentCount + ' / ' + s.capacity,
                '<span class="tag ' + tagClass + '">' + rate + '%</span>',
                s.longitude, s.latitude,
                '<button class="small danger" onclick="deleteStation(' + s.id + ')">删除</button>'
            ];
        });
        var form = '<div class="card"><h3>新增站点</h3><div class="form-grid">'
            + '<div><label>站点名称</label><input id="stName" placeholder="如 图书馆站点"></div>'
            + '<div><label>所属区域</label><input id="stArea" placeholder="如 教学区"></div>'
            + '<div><label>经度</label><input id="stLng" value="110.170000"></div>'
            + '<div><label>纬度</label><input id="stLat" value="25.270000"></div>'
            + '<div><label>容量</label><input id="stCap" value="20"></div>'
            + '<div><label>当前车辆数</label><input id="stCur" value="0"></div>'
            + '<div><button onclick="createStation()">新增</button></div>'
            + '</div></div>';
        return form + '<div class="card"><h3>站点列表（共 ' + page.total + ' 个）</h3>'
            + tableHtml(['ID', '名称', '区域', '在站/容量', '负荷率', '经度', '纬度', '操作'], rows)
            + '</div>';
    });
};

function createStation() {
    var body = {
        name: document.getElementById('stName').value.trim(),
        area: document.getElementById('stArea').value.trim(),
        longitude: parseFloat(document.getElementById('stLng').value),
        latitude: parseFloat(document.getElementById('stLat').value),
        capacity: parseInt(document.getElementById('stCap').value, 10),
        currentCount: parseInt(document.getElementById('stCur').value, 10),
        status: 1
    };
    if (!body.name) { alert('请填写站点名称'); return; }
    api('/api/stations', 'POST', body).then(function () { alert('新增成功'); render(); }).catch(function () { });
}

function deleteStation(id) {
    if (!confirm('确认删除该站点？')) return;
    api('/api/stations/' + id, 'DELETE').then(function () { render(); }).catch(function () { });
}
