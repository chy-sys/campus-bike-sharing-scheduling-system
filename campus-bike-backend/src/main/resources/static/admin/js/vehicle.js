/**
 * 车辆管理：车辆列表、新增、状态变更、删除
 */
window.views = window.views || {};

window.views.bikes = function () {
    return api('/api/bikes?pageNum=1&pageSize=100').then(function (page) {
        var rows = page.records.map(function (b) {
            var statusText = b.status === 1 ? '<span class="tag ok">可用</span>'
                : b.status === 2 ? '<span class="tag">使用中</span>'
                    : b.status === 3 ? '<span class="tag warn">维修中</span>'
                        : '<span class="tag gray">故障</span>';
            return [
                b.id, esc(b.bikenumber), statusText, b.battery + '%',
                b.longitude, b.latitude, b.stationId || '-',
                '<button class="small" onclick="setBikeStatus(' + b.id + ',1)">置可用</button> '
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
        return form + '<div class="card"><h3>车辆列表（共 ' + page.total + ' 辆）</h3>'
            + tableHtml(['ID', '编号', '状态', '电量', '经度', '纬度', '站点', '操作'], rows)
            + '</div>';
    });
};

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
