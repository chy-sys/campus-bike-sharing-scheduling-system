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
    transactions: [],
    rules: null,
    ruleText: '',
    detailText: ''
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
      app.request('/api/wallet/transactions'),
      app.getPricingRules()
    ]).then(([user, list, rules]) => {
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
        transactions,
        rules: rules,
        ruleText: rules ? rules.ruleText : '',
        detailText: rules ? rules.detailText : ''
      });
    }).catch(() => { });
  },

  /** 计费规则入口：弹层展示，不单独占用一个页面 */
  showRuleDetail() {
    if (!this.data.detailText) {
      wx.showToast({ title: '计费规则加载中，请稍后重试', icon: 'none' });
      return;
    }
    wx.showModal({
      title: '计费规则',
      content: this.data.detailText,
      showCancel: false,
      confirmText: '我知道了',
      confirmColor: '#10C9AE'
    });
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
  },

  /** 退出登录：清除本地登录态并回到登录页 */
  logout() {
    wx.showModal({
      title: '退出登录',
      content: '确定要退出当前账号吗？',
      confirmText: '退出',
      confirmColor: '#ef4444',
      cancelText: '取消',
      success: (res) => {
        if (!res.confirm) return;
        app.clearLogin();
        wx.reLaunch({ url: '/pages/login/login' });
      }
    });
  }
});
