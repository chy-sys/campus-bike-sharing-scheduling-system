/**
 * 用户模式 - 用车页
 * 扫码/手动选车开锁、骑行中还车结算
 * 扫码约定与 Android 端一致：二维码内容为车辆编号，后端按 keyword 查询
 */
const app = getApp();

/** 时间格式化：后端返回毫秒时间戳 */
function fmtTime(v) {
  if (!v) return '-';
  const d = new Date(v);
  if (isNaN(d.getTime())) return String(v);
  const pad = (n) => (n < 10 ? '0' + n : '' + n);
  return (d.getMonth() + 1) + '-' + d.getDate() + ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
}

Page({
  data: {
    riding: null,
    stations: [],
    bikes: [],
    pickedBikeIndex: -1,
    pickedBikeLabel: '',
    endStationIndex: -1,
    endStationLabel: ''
  },

  onShow() {
    if (!app.isLogin()) {
      wx.redirectTo({ url: '/pages/login/login' });
      return;
    }
    this.init();
  },

  init() {
    wx.showLoading({ title: '加载中' });
    Promise.all([
      app.request('/api/stations/all'),
      app.request('/api/bikes', 'GET', { pageNum: 1, pageSize: 100, status: 1 }),
      app.request('/api/orders', 'GET', { pageNum: 1, pageSize: 1, status: 0 }, true).catch(() => null)
    ])
      .then(([stations, bikePage, ridePage]) => {
        const stationList = stations || [];
        const nameMap = {};
        stationList.forEach((s) => { nameMap[s.id] = s.name; });

        const records = (bikePage && bikePage.records) || [];
        const ridingRecord = ridePage && ridePage.records && ridePage.records[0];
        if (ridingRecord) {
          ridingRecord.startTimeText = fmtTime(ridingRecord.startTime);
          ridingRecord.startStationName = nameMap[ridingRecord.startStationId] || ('站点' + ridingRecord.startStationId);
        }

        this.setData({
          stations: stationList,
          riding: ridingRecord || null,
          bikes: records.map((b) => ({
            ...b,
            label: b.bikenumber + ' · ' + (nameMap[b.stationId] || '未绑定站点') + ' · 电量' + (b.battery == null ? '-' : b.battery) + '%'
          }))
        });
      })
      .catch(() => { })
      .finally(() => wx.hideLoading());
  },

  /** 扫码开锁 */
  scanRide() {
    wx.scanCode({
      success: (res) => {
        const bikeNumber = (res.result || '').trim();
        if (!bikeNumber) {
          return;
        }
        app.request('/api/bikes', 'GET', { pageNum: 1, pageSize: 10, keyword: bikeNumber })
          .then((data) => {
            const records = (data && data.records) || [];
            if (!records.length) {
              wx.showToast({ title: '未找到车辆：' + bikeNumber, icon: 'none' });
              return;
            }
            const bike = records[0];
            if (bike.status !== 1) {
              wx.showToast({ title: '该车辆当前不可使用', icon: 'none' });
              return;
            }
            this.startRide(bike.id, bike.stationId);
          })
          .catch(() => { });
      },
      fail: () => { }
    });
  },

  onPickBike(e) {
    const idx = Number(e.detail.value);
    this.setData({ pickedBikeIndex: idx, pickedBikeLabel: this.data.bikes[idx].label });
  },

  manualRide() {
    const idx = this.data.pickedBikeIndex;
    if (idx < 0) {
      wx.showToast({ title: '请先选择车辆', icon: 'none' });
      return;
    }
    const bike = this.data.bikes[idx];
    this.startRide(bike.id, bike.stationId);
  },

  /** 开锁用车：POST /api/orders/start */
  startRide(bikeId, stationId) {
    if (!stationId) {
      wx.showToast({ title: '该车辆未绑定站点，暂不可租', icon: 'none' });
      return;
    }
    app.request('/api/orders/start', 'POST', { bikeId: bikeId, startStationId: stationId })
      .then(() => {
        wx.showToast({ title: '开锁成功', icon: 'success' });
        this.setData({ pickedBikeIndex: -1, pickedBikeLabel: '' });
        this.init();
      })
      .catch(() => { });
  },

  onEndStation(e) {
    const idx = Number(e.detail.value);
    this.setData({ endStationIndex: idx, endStationLabel: this.data.stations[idx].name });
  },

  /** 还车结算：PUT /api/orders/{id}/end */
  endRide() {
    const riding = this.data.riding;
    if (!riding) {
      return;
    }
    const idx = this.data.endStationIndex;
    if (idx < 0) {
      wx.showToast({ title: '请选择还车站点', icon: 'none' });
      return;
    }
    const stationId = this.data.stations[idx].id;
    const finish = (longitude, latitude) => {
      const body = { endStationId: stationId };
      if (longitude != null && latitude != null) {
        body.longitude = longitude;
        body.latitude = latitude;
      }
      app.request('/api/orders/' + riding.id + '/end', 'PUT', body)
        .then((order) => {
          wx.showToast({ title: '还车成功，费用 ' + order.amount + ' 元', icon: 'none', duration: 3000 });
          this.setData({ endStationIndex: -1, endStationLabel: '' });
          this.init();
        })
        .catch((err) => {
          wx.showToast({ title: (err && err.msg) || '还车失败', icon: 'none' });
        });
    };

    wx.getLocation({
      type: 'gcj02',
      success: (res) => finish(res.longitude, res.latitude),
      fail: () => finish()
    });
  }
});
