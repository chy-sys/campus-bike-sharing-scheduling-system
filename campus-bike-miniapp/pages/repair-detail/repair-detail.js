const app = getApp();

const STATUS_CLASS = { 0: 'tag-warn', 1: 'tag-primary', 2: 'tag-ok', 3: 'tag-gray' };
const FAULT_TYPES = ['刹车失灵', '轮胎损坏', '链条故障', '电量不足', '其他'];

function toMs(value) {
  if (!value && value !== 0) return null;
  if (typeof value === 'number') return value;
  const d = new Date(String(value).replace(/-/g, '/').replace('T', ' ').replace(/\.\d+/, '').replace(/\+.*$/, ''));
  return isNaN(d.getTime()) ? null : d.getTime();
}

Page({
  data: {
    id: null,
    order: null,
    statusText: '',
    statusClass: 'tag-gray',
    faultName: '',
    images: [],
    useText: '',
    now: Date.now(),
    showFinish: false,
    fixChoice: '',
    unfixReason: '',
    handleResult: '',
    handlePhotos: [],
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
    this.startTimer();
  },

  onHide() { this.clearTimer(); },
  onUnload() { this.clearTimer(); },

  startTimer() {
    this.clearTimer();
    this.timer = setInterval(() => {
      this.setData({ now: Date.now() });
      this.computeUseText();
    }, 60000);
  },

  clearTimer() {
    if (this.timer) { clearInterval(this.timer); this.timer = null; }
  },

  load() {
    app.request('/api/repairs/' + this.data.id)
      .then((order) => {
        const images = order.images ? String(order.images).split(',').filter(Boolean).map((p) => app.globalData.baseUrl + p) : [];
        this.setData({
          order,
          statusText: app.repairStatusText(order.status),
          statusClass: STATUS_CLASS[order.status] || 'tag-gray',
          faultName: app.faultName(order.faultType),
          images,
          reportTimeText: app.fmtDateTime(order.createTime),
          timeline: this.buildTimeline(order)
        });
        this.computeUseText();
      })
      .catch(() => {});
  },

  buildTimeline(order) {
    return [
      { label: '报修', time: app.fmtDateTime(order.createTime), active: true },
      { label: '受理', time: order.status >= 1 ? app.fmtDateTime(order.updateTime) : '—', active: order.status >= 1 },
      { label: '办结', time: (order.status === 2 || order.status === 3) ? app.fmtDateTime(order.finishTime) : '—', active: order.status === 2 || order.status === 3 }
    ];
  },

  computeUseText() {
    const created = toMs(this.data.order && this.data.order.createTime);
    if (created == null) return;
    const diff = Math.max(0, this.data.now - created);
    const min = Math.floor(diff / 60000);
    if (min < 60) {
      this.setData({ useText: '已用时 ' + (min < 1 ? '不足1' : min) + ' 分钟' });
    } else {
      this.setData({ useText: '已用时 ' + Math.floor(min / 60) + ' 小时 ' + (min % 60) + ' 分' });
    }
  },

  previewImage(e) {
    const url = e.currentTarget.dataset.url;
    const urls = e.currentTarget.dataset.urls || [url];
    wx.previewImage({ current: url, urls });
  },

  /** 一键导航到报修位置 */
  navigate() {
    const o = this.data.order;
    if (!o || o.latitude == null || o.longitude == null) {
      wx.showToast({ title: '暂无位置信息', icon: 'none' });
      return;
    }
    wx.openLocation({ latitude: Number(o.latitude), longitude: Number(o.longitude), name: '报修位置', scale: 16 });
  },

  /** 受理 */
  assign() {
    app.request('/api/repairs/' + this.data.id + '/assign', 'PUT')
      .then(() => { wx.showToast({ title: '已受理' }); this.load(); })
      .catch(() => {});
  },

  openFinish() {
    this.setData({ showFinish: true, fixChoice: '', unfixReason: '' });
  },

  closeFinish() {
    this.setData({ showFinish: false });
  },

  chooseFix(e) {
    this.setData({ fixChoice: e.currentTarget.dataset.v });
  },

  onUnfixReason(e) {
    this.setData({ unfixReason: e.detail.value });
  },

  onHandleResult(e) {
    this.setData({ handleResult: e.detail.value });
  },

  /** 处理照片（本地预览，作为闭环证据留存） */
  addHandlePhoto() {
    wx.chooseMedia({
      count: 3,
      mediaType: ['image'],
      success: (res) => {
        const paths = res.tempFiles.map((f) => f.tempFilePath);
        this.setData({ handlePhotos: this.data.handlePhotos.concat(paths).slice(0, 3) });
      }
    });
  },

  removeHandlePhoto(e) {
    const idx = e.currentTarget.dataset.index;
    const list = this.data.handlePhotos.slice();
    list.splice(idx, 1);
    this.setData({ handlePhotos: list });
  },

  /** 办结提交 */
  submitFinish() {
    const { fixChoice, unfixReason, handleResult } = this.data;
    if (!fixChoice) {
      wx.showToast({ title: '请选择办结结果', icon: 'none' });
      return;
    }
    if (fixChoice === 'unfix' && !unfixReason.trim()) {
      wx.showToast({ title: '无法修复时原因必填', icon: 'none' });
      return;
    }
    const fixed = fixChoice === 'fix';
    app.request('/api/repairs/' + this.data.id + '/finish', 'PUT', {
      fixed,
      handleResult: handleResult || (fixed ? '现场检修完成，车辆恢复可用' : unfixReason)
    })
      .then(() => {
        wx.showToast({ title: '工单已办结' });
        this.setData({ showFinish: false });
        this.load();
      })
      .catch(() => {});
  },

  noop() {}
});
