const app = getApp();

Page({
  data: {
    userInfo: null,
    roleName: '',
    avatarText: '运',
    stats: null,
    faultRateText: '-',
    repairFinishRateText: '-'
  },

  onShow() {
    if (!app.isLogin()) {
      wx.navigateTo({ url: '/pages/login/login' });
      return;
    }
    const userInfo = app.globalData.userInfo || {};
    // 普通用户误入工作台时自动转回用户模式（统计接口也无权限）
    if (userInfo.role === 0) {
      wx.redirectTo({ url: '/pages/ride/ride' });
      return;
    }
    const name = userInfo.userName || userInfo.username || '运维人员';
    this.setData({
      userInfo: userInfo,
      roleName: this.roleName(userInfo.role),
      avatarText: name.slice(0, 1)
    });
    this.loadStats();
  },

  loadStats() {
    app.request('/api/stats/overview')
      .then((data) => {
        this.setData({
          stats: data,
          faultRateText: ((data.faultRate || 0) * 100).toFixed(1) + '%',
          repairFinishRateText: ((data.repairFinishRate || 0) * 100).toFixed(1) + '%'
        });
      })
      .catch(() => { });
  },

  onPullDownRefresh() {
    this.loadStats();
    wx.stopPullDownRefresh();
  },

  logout() {
    app.clearLogin();
    wx.reLaunch({ url: '/pages/login/login' });
  },

  roleName(role) {
    if (role === 2) return '管理员';
    if (role === 1) return '运维人员';
    return '普通用户';
  }
});
