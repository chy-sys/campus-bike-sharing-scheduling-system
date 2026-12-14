/**
 * 站点地图组件：配置高德 Key 时显示真实地图，否则回退为 SVG 示意图
 */
function mapEsc(v) {
    if (typeof esc === 'function') return esc(v);
    return v === null || v === undefined ? '' : String(v);
}

function stationMapLegend(real) {
    var tip = real
        ? '点击圆点查看在站车辆数'
        : '按经纬度归一化绘制，非真实底图；悬停圆点查看在站车辆数';
    return '<div class="map-legend">'
        + '<span><i class="dot normal"></i>正常 20%~80%</span>'
        + '<span><i class="dot warn"></i>满站 ≥80%</span>'
        + '<span><i class="dot empty"></i>空站 ≤20%</span>'
        + '<span class="map-tip">' + tip + '</span>'
        + '</div>';
}

function normalizeStationPoints(stations) {
    if (!stations || !stations.length) return [];
    return stations.map(function (s) {
        var lng = Number(s.longitude);
        var lat = Number(s.latitude);
        return { station: s, lng: isFinite(lng) ? lng : null, lat: isFinite(lat) ? lat : null };
    }).filter(function (p) {
        return p.lng !== null && p.lat !== null;
    }).map(function (p) {
        var s = p.station;
        var count = Number(s.currentCount) || 0;
        var capacity = Number(s.capacity) || 0;
        var rate = capacity > 0 ? Math.round(count / capacity * 100) : 0;
        return {
            station: s,
            lng: p.lng,
            lat: p.lat,
            count: count,
            capacity: capacity,
            rate: rate,
            color: rate >= 80 ? '#e6a23c' : (rate <= 20 ? '#909399' : '#409eff'),
            r: 9 + Math.min(7, Math.max(0, rate / 15)),
            name: mapEsc(s.name || ('站点 ' + s.id)),
            area: mapEsc(s.area || '-')
        };
    });
}

function stationTip(p) {
    return p.name + '｜' + p.area + '｜在站 ' + p.count + '/' + p.capacity + '（' + p.rate + '%）';
}

function stationSvgHtml(points) {
    var W = 720, H = 320, P = 56;
    var lngs = points.map(function (p) { return p.lng; });
    var lats = points.map(function (p) { return p.lat; });
    var minLng = Math.min.apply(null, lngs);
    var maxLng = Math.max.apply(null, lngs);
    var minLat = Math.min.apply(null, lats);
    var maxLat = Math.max.apply(null, lats);

    function xOf(lng) {
        return maxLng === minLng ? W / 2 : P + (lng - minLng) / (maxLng - minLng) * (W - 2 * P);
    }
    function yOf(lat) {
        return maxLat === minLat ? H / 2 : P + (maxLat - lat) / (maxLat - minLat) * (H - 2 * P);
    }

    var grid = '';
    for (var i = 1; i < 6; i++) {
        var gx = (W / 6 * i).toFixed(1);
        grid += '<line class="grid" x1="' + gx + '" y1="0" x2="' + gx + '" y2="' + H + '"/>';
    }
    for (var j = 1; j < 3; j++) {
        var gy = (H / 3 * j).toFixed(1);
        grid += '<line class="grid" x1="0" y1="' + gy + '" x2="' + W + '" y2="' + gy + '"/>';
    }

    var markers = points.map(function (p) {
        var x = xOf(p.lng).toFixed(1);
        var y = yOf(p.lat).toFixed(1);
        var tip = stationTip(p);
        return '<g class="marker" transform="translate(' + x + ',' + y + ')">'
            + '<title>' + tip + '</title>'
            + '<circle r="' + p.r.toFixed(1) + '" fill="' + p.color + '"/>'
            + '<text y="' + (p.r + 16).toFixed(1) + '">' + p.name + '</text>'
            + '</g>';
    }).join('');

    var svg = '<svg class="station-map" viewBox="0 0 ' + W + ' ' + H + '" role="img" aria-label="站点分布示意">'
        + grid + markers
        + '</svg>';

    return '<div class="card"><h3>站点分布示意</h3>' + svg + stationMapLegend(false) + '</div>';
}

function stationMapHtml(stations, config) {
    config = config || {};
    var points = normalizeStationPoints(stations);

    if (!stations || !stations.length) {
        return '<div class="card"><h3>站点分布</h3><div class="empty">暂无站点数据</div></div>';
    }
    if (!points.length) {
        return '<div class="card"><h3>站点分布</h3><div class="empty">站点经纬度无效</div></div>';
    }
    if (!config.key) {
        return stationSvgHtml(points);
    }

    window.pendingAfterRender = function () {
        initStationMap(points, config);
    };
    return '<div class="card"><h3>站点分布</h3>'
        + '<div id="stationMap" class="station-map">地图加载中...</div>'
        + stationMapLegend(true)
        + '</div>';
}

function loadAMap(key, securityCode) {
    if (window.AMap) return Promise.resolve(window.AMap);
    if (window.__amapLoading) return window.__amapLoading;
    if (!key) return Promise.reject(new Error('未配置高德 Key'));

    window._AMapSecurityConfig = { securityJsCode: securityCode || '' };
    window.__amapLoading = new Promise(function (resolve, reject) {
        var script = document.createElement('script');
        script.src = 'https://webapi.amap.com/maps?v=2.0&key=' + encodeURIComponent(key)
            + '&plugin=AMap.Scale,AMap.ToolBar';
        script.onload = function () { resolve(window.AMap); };
        script.onerror = function () {
            window.__amapLoading = null;
            reject(new Error('地图脚本加载失败'));
        };
        document.head.appendChild(script);
    });
    return window.__amapLoading;
}

function initStationMap(points, config) {
    var el = document.getElementById('stationMap');
    if (!el) return;

    loadAMap(config.key, config.securityCode).then(function (AMap) {
        if (!AMap) throw new Error('地图对象未就绪');
        el.innerHTML = '';

        if (!points.length) return;

        function median(values) {
            var sorted = values.slice().sort(function (a, b) { return a - b; });
            var mid = Math.floor(sorted.length / 2);
            return sorted.length % 2 ? sorted[mid] : (sorted[mid - 1] + sorted[mid]) / 2;
        }
        var centerLng = median(points.map(function (p) { return p.lng; }));
        var centerLat = median(points.map(function (p) { return p.lat; }));

        var map = new AMap.Map(el, {
            center: [centerLng, centerLat],
            zoom: 15,
            viewMode: '2D'
        });
        try {
            map.addControl(new AMap.Scale());
            map.addControl(new AMap.ToolBar({ position: 'RT' }));
        } catch (e) { }

        var overlays = [];
        var fitOverlays = [];
        points.forEach(function (p) {
            var circle = new AMap.CircleMarker({
                center: [p.lng, p.lat],
                radius: p.r,
                strokeColor: '#fff',
                strokeWeight: 3,
                fillColor: p.color,
                fillOpacity: 0.92,
                cursor: 'pointer',
                bubble: true
            });
            circle.setMap(map);
            overlays.push(circle);

            if (Math.abs(p.lng - centerLng) <= 0.5 && Math.abs(p.lat - centerLat) <= 0.5) {
                fitOverlays.push(circle);
            }

            var info = new AMap.InfoWindow({
                content: '<div class="map-info">' + stationTip(p) + '</div>',
                offset: new AMap.Pixel(0, -16)
            });
            circle.on('click', function () {
                info.open(map, circle.getCenter());
            });
        });

        try {
            if (fitOverlays.length > 1) {
                map.setFitView(fitOverlays, false, [60, 60, 60, 60], 17);
            } else if (fitOverlays.length === 1) {
                map.setCenter(fitOverlays[0].getCenter());
                map.setZoom(16);
            }
        } catch (e) { }
    }).catch(function () {
        el.innerHTML = '<div class="empty">真实地图加载失败，已切换为示意图</div>';
        var tmp = document.createElement('div');
        tmp.innerHTML = stationSvgHtml(points);
        var svg = tmp.querySelector('svg');
        if (svg) el.appendChild(svg);
    });
}
