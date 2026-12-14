const app = getApp();

const BIKE_STATUS_CLASS = { 0: 'tag-danger', 1: 'tag-ok', 2: 'tag-primary', 3: 'tag-warn' };
const FAULT_TYPES = ['刹车失灵', '轮胎损坏', '链条故障', '电量不足', '其他'];
const STATUS_OPTIONS = [
  { value: 1, label: '可用' },
  { value: 3, label: '维修中' },
  { value: 0, label: '故障' }
];

Page({
  data: {
    id: null,
    bike: null,
    statusText: '',
    statusClass: 'tag-gray',
    batteryText: '-',
    batteryWidth: 0,
    batteryClass: '',
    stationName: '-',
    updateTimeText: '-',
    readOnly: false,
    showFault: false,
    showStatus: false,
    faultTypes: FAULT_TYPES,
    statusOptions: STATUS_OPTIONS.map((o) => o.label),
    opLog: [],
    markers: [],
    center: { latitude: 22.8437, longitude: 108.2913 },
    hasLocation: false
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
    app.request('/api/bikes/' + this.data.id)
      .then((bike) => {
        const battery = bike.battery == null ? null : Number(bike.battery);
        let batteryClass = '';
        if (battery == null) batteryClass = '';
        else if (battery < 20) batteryClass = 'meter-danger';
        else if (battery < 50) batteryClass = 'meter-warn';
        const hasLocation = bike.latitude != null && bike.longitude != null;
        this.setData({
          bike,
          statusText: app.bikeStatusText(bike.status),
          statusClass: BIKE_STATUS_CLASS[bike.status] || 'tag-gray',
          batteryText: battery == null ? '-' : battery + '%',
          batteryWidth: battery == null ? 0 : Math.max(0, Math.min(100, battery)),
          batteryClass,
          updateTimeText: app.fmtDateTime(bike.updateTime),
          readOnly: bike.status === 2,
          hasLocation,
          markers: hasLocation ? [{ id: 1, latitude: Number(bike.latitude), longitude: Number(bike.longitude), width: 24, height: 24 }] : [],
          center: hasLocation ? { latitude: Number(bike.latitude), longitude: Number(bike.longitude) } : this.data.center,
          opLog: this.readLog()
        });
        this.loadStationName(bike.stationId);
      })
      .catch(() => {});
  },

  loadStationName(stationId) {
    if (!stationId) {
      this.setData({ stationName: '未绑定' });
      return;
    }
    app.request('/api/stations/all', 'GET', {}, true)
      .then((list) => {
        const s = (list || []).find((x) => x.id === stationId);
        this.setData({ stationName: s ? s.name : ('站点#' + stationId) });
      })
      .catch(() => {});
  },

  changeStatus(status, label) {
    app.request('/api/bikes/' + this.data.id + '/status?status=' + status, 'PUT')
      .then(() => {
        wx.showToast({ title: label + '成功' });
        this.addLog(label);
        this.load();
      })
      .catch(() => {});
  },

  /** 上架 / 下架 */
  toggleShelf() {
    if (this.data.readOnly) return;
    const isRepairing = this.data.bike.status === 3;
    wx.showModal({
      title: isRepairing ? '上架' : '下架',
      content: isRepairing ? '确认上架该车辆（恢复可用）？' : '确认下架该车辆（置为维修中）？',
      success: (r) => {
        if (r.confirm) this.changeStatus(isRepairing ? 1 : 3, isRepairing ? '上架' : '下架');
      }
    });
  },

  /** 换电 */
  changeBattery() {
    if (this.data.readOnly) return;
    wx.showModal({
      title: '换电',
      content: '确认换电，将电量置满 100%？',
      success: (r) => {
        if (!r.confirm) return;
        app.request('/api/bikes/' + this.data.id + '/battery?battery=100', 'PUT')
          .then(() => {
            wx.showToast({ title: '换电完成' });
            this.addLog('换电');
            this.load();
          })
          .catch(() => {});
      }
    });
  },

  openFault() {
    if (this.data.readOnly) return;
    this.setData({ showFault: true });
  },

  chooseFault(e) {
    const idx = e.currentTarget.dataset.index;
    const name = FAULT_TYPES[idx];
    this.setData({ showFault: false });
    this.changeStatus(0, '标记故障（' + name + '）');
  },

  closeFault() {
    this.setData({ showFault: false });
  },

  openStatus() {
    if (this.data.readOnly) return;
    this.setData({ showStatus: true });
  },

  chooseStatus(e) {
    const idx = e.detail.value;
    const opt = STATUS_OPTIONS[idx];
    this.setData({ showStatus: false });
    this.changeStatus(opt.value, '状态更新（' + opt.label + '）');
  },

  closeStatus() {
    this.setData({ showStatus: false });
  },

  /** 本地操作记录 */
  readLog() {
    return wx.getStorageSync('bikeOpLog_' + this.data.id) || [];
  },

  addLog(text) {
    let log = this.readLog();
    log.unshift({ text, time: app.fmtDateTime(Date.now(), true) });
    log = log.slice(0, 10);
    wx.setStorageSync('bikeOpLog_' + this.data.id, log);
    this.setData({ opLog: log });
  },

  noop() {}
});
