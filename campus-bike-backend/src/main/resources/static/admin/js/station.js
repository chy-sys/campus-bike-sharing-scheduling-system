/**
 * 站点管理：站点列表、新增、编辑、删除与负荷率展示
 */
window.views = window.views || {};

/** 当前列表数据，编辑时用于回填表单 */
var stationList = [];

window.views.stations = function () {
    return api('/api/stations?pageNum=1&pageSize=100').then(function (page) {
        stationList = page.records || [];
        var rows = stationList.map(function (s) {
            var rate = s.capacity > 0 ? Math.round(s.currentCount / s.capacity * 100) : 0;
            var tagClass = rate >= 80 ? 'warn' : (rate <= 20 ? 'gray' : 'ok');
            return [
                s.id, esc(s.name), esc(s.area || '-'), s.currentCount + ' / ' + s.capacity,
                '<span class="tag ' + tagClass + '">' + rate + '%</span>',
                s.longitude, s.latitude,
                '<button class="small" onclick="editStation(' + s.id + ')">编辑</button> '
                + '<button class="small danger" onclick="deleteStation(' + s.id + ')">删除</button>'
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

        // 编辑态：在列表上方渲染编辑表单
        var editCard = '';
        if (state.editStationId) {
            var target = stationList.filter(function (x) { return x.id === state.editStationId; })[0];
            if (target) editCard = stationEditCard(target);
        }

        return editCard + form
            + '<div class="card"><h3>站点列表（共 ' + page.total + ' 个）</h3>'
            + tableHtml(['ID', '名称', '区域', '在站/容量', '负荷率', '经度', '纬度', '操作'], rows)
            + '</div>';
    });
};

function stationEditCard(s) {
    return '<div class="card"><h3>编辑站点 #' + s.id + '</h3><div class="form-grid">'
        + '<div><label>站点名称</label><input id="edName" value="' + esc(s.name) + '"></div>'
        + '<div><label>所属区域</label><input id="edArea" value="' + esc(s.area || '') + '"></div>'
        + '<div><label>经度</label><input id="edLng" value="' + s.longitude + '"></div>'
        + '<div><label>纬度</label><input id="edLat" value="' + s.latitude + '"></div>'
        + '<div><label>容量</label><input id="edCap" value="' + s.capacity + '"></div>'
        + '<div><label>当前车辆数</label><input id="edCur" value="' + s.currentCount + '"></div>'
        + '<div><button onclick="saveStation()">保存</button> '
        + '<button class="small" style="margin-left:8px" onclick="cancelEditStation()">取消</button></div>'
        + '</div></div>';
}

function editStation(id) {
    state.editStationId = id;
    render();
}

function cancelEditStation() {
    state.editStationId = null;
    render();
}

function saveStation() {
    var s = stationList.filter(function (x) { return x.id === state.editStationId; })[0];
    if (!s) { cancelEditStation(); return; }

    var name = document.getElementById('edName').value.trim();
    if (!name) { alert('请填写站点名称'); return; }

    api('/api/stations', 'PUT', {
        id: s.id,
        name: name,
        area: document.getElementById('edArea').value.trim(),
        longitude: parseFloat(document.getElementById('edLng').value),
        latitude: parseFloat(document.getElementById('edLat').value),
        capacity: parseInt(document.getElementById('edCap').value, 10),
        currentCount: parseInt(document.getElementById('edCur').value, 10),
        status: s.status
    }).then(function () {
        alert('保存成功');
        state.editStationId = null;
        render();
    }).catch(function () { });
}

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
