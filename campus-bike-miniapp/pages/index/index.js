const app = getApp();

function maskPhone(phone) {
  if (!phone) return '-';
  const s = String(phone);
  if (s.length !== 11) return s;
  return s.slice(0, 3) + '****' + s.slice(7);
}

Page({
  data: {
    userInfo: null,
    roleName: '',
    avatarText: '运',
    phoneMasked: '',
    stats: null,
    turnoverText: '-',
    faultRateText: '-',
    finishRateText: '-',
    todos: { task: 0, repair: 0, warn: 0 },
    dynamics: [],
    unread: 0,
    showSuggest: false,
    suggestList: [],
    offline: false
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
    this.setData({
      userInfo: u,
      roleName: app.roleName(u.role),
      avatarText: (u.userName || '运').slice(0, 1),
      phoneMasked: maskPhone(u.phone)
    });
    this.refresh();
  },

  onPullDownRefresh() {
    this.refresh();
    wx.stopPullDownRefresh();
  },

  refresh() {
    this.loadProfile();
    this.loadStats();
    this.loadTodos();
    this.loadDynamics();
    this.loadUnread();
  },

  loadProfile() {
    app.request('/api/users/profile', 'GET', {}, true)
      .then((p) => {
        if (!p) return;
        const u = Object.assign({}, app.globalData.userInfo || {}, {
          userName: p.username,
          phone: p.phone,
          role: p.role
        });
        app.globalData.userInfo = u;
        wx.setStorageSync('userInfo', u);
        this.setData({
          userInfo: u,
          roleName: app.roleName(u.role),
          avatarText: (u.userName || '运').slice(0, 1),
          phoneMasked: maskPhone(u.phone)
        });
      })
      .catch(() => {});
  },

  loadStats() {
    app.request('/api/stats/overview', 'GET', {}, true)
      .then((data) => {
        const turnover = data.bikeTurnoverRate;
        this.setData({
          stats: data,
          turnoverText: turnover == null ? '-' : Number(turnover).toFixed(2),
          faultRateText: app.pct(data.faultRate),
          finishRateText: app.pct(data.repairFinishRate)
        });
      })
      .catch(() => this.setData({ offline: true }));
  },

  loadTodos() {
    // 待接任务
    app.request('/api/dispatch/tasks?status=0&pageNum=1&pageSize=1', 'GET', {}, true)
      .then((d) => this.setData({ 'todos.task': (d && d.total) || 0 }))
      .catch(() => {});
    // 待处理工单
    app.request('/api/repairs?status=0&pageNum=1&pageSize=1', 'GET', {}, true)
      .then((d) => this.setData({ 'todos.repair': (d && d.total) || 0 }))
      .catch(() => {});
    // 预警站点（负荷率 > 80%）
    app.request('/api/stations/all', 'GET', {}, true)
      .then((list) => {
        const warn = (list || []).filter((s) => s.capacity > 0 && s.currentCount / s.capacity > 0.8).length;
        this.setData({ 'todos.warn': warn });
      })
      .catch(() => {});
  },

  loadDynamics() {
    Promise.all([
      app.request('/api/dispatch/tasks?pageNum=1&pageSize=5', 'GET', {}, true).catch(() => null),
      app.request('/api/repairs?pageNum=1&pageSize=5', 'GET', {}, true).catch(() => null)
    ]).then(([tasks, repairs]) => {
      const list = [];
      ((tasks && tasks.records) || []).forEach((t) => {
        list.push({
          key: 'task-' + t.id,
          type: 'task',
          icon: '调',
          text: '调度任务 #' + t.id + ' · ' + app.dispatchStatusText(t.status),
          time: app.timeAgo(t.createTime),
          id: t.id
        });
      });
      ((repairs && repairs.records) || []).forEach((r) => {
        list.push({
          key: 'repair-' + r.id,
          type: 'repair',
          icon: '修',
          text: '报修工单 #' + r.id + ' · ' + app.repairStatusText(r.status),
          time: app.timeAgo(r.createTime),
          id: r.id
        });
      });
      list.sort((a, b) => (a.time < b.time ? 1 : -1));
      this.setData({ dynamics: list.slice(0, 5) });
    });
  },

  loadUnread() {
    app.request('/api/messages?limit=30', 'GET', {}, true)
      .then((list) => {
        const read = wx.getStorageSync('msgReadIds') || [];
        const unread = (list || []).filter((m) => read.indexOf(m.id) < 0).length;
        this.setData({ unread });
      })
      .catch(() => {});
  },

  /** 待办点击直达 */
  goTodo(e) {
    const type = e.currentTarget.dataset.type;
    if (type === 'task') wx.switchTab({ url: '/pages/dispatch/dispatch' });
    else if (type === 'repair') wx.switchTab({ url: '/pages/repair/repair' });
    else wx.navigateTo({ url: '/pages/station/station' });
  },

  /** 快捷入口 */
  goQuick(e) {
    const key = e.currentTarget.dataset.key;
    if (key === 'scan') wx.navigateTo({ url: '/pages/scan/scan' });
    else if (key === 'station') wx.navigateTo({ url: '/pages/station/station' });
    else if (key === 'bike') wx.navigateTo({ url: '/pages/bike/bike' });
    else if (key === 'stats') wx.navigateTo({ url: '/pages/statistics/statistics' });
    else if (key === 'suggest') this.openSuggest();
  },

  goMessages() {
    wx.navigateTo({ url: '/pages/messages/messages' });
  },

  goDynamic(e) {
    const { type, id } = e.currentTarget.dataset;
    if (type === 'task') wx.navigateTo({ url: '/pages/task-detail/task-detail?id=' + id });
    else wx.navigateTo({ url: '/pages/repair-detail/repair-detail?id=' + id });
  },

  /** 调度建议半屏弹层 */
  openSuggest() {
    this.setData({ showSuggest: true, suggestList: [] });
    app.request('/api/dispatch/suggest', 'GET', {}, true)
      .then((list) => {
        this.setData({
          suggestList: (list || []).map((s) => ({
            ...s,
            fromRateText: Math.round((s.fromRate || 0) * 100) + '%',
            toRateText: Math.round((s.toRate || 0) * 100) + '%'
          }))
        });
      })
      .catch(() => {});
  },

  closeSuggest() {
    this.setData({ showSuggest: false });
  },

  adoptSuggest(e) {
    const item = this.data.suggestList[e.currentTarget.dataset.index];
    if (!item) return;
    app.request('/api/dispatch/tasks', 'POST', {
      fromStationId: item.fromStationId,
      toStationId: item.toStationId,
      bikeCount: item.bikeCount,
      remark: '规则建议一键创建'
    })
      .then(() => {
        wx.showToast({ title: '调度任务已创建' });
        this.setData({ showSuggest: false });
        this.loadTodos();
      })
      .catch((err) => wx.showToast({ title: (err && err.msg) || '创建失败', icon: 'none' }));
  },

  noop() {}
});
