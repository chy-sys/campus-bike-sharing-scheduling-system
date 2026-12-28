const app = getApp();

function maskPhone(phone) {
  if (!phone) return '-';
  const s = String(phone);
  if (s.length !== 11) return s;
  return s.slice(0, 3) + '****' + s.slice(7);
}

Page({
  data: {
    userInfo: null,
    roleName: '',
    avatarText: '运',
    phoneMasked: '',
    jobNo: '-',
    stats: null,
    onlineText: '-',
    msgNotifyOn: true,
    version: '1.0.0',
    showFeedback: false,
    feedbackText: ''
  },

  onShow() {
    if (!app.isLogin()) {
      wx.navigateTo({ url: '/pages/login/login' });
      return;
    }
    const u = app.globalData.userInfo || {};
    if (Number(u.role) === 0) {
      wx.redirectTo({ url: '/pages/ride/ride' });
      return;
    }
    this.applyUser(u);
    this.setData({ msgNotifyOn: wx.getStorageSync('msgNotifyOn') !== false });
    this.loadProfile();
    this.loadStats();
  },

  applyUser(u) {
    this.setData({
      userInfo: u,
      roleName: app.roleName(u.role),
      avatarText: (u.userName || '运').slice(0, 1),
      phoneMasked: maskPhone(u.phone),
      jobNo: u.userId != null ? String(u.userId) : '-'
    });
  },

  loadProfile() {
    app.syncUserProfile()
      .then((u) => {
        if (u) this.applyUser(u);
      })
      .catch(() => {});
  },

  loadStats() {
    app.request('/api/stats/mine', 'GET', {}, true)
      .then((data) => {
        this.setData({
          stats: data,
          onlineText: (data && data.onlineMinutes > 0) ? (data.onlineMinutes + ' 分钟') : '-'
        });
      })
      .catch(() => {});
  },

  /** 运维/管理员个人用车与骑行页共用服务端校园认证校验 */
  goPersonalRide() {
    wx.showLoading({ title: '校验中' });
    app.syncUserProfile()
      .then((userInfo) => {
        const verified = !!userInfo && app.isCampusVerified(userInfo);
        wx.navigateTo({
          url: verified ? '/pages/ride/ride' : '/pages/campus-auth/campus-auth'
        });
      })
      .catch(() => {
        if (app.isLogin()) {
          wx.showToast({ title: '校园状态同步失败，请稍后重试', icon: 'none' });
        }
      })
      .finally(() => wx.hideLoading());
  },

  goTaskRecords() {
    wx.switchTab({ url: '/pages/dispatch/dispatch' });
  },

  goRepairRecords() {
    wx.switchTab({ url: '/pages/repair/repair' });
  },

  toggleNotify() {
    const next = !this.data.msgNotifyOn;
    this.setData({ msgNotifyOn: next });
    wx.setStorageSync('msgNotifyOn', next);
    wx.showToast({ title: next ? '已开启消息提醒' : '已关闭，可能错过派单提醒', icon: 'none' });
  },

  openFeedback() {
    this.setData({ showFeedback: true });
  },

  closeFeedback() {
    this.setData({ showFeedback: false });
  },

  onFeedbackInput(e) {
    this.setData({ feedbackText: e.detail.value });
  },

  submitFeedback() {
    const text = (this.data.feedbackText || '').trim();
    if (!text) {
      wx.showToast({ title: '请先填写反馈内容', icon: 'none' });
      return;
    }
    const list = wx.getStorageSync('feedbackList') || [];
    list.unshift({ text, time: app.fmtDateTime(Date.now(), true) });
    wx.setStorageSync('feedbackList', list.slice(0, 20));
    wx.showToast({ title: '感谢你的反馈', icon: 'success' });
    this.setData({ showFeedback: false, feedbackText: '' });
  },

  showAbout() {
    wx.showModal({
      title: '关于系统',
      content: '校园共享单车调度管理系统 · 运维端\n用于运维人员现场接单、站点监控、车辆作业与工单处理。\n版本 v' + this.data.version,
      showCancel: false
    });
  },

  logout() {
    wx.showModal({
      title: '退出登录',
      content: '退出后将清除本地登录态并返回登录页，确定退出吗？',
      confirmText: '退出',
      confirmColor: '#F53F3F',
      success: (res) => {
        if (!res.confirm) return;
        app.clearLogin();
        wx.reLaunch({ url: '/pages/login/login' });
      }
    });
  }
});
