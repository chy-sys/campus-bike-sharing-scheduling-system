/**
 * 用户模式 - 我的骑行订单
 * 路线做标题、状态标签、时间/时长/车辆编号、金额、申诉
 * 进行中订单整卡可点回骑行页，并实时计费（规则来自后端，前端仅呈现）
 * 已完成/待支付订单点击查看计费明细，金额构成可回溯
 */
const app = getApp();

function pad(n) { return (n < 10 ? '0' + n : '' + n); }

function num(v, def) {
  const n = Number(v);
  return isNaN(n) ? def : n;
}

function money(v) {
  return num(v, 0).toFixed(2);
}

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

/** 按后端规则计算费用，规则未加载时返回 null */
function calcFee(minutes, rules) {
  if (!rules) return null;
  const baseMinutes = num(rules.baseMinutes, 30);
  const unitMinutes = num(rules.unitMinutes, 15);
  let amount = num(rules.basePrice, 0);
  if (minutes > baseMinutes) {
    amount += num(rules.unitPrice, 0) * Math.ceil((minutes - baseMinutes) / unitMinutes);
  }
  const cap = num(rules.capPrice, 0);
  if (cap > 0 && amount > cap) {
    amount = cap;
  }
  return amount;
}

Page({
  data: {
    filter: 'all',
    orders: [],
    rules: null,
    ruleText: '',
    detailVisible: false,
    detail: null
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
      app.request('/api/stations/all', 'GET', {}, true).catch(() => []),
      app.getPricingRules()
    ])
      .then(([page, stations, rules]) => {
        const nameMap = {};
        (stations || []).forEach((s) => { nameMap[s.id] = s.name; });
        const records = (page && page.records) || [];
        this.setData({ rules: rules, ruleText: rules ? rules.ruleText : '' });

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
    const unpaid = o.status === 3;
    // 申诉状态：0无 1申诉中 2已退款
    const appealStatus = o.appealStatus || 0;
    let statusText = riding ? '骑行中' : '已完成';
    let statusClass = riding ? 'st-riding' : 'st-done';
    if (unpaid) {
      statusText = '待支付';
      statusClass = 'st-unpaid';
    } else if (!riding && appealStatus === 1) {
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
      baseAmount: o.baseAmount,
      extraAmount: o.extraAmount,
      capDiscount: o.capDiscount,
      dispatchAmount: o.dispatchAmount,
      billingRule: o.billingRule,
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
        const fee = calcFee(minutes, this.data.rules);
        item.timeText = fmtMdTime(item.startMs);
        item.durationText = '已骑 ' + minutes + ' 分钟';
        // 规则未加载时用服务端返回的实时金额兜底
        item.amountText = fee == null ? money(item.amount) : money(fee);
      } else {
        const total = num(item.amount, 0) + num(item.dispatchAmount, 0);
        item.timeText = this.rangeText(item.startMs, item.endMs);
        item.durationText = (item.duration == null) ? '-' : item.duration + ' 分钟';
        item.amountText = money(total);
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

  /** 整卡点击：进行中订单回骑行页，其余查看计费明细 */
  onOrderTap(e) {
    const id = e.currentTarget.dataset.id;
    const item = this.allOrders.find((o) => o.id === id);
    if (!item) return;
    if (item.status === 0) {
      wx.redirectTo({ url: '/pages/ride/ride' });
      return;
    }
    this.showDetail(item);
  },

  /** 计费明细：优先用订单里的规则快照，改价后历史账单不变样 */
  showDetail(item) {
    const billing = this.parseBilling(item.billingRule);
    const lines = [];
    if (billing) {
      lines.push({ label: '起步价（含前 ' + billing.baseMinutes + ' 分钟）', value: '¥' + money(billing.baseAmount) });
      if (num(billing.extraUnits, 0) > 0) {
        lines.push({
          label: '超出 ' + billing.extraUnits + ' 个计费单元 × ¥' + money(billing.unitPrice),
          value: '¥' + money(billing.extraAmount)
        });
      }
      if (num(billing.capDiscount, 0) > 0) {
        lines.push({ label: '封顶减免', value: '-¥' + money(billing.capDiscount) });
      }
      if (num(billing.dispatchAmount, 0) > 0) {
        lines.push({ label: '围栏外调度费', value: '¥' + money(billing.dispatchAmount) });
      }
    } else {
      lines.push({ label: '骑行费用', value: '¥' + money(item.amount) });
      if (num(item.dispatchAmount, 0) > 0) {
        lines.push({ label: '围栏外调度费', value: '¥' + money(item.dispatchAmount) });
      }
    }
    const total = num(item.amount, 0) + num(item.dispatchAmount, 0);
    this.setData({
      detailVisible: true,
      detail: {
        ...item,
        totalText: money(total),
        lines: lines,
        ruleSnapshot: (billing && billing.ruleText) || this.data.ruleText || '按还车时计费规则计收'
      }
    });
  },

  parseBilling(raw) {
    if (!raw) return null;
    if (typeof raw === 'object') return raw;
    try {
      return JSON.parse(raw);
    } catch (e) {
      return null;
    }
  },

  closeDetail() {
    this.setData({ detailVisible: false, detail: null });
  },

  noop() { },

  /** 待支付订单：先确认再支付 */
  onPayTap(e) {
    const id = e.currentTarget.dataset.id;
    const item = this.allOrders.find((o) => o.id === id);
    if (!item) return;
    const total = money(num(item.amount, 0) + num(item.dispatchAmount, 0));
    wx.showModal({
      title: '支付账单',
      content: '本次骑行应付 ¥' + total + '，支付后订单完成',
      confirmText: '确认支付',
      cancelText: '稍后',
      confirmColor: '#10C9AE',
      success: (res) => {
        if (res.confirm) {
          this.payOrder(item.id);
        }
      }
    });
  },

  onDetailPay(e) {
    this.payOrder(e.currentTarget.dataset.id);
  },

  payOrder(id) {
    app.request('/api/orders/' + id + '/pay', 'PUT', {}, true)
      .then(() => {
        wx.showToast({ title: '支付成功', icon: 'success' });
        this.setData({ detailVisible: false, detail: null });
        this.load();
      })
      .catch((err) => {
        const msg = (err && err.msg) || '支付失败，请稍后重试';
        if (msg.indexOf('余额不足') >= 0) {
          wx.showModal({
            title: '余额不足',
            content: msg + '\n请先充值后再支付',
            confirmText: '去充值',
            cancelText: '稍后',
            confirmColor: '#10C9AE',
            success: (res) => {
              if (res.confirm) {
                this.setData({ detailVisible: false, detail: null });
                wx.navigateTo({ url: '/pages/wallet/wallet' });
              }
            }
          });
        } else {
          wx.showToast({ title: msg, icon: 'none' });
        }
      });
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
