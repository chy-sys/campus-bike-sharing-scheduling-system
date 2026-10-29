/**
 * 图表工具：纯 SVG + CSS 实现，不依赖任何第三方库，离线可用
 */

/**
 * 环形图：展示各项占比
 * @param items [{label, value, color}]
 * @param centerText 圆环中心文字
 */
function donutChart(items, centerText) {
    var total = items.reduce(function (sum, i) { return sum + i.value; }, 0);
    var r = 60;
    var circumference = 2 * Math.PI * r;
    var offset = 0;

    var segments = items.map(function (it) {
        var len = total > 0 ? (it.value / total) * circumference : 0;
        var seg = '<circle cx="80" cy="80" r="' + r + '" fill="none"'
            + ' stroke="' + it.color + '" stroke-width="22"'
            + ' stroke-dasharray="' + len.toFixed(2) + ' ' + (circumference - len).toFixed(2) + '"'
            + ' stroke-dashoffset="' + (-offset).toFixed(2) + '"'
            + ' transform="rotate(-90 80 80)"></circle>';
        offset += len;
        return seg;
    }).join('');

    var legend = items.map(function (it) {
        var pct = total > 0 ? Math.round(it.value / total * 100) : 0;
        return '<div class="legend-item">'
            + '<span class="legend-dot" style="background:' + it.color + '"></span>'
            + esc(it.label) + ' <b>' + it.value + '</b>（' + pct + '%）</div>';
    }).join('');

    return '<div class="chart-wrap">'
        + '<svg class="donut" viewBox="0 0 160 160">' + segments
        + '<text class="donut-center" x="80" y="88" text-anchor="middle">' + esc(centerText) + '</text>'
        + '</svg>'
        + '<div class="legend">' + legend + '</div>'
        + '</div>';
}

/**
 * 横向条形图
 * @param items [{label, value, color, text}]  text 为可选显示文本
 */
function barChart(items) {
    if (!items.length) {
        return '<div class="empty">暂无数据</div>';
    }
    var max = 1;
    items.forEach(function (i) { if (i.value > max) max = i.value; });

    var rows = items.map(function (it) {
        var pct = Math.max(2, Math.round(it.value / max * 100));
        return '<div class="bar-row">'
            + '<div class="bar-label">' + esc(it.label) + '</div>'
            + '<div class="bar-track"><div class="bar-fill" style="width:' + pct + '%;background:' + it.color + '"></div></div>'
            + '<div class="bar-value">' + esc(it.text || String(it.value)) + '</div>'
            + '</div>';
    }).join('');

    return '<div class="bar-chart">' + rows + '</div>';
}
