const app = getApp();

Page({
  data: {
    orderId: null,
    orderNo: '',
    reason: ''
  },

  onLoad(options) {
    this.setData({
      orderId: options.orderId ? Number(options.orderId) : null,
      orderNo: options.orderNo || ''
    });
  },

  onReason(e) {
    this.setData({ reason: e.detail.value });
  },

  submit() {
    if (!this.data.orderId) {
      wx.showToast({ title: '订单信息无效', icon: 'none' });
      return;
    }
    const reason = this.data.reason.trim();
    if (!reason) {
      wx.showToast({ title: '请填写申诉原因', icon: 'none' });
      return;
    }
    app.request('/api/appeals/order/' + this.data.orderId, 'POST', { reason })
      .then(() => {
        wx.showToast({ title: '申诉已提交' });
        setTimeout(() => wx.navigateBack(), 1200);
      })
      .catch(() => { });
  }
});
