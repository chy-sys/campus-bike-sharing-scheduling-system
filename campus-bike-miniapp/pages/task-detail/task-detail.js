const app = getApp();

const STATUS_CLASS = { 0: 'tag-warn', 1: 'tag-primary', 2: 'tag-ok', 3: 'tag-gray' };

function isAi(source) {
  return source === 'GREEDY' || source === 'TIDAL' || source === 'DYNAMIC';
}

Page({
  data: {
    id: null,
    task: null,
    statusText: '',
    statusClass: '',
    dispatchTime: '-',
    fromStation: null,
    toStation: null,
    markers: [],
    polyline: [],
    priorityText: '',
    showFinish: false,
    realCount: 1,
    remark: '',
    submitting: false,
    timeline: []
  },

  onLoad(options) {
    this.setData({ id: options.id });
  },

  onShow() {
    if (!app.isLogin()) {
      wx.navigateTo({ url: '/pages/login/login' });
      return;
    }
    this.load();
  },

  load() {
    app.request('/api/dispatch/tasks/' + this.data.id)
      .then((task) => {
        this.setData({
          task,
          statusText: app.dispatchStatusText(task.status),
          statusClass: STATUS_CLASS[task.status] || 'tag-gray',
          priorityText: isAi(task.source) ? '高（规则建议）' : '普通',
          dispatchTime: app.fmtDateTime(task.createTime),
          realCount: task.bikeCount || 1,
          timeline: this.buildTimeline(task)
        });
        this.loadStations(task);
      })
      .catch(() => {});
  },

  buildTimeline(task) {
    return [
      { key: 'create', label: '已创建', time: app.fmtDateTime(task.createTime), active: task.status >= 0 },
      { key: 'start', label: '执行中', time: task.status >= 1 ? app.fmtDateTime(task.updateTime) : '—', active: task.status >= 1 },
      { key: 'finish', label: '已完成', time: task.status === 2 ? app.fmtDateTime(task.finishTime) : '—', active: task.status === 2 }
    ];
  },

  loadStations(task) {
    app.request('/api/stations/all', 'GET', {}, true)
      .then((list) => {
        const map = {};
        (list || []).forEach((s) => { map[s.id] = s; });
        const from = map[task.fromStationId];
        const to = map[task.toStationId];
        const markers = [];
        if (from) markers.push({ id: 1, latitude: Number(from.latitude), longitude: Number(from.longitude), width: 28, height: 28, callout: { content: ' 起点 ' + from.name, padding: 6, borderRadius: 8, display: 'ALWAYS', bgColor: '#10C9AE', color: '#fff' } });
        if (to) markers.push({ id: 2, latitude: Number(to.latitude), longitude: Number(to.longitude), width: 28, height: 28, callout: { content: ' 终点 ' + to.name, padding: 6, borderRadius: 8, display: 'ALWAYS', bgColor: '#FF7D00', color: '#fff' } });
        const polyline = (from && to) ? [{ points: [{ latitude: Number(from.latitude), longitude: Number(from.longitude) }, { latitude: Number(to.latitude), longitude: Number(to.longitude) }], color: '#10C9AE', width: 4 }] : [];
        this.setData({ fromStation: from, toStation: to, markers, polyline });
      })
      .catch(() => {});
  },

  onRealCount(e) {
    const v = Number(e.detail.value);
    this.setData({ realCount: isNaN(v) ? 0 : v });
  },

  minus() {
    if (this.data.realCount > 0) this.setData({ realCount: this.data.realCount - 1 });
  },

  plus() {
    this.setData({ realCount: this.data.realCount + 1 });
  },

  onRemark(e) {
    this.setData({ remark: e.detail.value });
  },

  /** 接单 / 开始执行 */
  start() {
    app.request('/api/dispatch/tasks/' + this.data.id + '/start', 'PUT')
      .then(() => {
        wx.showToast({ title: '已接单' });
        this.load();
      })
      .catch(() => {});
  },

  cancelTask() {
    wx.showModal({
      title: '取消任务',
      content: '确认取消该调度任务？',
      success: (res) => {
        if (!res.confirm) return;
        app.request('/api/dispatch/tasks/' + this.data.id + '/cancel', 'PUT')
          .then(() => { wx.showToast({ title: '已取消' }); this.load(); })
          .catch(() => {});
      }
    });
  },

  openFinish() {
    this.setData({ showFinish: true, realCount: this.data.task.bikeCount || 1, remark: '' });
  },

  closeFinish() {
    this.setData({ showFinish: false });
  },

  /** 完成上报 */
  submitFinish() {
    if (this.data.submitting) return;
    if (this.data.realCount <= 0) {
      wx.showToast({ title: '请填写实搬数量', icon: 'none' });
      return;
    }
    this.setData({ submitting: true });
    app.request('/api/dispatch/tasks/' + this.data.id + '/finish', 'PUT', {
      realCount: this.data.realCount,
      remark: this.data.remark
    })
      .then(() => {
        wx.showToast({ title: '完成上报成功' });
        this.setData({ showFinish: false, submitting: false });
        this.load();
      })
      .catch(() => this.setData({ submitting: false }));
  },

  /** 一键导航：以目标站点为终点 */
  navigate() {
    const to = this.data.toStation;
    if (!to) {
      wx.showToast({ title: '暂无站点坐标', icon: 'none' });
      return;
    }
    wx.openLocation({
      latitude: Number(to.latitude),
      longitude: Number(to.longitude),
      name: to.name,
      address: to.area || '',
      scale: 16
    });
  },

  noop() {}
});
