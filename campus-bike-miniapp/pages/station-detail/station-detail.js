const app = getApp();

const BIKE_STATUS_CLASS = { 0: 'tag-danger', 1: 'tag-ok', 2: 'tag-primary', 3: 'tag-warn' };

Page({
  data: {
    id: null,
    station: null,
    rate: 0,
    rateText: '-',
    rateLabel: '',
    rateClass: 'tag-ok',
    barClass: '',
    advice: '',
    adviceType: '',
    bikes: [],
    showDispatch: false,
    targetId: '',
    targetIndex: 0,
    targetOptions: [],
    targetNames: [],
    count: 1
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
    app.request('/api/stations/' + this.data.id)
      .then((s) => {
        const rate = s.capacity > 0 ? Math.round((s.currentCount / s.capacity) * 100) : 0;
        let rateLabel = '正常';
        let rateClass = 'tag-ok';
        let barClass = '';
        let advice = '负荷正常，无需调度';
        let adviceType = 'ok';
        if (rate > 85) {
          rateLabel = '满负荷';
          rateClass = 'tag-danger';
          barClass = 'meter-danger';
          const out = Math.max(1, Math.round(s.currentCount - s.capacity * 0.5));
          advice = '负荷偏高，建议调出 ' + out + ' 辆';
          adviceType = 'warn';
        } else if (rate < 20) {
          rateLabel = '低负荷';
          rateClass = 'tag-warn';
          barClass = 'meter-warn';
          const inCount = Math.max(1, Math.round(s.capacity * 0.5 - s.currentCount));
          advice = '负荷偏低，建议调入 ' + inCount + ' 辆';
          adviceType = 'warn';
        }
        this.setData({
          station: s,
          rate,
          rateText: rate + '%',
          rateLabel,
          rateClass,
          barClass,
          advice,
          adviceType
        });
      })
      .catch(() => {});

    app.request('/api/bikes?stationId=' + this.data.id + '&pageNum=1&pageSize=50', 'GET', {}, true)
      .then((d) => {
        const records = (d && d.records) || [];
        this.setData({
          bikes: records.map((b) => ({
            ...b,
            statusText: app.bikeStatusText(b.status),
            statusClass: BIKE_STATUS_CLASS[b.status] || 'tag-gray',
            batteryText: b.battery == null ? '-' : b.battery + '%'
          }))
        });
      })
      .catch(() => {});
  },

  goBike(e) {
    wx.navigateTo({ url: '/pages/bike-operation/bike-operation?id=' + e.currentTarget.dataset.id });
  },

  /** 发起调度：本站自动填为调出站点 */
  openDispatch() {
    app.request('/api/stations/all', 'GET', {}, true)
      .then((list) => {
        const options = (list || []).filter((s) => {
          if (s.id === this.data.station.id) return false;
          const rate = s.capacity > 0 ? s.currentCount / s.capacity : 1;
          return rate < 0.5;
        });
        this.setData({
          showDispatch: true,
          targetId: options.length > 0 ? options[0].id : '',
          targetIndex: 0,
          targetOptions: options,
          targetNames: options.map((s) => s.name),
          count: 1
        });
      })
      .catch(() => {});
  },

  closeDispatch() {
    this.setData({ showDispatch: false });
  },

  onTargetChange(e) {
    const idx = e.detail.value;
    const opt = this.data.targetOptions[idx];
    this.setData({ targetIndex: idx, targetId: opt ? opt.id : '' });
  },

  onCount(e) {
    const v = Number(e.detail.value);
    this.setData({ count: isNaN(v) ? 0 : v });
  },

  submitDispatch() {
    const { station, targetId, count } = this.data;
    if (!targetId) {
      wx.showToast({ title: '请选择调入站点', icon: 'none' });
      return;
    }
    if (!count || count <= 0) {
      wx.showToast({ title: '请输入调度数量', icon: 'none' });
      return;
    }
    app.request('/api/dispatch/tasks', 'POST', {
      fromStationId: station.id,
      toStationId: targetId,
      bikeCount: count,
      remark: '站点详情发起调度'
    })
      .then(() => {
        wx.showToast({ title: '调度任务已创建' });
        this.setData({ showDispatch: false });
        this.load();
      })
      .catch((err) => wx.showToast({ title: (err && err.msg) || '创建失败', icon: 'none' }));
  },

  noop() {}
});
