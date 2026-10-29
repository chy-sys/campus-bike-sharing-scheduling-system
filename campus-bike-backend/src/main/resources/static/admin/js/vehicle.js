/**
 * 车辆管理：车辆列表、新增、编辑、状态变更、删除
 */
window.views = window.views || {};

/** 当前列表数据，编辑时用于回填表单 */
var bikeList = [];

window.views.bikes = function () {
    return api('/api/bikes?pageNum=1&pageSize=100').then(function (page) {
        bikeList = page.records || [];
        var rows = bikeList.map(function (b) {
            var statusText = b.status === 1 ? '<span class="tag ok">可用</span>'
                : b.status === 2 ? '<span class="tag">使用中</span>'
                    : b.status === 3 ? '<span class="tag warn">维修中</span>'
                        : '<span class="tag gray">故障</span>';
            return [
                b.id, esc(b.bikenumber), statusText, b.battery + '%',
                b.longitude, b.latitude, b.stationId || '-',
                '<button class="small" onclick="editBike(' + b.id + ')">编辑</button> '
                + '<button class="small" onclick="setBikeStatus(' + b.id + ',1)">置可用</button> '
                + '<button class="small" onclick="setBikeStatus(' + b.id + ',0)">标故障</button> '
                + '<button class="small danger" onclick="deleteBike(' + b.id + ')">删除</button>'
            ];
        });

        var form = '<div class="card"><h3>新增车辆</h3><div class="form-grid">'
            + '<div><label>车辆编号</label><input id="bikeNo" placeholder="如 BIKE001"></div>'
            + '<div><label>经度</label><input id="bikeLng" value="110.170000"></div>'
            + '<div><label>纬度</label><input id="bikeLat" value="25.270000"></div>'
            + '<div><label>电量(%)</label><input id="bikeBattery" value="100"></div>'
            + '<div><label>所在站点ID</label><input id="bikeStation" placeholder="可留空"></div>'
            + '<div><button onclick="createBike()">新增</button></div>'
            + '</div></div>';

        // 编辑态：在列表上方渲染编辑表单
        var editCard = '';
        if (state.editBikeId) {
            var target = bikeList.filter(function (x) { return x.id === state.editBikeId; })[0];
            if (target) editCard = bikeEditCard(target);
        }

        return editCard + form
            + '<div class="card"><h3>车辆列表（共 ' + page.total + ' 辆）</h3>'
            + tableHtml(['ID', '编号', '状态', '电量', '经度', '纬度', '站点', '操作'], rows)
            + '</div>';
    });
};

/** 车辆状态下拉 */
function bikeStatusOptions(current) {
    var opts = [[1, '可用'], [0, '故障'], [2, '使用中'], [3, '维修中']];
    return opts.map(function (o) {
        return '<option value="' + o[0] + '"' + (current === o[0] ? ' selected' : '') + '>' + o[1] + '</option>';
    }).join('');
}

function bikeEditCard(b) {
    return '<div class="card"><h3>编辑车辆 #' + b.id + '</h3><div class="form-grid">'
        + '<div><label>车辆编号</label><input id="editNo" value="' + esc(b.bikenumber) + '"></div>'
        + '<div><label>经度</label><input id="editLng" value="' + b.longitude + '"></div>'
        + '<div><label>纬度</label><input id="editLat" value="' + b.latitude + '"></div>'
        + '<div><label>电量(%)</label><input id="editBattery" value="' + b.battery + '"></div>'
        + '<div><label>站点ID（留空不修改）</label><input id="editStation" value="' + (b.stationId || '') + '"></div>'
        + '<div><label>状态</label><select id="editStatus">' + bikeStatusOptions(b.status) + '</select></div>'
        + '<div><button onclick="saveBike()">保存</button> '
        + '<button class="small" style="margin-left:8px" onclick="cancelEditBike()">取消</button></div>'
        + '</div></div>';
}

function editBike(id) {
    state.editBikeId = id;
    render();
}

function cancelEditBike() {
    state.editBikeId = null;
    render();
}

function saveBike() {
    var b = bikeList.filter(function (x) { return x.id === state.editBikeId; })[0];
    if (!b) { cancelEditBike(); return; }

    var body = {
        id: b.id,
        bikenumber: document.getElementById('editNo').value.trim(),
        longitude: parseFloat(document.getElementById('editLng').value),
        latitude: parseFloat(document.getElementById('editLat').value),
        battery: parseInt(document.getElementById('editBattery').value, 10),
        status: parseInt(document.getElementById('editStatus').value, 10)
    };
    var station = document.getElementById('editStation').value.trim();
    if (station) body.stationId = parseInt(station, 10);
    if (!body.bikenumber) { alert('请填写车辆编号'); return; }

    api('/api/bikes', 'PUT', body).then(function () {
        alert('保存成功');
        state.editBikeId = null;
        render();
    }).catch(function () { });
}

function createBike() {
    var body = {
        bikenumber: document.getElementById('bikeNo').value.trim(),
        longitude: parseFloat(document.getElementById('bikeLng').value),
        latitude: parseFloat(document.getElementById('bikeLat').value),
        battery: parseInt(document.getElementById('bikeBattery').value, 10),
        status: 1
    };
    var station = document.getElementById('bikeStation').value.trim();
    if (station) body.stationId = parseInt(station, 10);
    if (!body.bikenumber) { alert('请填写车辆编号'); return; }
    api('/api/bikes', 'POST', body).then(function () { alert('新增成功'); render(); }).catch(function () { });
}

function setBikeStatus(id, status) {
    api('/api/bikes/' + id + '/status?status=' + status, 'PUT').then(function () { render(); }).catch(function () { });
}

function deleteBike(id) {
    if (!confirm('确认删除该车辆？')) return;
    api('/api/bikes/' + id, 'DELETE').then(function () { render(); }).catch(function () { });
}
