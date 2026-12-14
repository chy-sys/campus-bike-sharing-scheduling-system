const app = getApp();

/** 缓存里可能是旧版本留下的乱码用户名，识别后回退到默认称呼 */
function displayName(userInfo) {
  const raw = (userInfo && (userInfo.userName || userInfo.username)) || '';
  const name = String(raw).trim();
  if (!name || /^[?\uFFFD\s]+$/.test(name)) {
    return '运维人员';
  }
  return name;
}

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
    const name = displayName(userInfo);
    this.setData({
      userInfo: userInfo,
      roleName: this.roleName(userInfo.role),
      avatarText: name.slice(0, 1)
    });
    this.loadStats();
    this.loadProfile();
  },

  /** 用接口资料校正本地缓存，避免旧缓存里的乱码用户名一直显示 */
  loadProfile() {
    app.request('/api/users/profile', 'GET', {}, true)
      .then((profile) => {
        if (!profile) return;
        const userInfo = Object.assign({}, app.globalData.userInfo || {}, {
          userName: profile.username,
          phone: profile.phone,
          role: profile.role
        });
        app.globalData.userInfo = userInfo;
        wx.setStorageSync('userInfo', userInfo);
        this.setData({
          userInfo: userInfo,
          roleName: this.roleName(userInfo.role),
          avatarText: displayName(userInfo).slice(0, 1)
        });
      })
      .catch(() => { });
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
