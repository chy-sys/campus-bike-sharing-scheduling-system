/**
 * 运维小程序入口
 * 全局维护登录态（token / 用户信息），并封装统一请求
 */
App({
  globalData: {
    // 后端地址：开发者工具模拟器用 localhost；真机调试改用电脑局域网 IP（当前为 10.220.176.169）
    baseUrl: 'http://localhost:8001',
    token: '',
    userInfo: null,
    // 计费规则缓存：页面展示与后端结算共用 /api/pricing/rules 这一份数据
    pricingRules: null
  },

  onLaunch() {
    const token = wx.getStorageSync('token');
    if (token) this.globalData.token = token;
    const userInfo = wx.getStorageSync('userInfo');
    if (userInfo) this.globalData.userInfo = userInfo;
    if (token) {
      // 启动后以服务端资料为准，同账户在其他端完成的校园认证可直接同步
      this.syncUserProfile().catch(() => {});
    }
  },

  /**
   * 统一请求：自动附带 token，统一处理业务码与提示
   * @param {string} path 接口路径，如 /api/stations/all
   * @param {string} method GET / POST / PUT / DELETE
   * @param {object} data 请求参数
   * @param {boolean} silent 失败时不弹提示
   * @returns {Promise} 成功时 resolve 业务 data
   */
  request(path, method = 'GET', data = {}, silent = false) {
    const app = this;
    return new Promise((resolve, reject) => {
      wx.request({
        url: app.globalData.baseUrl + path,
        method: method,
        data: data,
        header: {
          'content-type': 'application/json',
          Authorization: app.globalData.token ? 'Bearer ' + app.globalData.token : ''
        },
        success(res) {
          const body = res.data;
          if (!body || typeof body.code === 'undefined') {
            if (!silent) wx.showToast({ title: '返回数据格式异常', icon: 'none' });
            reject(body);
            return;
          }
          if (body.code === 200) {
            resolve(body.data);
            return;
          }
          if (body.code === 401) {
            app.clearLogin();
            wx.showToast({ title: '登录已过期，请重新登录', icon: 'none' });
            setTimeout(() => {
              wx.navigateTo({ url: '/pages/login/login' });
            }, 800);
            reject(body);
            return;
          }
          if (!silent) {
            wx.showToast({ title: body.msg || '请求失败', icon: 'none' });
          }
          reject(body);
        },
        fail(err) {
          if (!silent) {
            wx.showToast({ title: '网络连接失败，检查后端是否启动', icon: 'none' });
          }
          reject(err);
        }
      });
    });
  },

  /**
   * 统一合并并持久化用户资料。
   * 登录响应用 userId/userName，profile 响应用 id/username，校园字段均保存在同一 userInfo。
   */
  saveUserInfo(userInfo) {
    const source = userInfo || {};
    const merged = Object.assign({}, this.globalData.userInfo || {}, source);
    if (source.userId == null && source.id != null) merged.userId = source.id;
    if (source.userName == null && source.username != null) merged.userName = source.username;
    this.globalData.userInfo = merged;
    wx.setStorageSync('userInfo', merged);
    return merged;
  },

  /** 从服务端同步最新资料；失败时 reject，调用方不得用本地校园状态代替 */
  syncUserProfile() {
    if (!this.isLogin()) return Promise.resolve(null);
    const requestToken = this.globalData.token;
    return this.request('/api/users/profile', 'GET', {}, true)
      .then((profile) => {
        if (!profile) return null;
        // 避免旧账号的请求在新账号登录后覆盖当前资料
        if (requestToken !== this.globalData.token) return this.globalData.userInfo;
        return this.saveUserInfo(profile);
      });
  },

  /** 校园认证只认服务端返回并同步到 userInfo 的状态 */
  isCampusVerified(userInfo) {
    const user = userInfo || this.globalData.userInfo || {};
    return user.campusAuthStatus === 'VERIFIED';
  },

  /** 普通用户按校园认证状态分流；运维/管理员始终可进入工作台 */
  goByRole(userInfo) {
    const user = userInfo || this.globalData.userInfo || {};
    if (Number(user.role) === 0 || user.role === 'USER') {
      wx.redirectTo({
        url: this.isCampusVerified(user) ? '/pages/ride/ride' : '/pages/campus-auth/campus-auth'
      });
      return;
    }
    wx.switchTab({ url: '/pages/index/index' });
  },

  /** 保存登录态 */
  saveLogin(token, userInfo) {
    this.globalData.token = token;
    wx.setStorageSync('token', token);
    this.saveUserInfo(userInfo);
  },

  /** 清除登录态 */
  clearLogin() {
    this.globalData.token = '';
    this.globalData.userInfo = null;
    wx.removeStorageSync('token');
    wx.removeStorageSync('userInfo');
  },

  /** 是否已登录 */
  isLogin() {
    return !!this.globalData.token;
  },

  /**
   * 获取计费规则（带缓存）
   * 页面不硬编码价格，改价只改后端配置表，这里自动取到新文案
   * @param {boolean} refresh 是否强制刷新
   * @returns {Promise<object|null>}
   */
  getPricingRules(refresh) {
    if (!refresh && this.globalData.pricingRules) {
      return Promise.resolve(this.globalData.pricingRules);
    }
    if (!this._pricingPromise || refresh) {
      this._pricingPromise = this.request('/api/pricing/rules', 'GET', {}, true)
        .then((rules) => {
          if (rules) {
            this.globalData.pricingRules = rules;
          }
          return rules || null;
        })
        .catch(() => {
          this._pricingPromise = null;
          return null;
        });
    }
    return this._pricingPromise;
  },

  /** 格式化时间：ISO 字符串或时间戳 → "yyyy-MM-dd HH:mm" */
  fmtDateTime(value, withSeconds) {
    if (value === null || value === undefined || value === '') return '-';
    let d;
    if (typeof value === 'number') {
      d = new Date(value);
    } else {
      const s = String(value).replace(/-/g, '/').replace('T', ' ').replace(/\.\d+/, '').replace(/\+.*$/, '');
      d = new Date(s);
    }
    if (isNaN(d.getTime())) return String(value);
    const p = (n) => (n < 10 ? '0' + n : '' + n);
    const base = d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate()) + ' ' + p(d.getHours()) + ':' + p(d.getMinutes());
    return withSeconds ? base + ':' + p(d.getSeconds()) : base;
  },

  /** 相对时间：刚刚 / x分钟前 / x小时前 / x天前 */
  timeAgo(value) {
    if (value === null || value === undefined || value === '') return '-';
    let t;
    if (typeof value === 'number') {
      t = value;
    } else {
      const d = new Date(String(value).replace(/-/g, '/').replace('T', ' ').replace(/\.\d+/, '').replace(/\+.*$/, ''));
      t = d.getTime();
    }
    if (isNaN(t)) return String(value);
    const diff = Date.now() - t;
    if (diff < 0) return '刚刚';
    const min = Math.floor(diff / 60000);
    if (min < 1) return '刚刚';
    if (min < 60) return min + '分钟前';
    const hour = Math.floor(min / 60);
    if (hour < 24) return hour + '小时前';
    return Math.floor(hour / 24) + '天前';
  },

  roleName(role) {
    if (role === 2) return '管理员';
    if (role === 1) return '运维人员';
    return '普通用户';
  },

  faultName(type) {
    const map = { 1: '刹车失灵', 2: '轮胎损坏', 3: '链条故障', 4: '电量不足', 5: '其他' };
    return map[type] || '其他';
  },

  dispatchStatusText(status) {
    const map = { 0: '待调度', 1: '进行中', 2: '已完成', 3: '已取消' };
    return map[status] || '-';
  },

  repairStatusText(status) {
    const map = { 0: '待处理', 1: '处理中', 2: '已修复', 3: '无法修复' };
    return map[status] || '-';
  },

  bikeStatusText(status) {
    const map = { 0: '故障', 1: '可用', 2: '使用中', 3: '维修中' };
    return map[status] || '-';
  },

  /** 0-1 小数比率 → 百分数字符串（保留一位小数），空值返回 '-' */
  pct(n) {
    if (n === null || n === undefined || n === '') return '-';
    const v = Number(n);
    if (isNaN(v)) return '-';
    return (Math.round(v * 1000) / 10) + '%';
  }
});
