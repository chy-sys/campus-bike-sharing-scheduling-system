/**
 * 标杆案例参考：基于公开报道整理的广西大学校园共享单车运营资料
 */
function caseReferenceHtml() {
    var items = [
        { label: '投放时间', value: '2019 年 6 月 16 日' },
        { label: '首批规模', value: '1000 辆校园专享车' },
        { label: '行业地位', value: '广西首家校园专享车' },
        { label: '运营模式', value: '校园专属电子围栏' },
        { label: '管理措施', value: '禁停区管理、超区调度费、后台调度' },
        { label: '公开影响', value: '2023 年校园减碳榜广西高校前列' },
        { label: '参考站点', value: '16 个（GCJ-02 坐标）' },
        { label: '平峰模拟', value: '187 辆在站车辆' }
    ];

    var grid = items.map(function (item) {
        return '<div class="case-item">'
            + '<span class="case-label">' + item.label + '</span>'
            + '<span class="case-value">' + item.value + '</span>'
            + '</div>';
    }).join('');

    var sources = '<div class="case-sources">'
        + '<a href="https://m.163.com/dy/article/EIGVA45T052584GQ.html" target="_blank" rel="noopener noreferrer">2019 年首批投放报道</a>'
        + '<a href="https://gx.people.com.cn/n2/2023/0831/c390645-40552555.html" target="_blank" rel="noopener noreferrer">人民网广西：年度骑行成绩单</a>'
        + '<a href="https://www.gx.chinanews.com.cn/xfwq/2023-08-31/detail-ihcssawx3960902.shtml" target="_blank" rel="noopener noreferrer">中国新闻网广西：校园车运营报道</a>'
        + '</div>';

    return '<div class="card case-card">'
        + '<h3>标杆案例参考：广西大学校园共享单车 <span class="tag">公开资料</span></h3>'
        + '<div class="case-grid">' + grid + '</div>'
        + '<p class="case-note">以上资料来自公开报道，仅用于论文需求分析中的标杆参考，不是本系统的实时运营数据。</p>'
        + sources
        + '</div>';
}
