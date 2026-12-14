const app = getApp();

const SEGMENTS = [
  { key: 'pending', label: '待接', statuses: [0] },
  { key: 'doing', label: '进行中', statuses: [1] },
  { key: 'done', label: '已完成', statuses: [2, 3] }
];

const STATUS_CLASS = { 0: 'tag-warn', 1: 'tag-primary', 2: 'tag-ok', 3: 'tag-gray' };

/** 任务来源 → 优先级：AI 智能生成优先置顶 */
function isAi(source) {
  return source === 'GREEDY' || source === 'TIDAL' || source === 'DYNAMIC';
}

function haversine(lng1, lat1, lng2, lat2) {
  if (lng1 == null || lat1 == null || lng2 == null || lat2 == null) return null;
  const rad = (d) => d * Math.PI / 180;
  const R = 6371000;
  const dLat = rad(lat2 - lat1);
  const dLng = rad(lng2 - lng1);
  const a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(rad(lat1)) * Math.cos(rad(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
  return Math.round(R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
}

Page({
  data: {
    seg: 'pending',
    sortBy: 'priority',
    tasks: [],
    stations: {},
    page: 1,
    pageSize: 10,
    hasMore: true,
    loading: false
  },

  onShow() {
    if (!app.isLogin()) {
      wx.navigateTo({ url: '/pages/login/login' });
      return;
    }
    const u = app.globalData.userInfo || {};
    if (Number(u.role) === 0) {
      wx.redirectTo({ url: '/pages/ride/ride' });
      return;
    }
    this.loadStations();
    this.reload();
  },

  loadStations() {
    app.request('/api/stations/all', 'GET', {}, true)
      .then((list) => {
        const map = {};
        (list || []).forEach((s) => { map[s.id] = s; });
        this.setData({ stations: map });
        this.decorate();
      })
      .catch(() => {});
  },

  onSegChange(e) {
    const seg = e.currentTarget.dataset.seg;
    if (seg === this.data.seg) return;
    this.setData({ seg });
    this.reload();
  },

  onSortToggle() {
    const next = this.data.sortBy === 'priority' ? 'distance' : 'priority';
    this.setData({ sortBy: next });
    this.decorate();
  },

  reload() {
    this.setData({ page: 1, hasMore: true, tasks: [] });
    this.loadMore();
  },

  onReachBottom() {
    if (this.data.hasMore && !this.data.loading) {
      this.loadMore();
    }
  },

  loadMore() {
    if (this.data.loading) return;
    this.setData({ loading: true });
    this.fetchPage(this.data.seg, this.data.page).then((res) => {
      const merged = (this.data.page === 1 ? [] : this.data.tasks).concat(res.records);
      this.setData({
        tasks: merged,
        page: this.data.page + 1,
        hasMore: res.hasMore,
        loading: false
      });
      this.decorate();
    }).catch(() => this.setData({ loading: false }));
  },

  fetchPage(seg, page) {
    const conf = SEGMENTS.find((s) => s.key === seg);
    const jobs = conf.statuses.map((st) =>
      app.request(`/api/dispatch/tasks?status=${st}&pageNum=${page}&pageSize=${this.data.pageSize}`, 'GET', {}, true)
        .catch(() => null)
    );
    return Promise.all(jobs).then((arrs) => {
      let records = [];
      let hasMore = false;
      arrs.forEach((d) => {
        if (!d) return;
        records = records.concat(d.records || []);
        const cur = d.current || 1;
        const size = d.size || this.data.pageSize;
        const total = d.total || 0;
        if (cur * size < total) hasMore = true;
      });
      records.sort((a, b) => (b.id || 0) - (a.id || 0));
      return { records, hasMore };
    });
  },

  /** 用站点坐标与来源补充展示字段，并按当前排序重排 */
  decorate() {
    const stations = this.data.stations;
    let list = this.data.tasks.map((t) => {
      const from = stations[t.fromStationId];
      const to = stations[t.toStationId];
      const dist = from && to ? haversine(from.longitude, from.latitude, to.longitude, to.latitude) : null;
      const ai = isAi(t.source);
      return {
        ...t,
        fromName: from ? from.name : ('站点#' + t.fromStationId),
        toName: to ? to.name : ('站点#' + t.toStationId),
        statusText: app.dispatchStatusText(t.status),
        statusClass: STATUS_CLASS[t.status] || 'tag-gray',
        priority: ai ? 'ai' : 'manual',
        ai: ai,
        distText: dist == null ? '—' : (dist < 1000 ? dist + 'm' : (dist / 1000).toFixed(1) + 'km'),
        distValue: dist,
        timeText: app.fmtDateTime(t.createTime)
      };
    });
    if (this.data.sortBy === 'priority') {
      list.sort((a, b) => {
        if (a.ai !== b.ai) return a.ai ? -1 : 1;
        return (b.id || 0) - (a.id || 0);
      });
    } else {
      list.sort((a, b) => {
        if (a.distValue == null && b.distValue == null) return 0;
        if (a.distValue == null) return 1;
        if (b.distValue == null) return -1;
        return a.distValue - b.distValue;
      });
    }
    this.setData({ tasks: list });
  },

  goDetail(e) {
    wx.navigateTo({ url: '/pages/task-detail/task-detail?id=' + e.currentTarget.dataset.id });
  },

  /** 快捷接单：待接任务直接开始 */
  accept(e) {
    const id = e.currentTarget.dataset.id;
    app.request('/api/dispatch/tasks/' + id + '/start', 'PUT')
      .then(() => {
        wx.showToast({ title: '已接单' });
        this.reload();
      })
      .catch(() => {});
  },

  onPullDownRefresh() {
    this.reload();
    wx.stopPullDownRefresh();
  }
});
