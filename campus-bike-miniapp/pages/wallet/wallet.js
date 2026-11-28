const app = getApp();

const TYPE_TEXT = {
  RECHARGE: '充值',
  PAY: '骑行消费',
  REFUND: '退款',
  FINE: '违停扣费'
};

function fmtTime(v) {
  if (!v) return '-';
  const d = new Date(v);
  if (isNaN(d.getTime())) return String(v);
  const pad = (n) => (n < 10 ? '0' + n : '' + n);
  return (d.getMonth() + 1) + '-' + d.getDate() + ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
}

Page({
  data: {
    balance: '0.00',
    amount: '',
    transactions: []
  },

  onShow() {
    if (!app.isLogin()) {
      wx.redirectTo({ url: '/pages/login/login' });
      return;
    }
    this.load();
  },

  load() {
    return Promise.all([
      app.request('/api/users/profile'),
      app.request('/api/wallet/transactions')
    ]).then(([user, list]) => {
      const transactions = (list || []).map((t) => {
        const amount = Number(t.amount || 0);
        return {
          ...t,
          typeText: TYPE_TEXT[t.type] || t.type,
          timeText: fmtTime(t.createTime),
          amountText: (amount > 0 ? '+' : '') + amount.toFixed(2),
          amountClass: amount >= 0 ? 'income' : 'expense'
        };
      });
      this.setData({
        balance: Number(user.balance || 0).toFixed(2),
        transactions
      });
    }).catch(() => { });
  },

  onAmount(e) {
    this.setData({ amount: e.detail.value });
  },

  recharge() {
    const amount = Number(this.data.amount);
    if (!amount || amount <= 0) {
      wx.showToast({ title: '请输入正确金额', icon: 'none' });
      return;
    }
    app.request('/api/wallet/recharge', 'POST', { amount })
      .then(() => {
        wx.showToast({ title: '充值成功' });
        this.setData({ amount: '' });
        this.load();
      })
      .catch(() => { });
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh());
  }
});
