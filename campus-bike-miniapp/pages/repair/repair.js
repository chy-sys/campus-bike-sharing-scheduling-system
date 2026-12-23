const app = getApp();

const SEGMENTS = [
  { key: 'pending', label: '待接', statuses: [0] },
  { key: 'doing', label: '处理中', statuses: [1] },
  { key: 'done', label: '已办结', statuses: [2, 3] }
];

const STATUS_CLASS = { 0: 'tag-warn', 1: 'tag-primary', 2: 'tag-ok', 3: 'tag-gray' };

function toMs(value) {
  if (!value && value !== 0) return null;
  if (typeof value === 'number') return value;
  const d = new Date(String(value).replace(/-/g, '/').replace('T', ' ').replace(/\.\d+/, '').replace(/\+.*$/, ''));
  return isNaN(d.getTime()) ? null : d.getTime();
}

/** 分钟数 → 人类可读时长：19 小时 41 分 / 1 天 2 小时 */
function fmtDur(totalMinutes) {
  const m = Math.max(0, Math.floor(totalMinutes));
  const days = Math.floor(m / 1440);
  const hours = Math.floor((m % 1440) / 60);
  const mins = m % 60;
  if (days > 0) return days + ' 天 ' + hours + ' 小时';
  if (hours > 0) return hours + ' 小时 ' + mins + ' 分';
  return m + ' 分钟';
}

Page({
  data: {
    seg: 'pending',
    overdueOnly: false,
    repairs: [],
    page: 1,
    pageSize: 10,
    hasMore: true,
    loading: false,
    now: Date.now()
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
    this.startTimer();
    this.reload();
  },

  onHide() { this.clearTimer(); },
  onUnload() { this.clearTimer(); },

  startTimer() {
    this.clearTimer();
    this.timer = setInterval(() => {
      this.setData({ now: Date.now() });
      this.decorate();
    }, 60000);
  },

  clearTimer() {
    if (this.timer) {
      clearInterval(this.timer);
      this.timer = null;
    }
  },

  onSegChange(e) {
    const seg = e.currentTarget.dataset.seg;
    if (seg === this.data.seg) return;
    this.setData({ seg });
    this.reload();
  },

  onOverdueToggle() {
    this.setData({ overdueOnly: !this.data.overdueOnly });
    this.decorate();
  },

  reload() {
    this.setData({ page: 1, hasMore: true, repairs: [] });
    this.loadMore();
  },

  onReachBottom() {
    if (this.data.hasMore && !this.data.loading) this.loadMore();
  },

  loadMore() {
    if (this.data.loading) return;
    this.setData({ loading: true });
    const conf = SEGMENTS.find((s) => s.key === this.data.seg);
    const jobs = conf.statuses.map((st) =>
      app.request(`/api/repairs?status=${st}&pageNum=${this.data.page}&pageSize=${this.data.pageSize}`, 'GET', {}, true)
        .catch(() => null)
    );
    Promise.all(jobs).then((arrs) => {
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
      this.setData({
        repairs: (this.data.page === 1 ? [] : this.data.repairs).concat(records),
        page: this.data.page + 1,
        hasMore,
        loading: false
      });
      this.decorate();
    }).catch(() => this.setData({ loading: false }));
  },

  /** 补充状态文案、超时信息，并应用超时筛选 */
  decorate() {
    const now = this.data.now;
    const base = this.data.repairs.map((r) => {
      const created = toMs(r.createTime);
      const deadline = toMs(r.deadlineAt);
      const overdue = (r.status === 0 || r.status === 1) && deadline != null && now > deadline;
      const overdueMinutes = overdue ? Math.floor((now - deadline) / 60000) : 0;
      let waitText = '';
      if (overdue) {
        waitText = '已超时 ' + fmtDur(overdueMinutes);
      } else if (r.status === 0) {
        const m = created != null ? Math.floor((now - created) / 60000) : 0;
        waitText = '已等待 ' + (m < 1 ? '不足1' : m) + ' 分钟';
      } else if (r.status === 1) {
        const m = created != null ? Math.floor((now - created) / 60000) : 0;
        waitText = '处理中 ' + (m < 1 ? '不足1' : m) + ' 分钟';
      } else {
        waitText = r.finishTime ? '办结时间 ' + app.fmtDateTime(r.finishTime) : '';
      }
      const images = r.images ? String(r.images).split(',') : [];
      return {
        ...r,
        statusText: app.repairStatusText(r.status),
        statusClass: STATUS_CLASS[r.status] || 'tag-gray',
        faultName: app.faultName(r.faultType),
        overdue,
        overdueMinutes,
        waitText,
        timeText: app.fmtDateTime(r.createTime),
        firstImg: images[0] ? (app.globalData.baseUrl + images[0]) : ''
      };
    });
    // 超时工单优先，且超时越久越靠前；其余按 id 倒序（新单在前）
    base.sort((a, b) => {
      if (a.overdue && !b.overdue) return -1;
      if (!a.overdue && b.overdue) return 1;
      if (a.overdue && b.overdue) return b.overdueMinutes - a.overdueMinutes;
      return (b.id || 0) - (a.id || 0);
    });
    const list = this.data.overdueOnly ? base.filter((r) => r.overdue) : base;
    this.setData({ viewList: list });
  },

  goDetail(e) {
    wx.navigateTo({ url: '/pages/repair-detail/repair-detail?id=' + e.currentTarget.dataset.id });
  },

  /** 快捷受理 */
  assign(e) {
    const id = e.currentTarget.dataset.id;
    app.request('/api/repairs/' + id + '/assign', 'PUT')
      .then(() => {
        wx.showToast({ title: '已受理' });
        this.reload();
      })
      .catch(() => {});
  },

  previewImg(e) {
    const url = e.currentTarget.dataset.url;
    if (!url) return;
    wx.previewImage({ urls: [url] });
  },

  onPullDownRefresh() {
    this.reload();
    wx.stopPullDownRefresh();
  }
});
