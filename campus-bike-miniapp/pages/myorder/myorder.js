/**
 * 用户模式 - 我的骑行订单
 */
const app = getApp();

const ORDER_STATUS = { 0: '骑行中', 1: '已完成', 2: '已取消' };
const ORDER_STATUS_CLASS = { 0: 'tag-warn', 1: 'tag-ok', 2: 'tag-gray' };

function fmtTime(v) {
  if (!v) return '-';
  const d = new Date(v);
  if (isNaN(d.getTime())) return String(v);
  const pad = (n) => (n < 10 ? '0' + n : '' + n);
  return (d.getMonth() + 1) + '-' + d.getDate() + ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
}

Page({
  data: {
    orders: []
  },

  onShow() {
    if (!app.isLogin()) {
      wx.redirectTo({ url: '/pages/login/login' });
      return;
    }
    this.load();
  },

  load() {
    wx.showLoading({ title: '加载中' });
    Promise.all([
      app.request('/api/orders', 'GET', { pageNum: 1, pageSize: 50 }),
      app.request('/api/stations/all', 'GET', {}, true).catch(() => [])
    ])
      .then(([page, stations]) => {
        const nameMap = {};
        (stations || []).forEach((s) => { nameMap[s.id] = s.name; });
        const records = (page && page.records) || [];
        this.setData({
          orders: records.map((o) => ({
            ...o,
            statusText: ORDER_STATUS[o.status] || '-',
            statusClass: ORDER_STATUS_CLASS[o.status] || 'tag-gray',
            startName: nameMap[o.startStationId] || '-',
            endName: o.endStationId ? (nameMap[o.endStationId] || '-') : '-',
            startTimeText: fmtTime(o.startTime),
            endTimeText: fmtTime(o.endTime),
            amountText: (o.amount == null || o.amount === '') ? '-' : o.amount + ' 元',
            durationText: (o.duration == null) ? '-' : o.duration + ' 分钟'
          }))
        });
      })
      .catch(() => { })
      .finally(() => wx.hideLoading());
  },

  onPullDownRefresh() {
    this.load();
    wx.stopPullDownRefresh();
  },

  goWallet() {
    wx.navigateTo({ url: '/pages/wallet/wallet' });
  },

  goAppeal(e) {
    const { id, no } = e.currentTarget.dataset;
    wx.navigateTo({ url: '/pages/appeal/appeal?orderId=' + id + '&orderNo=' + encodeURIComponent(no || '') });
  }
});
