/**
 * 用户模式 - 我的骑行订单
 * 路线做标题、状态标签、时间/时长/车辆编号、金额、申诉
 * 进行中订单整卡可点回骑行页，并实时计费（前端仅呈现，结算以服务端为准）
 */
const app = getApp();

/** 与后端 application.yml 的 bike.billing 保持一致，仅用于前端预估展示 */
const BILLING = { basePrice: 1.5, baseMinutes: 15, unitPrice: 1, unitMinutes: 15 };

function pad(n) { return (n < 10 ? '0' + n : '' + n); }

/** 月-日 时:分 */
function fmtMdTime(v) {
  if (!v) return '-';
  const d = new Date(v);
  if (isNaN(d.getTime())) return String(v);
  return (d.getMonth() + 1) + '-' + d.getDate() + ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
}

/** 时:分 */
function fmtHm(v) {
  if (!v) return '-';
  const d = new Date(v);
  if (isNaN(d.getTime())) return String(v);
  return pad(d.getHours()) + ':' + pad(d.getMinutes());
}

/** 与后端 RideOrderServiceImpl.calcFee 同规则 */
function calcFee(minutes) {
  if (minutes <= BILLING.baseMinutes) return BILLING.basePrice;
  const extra = minutes - BILLING.baseMinutes;
  const units = Math.ceil(extra / BILLING.unitMinutes);
  return BILLING.basePrice + BILLING.unitPrice * units;
}

Page({
  data: {
    filter: 'all',
    orders: []
  },

  /** 全量订单（未过滤），用于筛选与实时刷新 */
  allOrders: [],
  timer: null,

  onShow() {
    if (!app.isLogin()) {
      wx.redirectTo({ url: '/pages/login/login' });
      return;
    }
    this.load();
  },

  onHide() {
    this.stopTimer();
  },

  onUnload() {
    this.stopTimer();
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

        // 批量补车辆编号
        const bikeIds = [];
        const seen = {};
        records.forEach((o) => {
          if (o.bikeId != null && !seen[o.bikeId]) { seen[o.bikeId] = 1; bikeIds.push(o.bikeId); }
        });
        const apply = (bikeMap) => {
          this.allOrders = records
            .map((o) => this.buildItem(o, nameMap, (bikeMap && bikeMap[o.bikeId]) || ''))
            .sort((a, b) => a.status - b.status); // 进行中置顶
          this.refresh();
          this.startTimer();
        };

        if (!bikeIds.length) {
          apply({});
        } else {
          Promise.all(bikeIds.map((id) => app.request('/api/bikes/' + id, 'GET', {}, true).catch(() => null)))
            .then((list) => {
              const bikeMap = {};
              (list || []).forEach((b) => { if (b) bikeMap[b.id] = b.bikenumber; });
              apply(bikeMap);
            })
            .catch(() => apply({}));
        }
      })
      .catch(() => { })
      .finally(() => wx.hideLoading());
  },

  /** 构造单个订单的静态字段 */
  buildItem(o, nameMap, bikeNumber) {
    const riding = o.status === 0;
    // 申诉状态：0无 1申诉中 2已退款
    const appealStatus = o.appealStatus || 0;
    let statusText = riding ? '骑行中' : '已完成';
    let statusClass = riding ? 'st-riding' : 'st-done';
    if (!riding && appealStatus === 1) {
      statusText = '申诉中';
      statusClass = 'st-appeal';
    } else if (!riding && appealStatus === 2) {
      statusText = '已退款';
      statusClass = 'st-refund';
    }
    return {
      id: o.id,
      orderNo: o.orderNo,
      status: o.status,
      appealStatus: appealStatus,
      bikeId: o.bikeId,
      bikeNumber: bikeNumber || '',
      startMs: o.startTime ? new Date(o.startTime).getTime() : 0,
      endMs: o.endTime ? new Date(o.endTime).getTime() : 0,
      duration: o.duration,
      amount: o.amount,
      startName: nameMap[o.startStationId] || '起点',
      endName: o.endStationId ? (nameMap[o.endStationId] || '终点') : '骑行中',
      statusText: statusText,
      statusClass: statusClass,
      // 实时计算的展示字段
      timeText: '',
      durationText: '',
      amountText: ''
    };
  },

  /** 刷新全量订单的实时字段并应用筛选 */
  refresh() {
    this.allOrders.forEach((item) => {
      if (item.status === 0) {
        const elapsed = Math.max(0, Date.now() - item.startMs);
        const minutes = Math.max(1, Math.floor(elapsed / 60000));
        item.timeText = fmtMdTime(item.startMs);
        item.durationText = '已骑 ' + minutes + ' 分钟';
        item.amountText = calcFee(minutes).toFixed(2);
      } else {
        item.timeText = this.rangeText(item.startMs, item.endMs);
        item.durationText = (item.duration == null) ? '-' : item.duration + ' 分钟';
        item.amountText = (item.amount == null || item.amount === '') ? '-' : item.amount + ' 元';
      }
    });
    this.applyFilter();
  },

  /** 已完成订单时间：同一天缩略为 12-13 21:38 ~ 21:38 */
  rangeText(startMs, endMs) {
    if (!startMs) return '-';
    const s = new Date(startMs);
    const e = endMs ? new Date(endMs) : null;
    if (!e || isNaN(e.getTime())) return fmtMdTime(startMs);
    const sameDay = s.getFullYear() === e.getFullYear()
      && s.getMonth() === e.getMonth()
      && s.getDate() === e.getDate();
    if (sameDay) return fmtMdTime(startMs) + ' ~ ' + fmtHm(endMs);
    return fmtMdTime(startMs) + ' ~ ' + fmtMdTime(endMs);
  },

  startTimer() {
    this.stopTimer();
    if (this.allOrders.some((o) => o.status === 0)) {
      this.timer = setInterval(() => this.refresh(), 30000);
    }
  },

  stopTimer() {
    if (this.timer) { clearInterval(this.timer); this.timer = null; }
  },

  onFilter(e) {
    const filter = e.currentTarget.dataset.filter;
    if (filter === this.data.filter) return;
    this.setData({ filter: filter });
    this.applyFilter();
  },

  applyFilter() {
    const f = this.data.filter;
    const list = this.allOrders.filter((o) => {
      if (f === 'riding') return o.status === 0;
      if (f === 'done') return o.status !== 0;
      return true;
    });
    this.setData({ orders: list });
  },

  /** 整卡点击：进行中订单回骑行页 */
  onOrderTap(e) {
    const id = e.currentTarget.dataset.id;
    const item = this.allOrders.find((o) => o.id === id);
    if (item && item.status === 0) {
      wx.redirectTo({ url: '/pages/ride/ride' });
    }
  },

  goWallet() {
    wx.navigateTo({ url: '/pages/wallet/wallet' });
  },

  goAppeal(e) {
    const { id, no } = e.currentTarget.dataset;
    wx.navigateTo({ url: '/pages/appeal/appeal?orderId=' + id + '&orderNo=' + encodeURIComponent(no || '') });
  },

  onPullDownRefresh() {
    this.stopTimer();
    this.load();
    wx.stopPullDownRefresh();
  }
});
