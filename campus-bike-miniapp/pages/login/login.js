const app = getApp();

Page({
  data: {
    // mode: main 主入口 / account 账号密码 / register 注册 / bind 微信绑定
    mode: 'main',
    phone: '',
    password: '',
    username: '',
    verifyCode: '',
    agreed: false,
    openid: '',
    errMsg: '',
    shake: false
  },

  onLoad() {
    if (!app.isLogin()) return;
    // 已有 token 时也先同步服务端资料，避免其他端已认证却被本地旧状态拦截
    app.syncUserProfile()
      .then((userInfo) => {
        if (userInfo) app.goByRole(userInfo);
      })
      .catch(() => {
        if (app.isLogin()) this.setData({ errMsg: '资料同步失败，请稍后重试' });
      });
  },

  onPhone(e) { this.setData({ phone: e.detail.value, errMsg: '' }); },
  onPassword(e) { this.setData({ password: e.detail.value, errMsg: '' }); },
  onUsername(e) { this.setData({ username: e.detail.value, errMsg: '' }); },
  onVerifyCode(e) { this.setData({ verifyCode: e.detail.value, errMsg: '' }); },

  toggleAgree() { this.setData({ agreed: !this.data.agreed }); },

  /** 未勾选协议时抖动主按钮并提示 */
  requireAgree() {
    if (this.data.agreed) return true;
    this.setData({ shake: true });
    wx.showToast({ title: '请先阅读并勾选协议', icon: 'none' });
    setTimeout(() => this.setData({ shake: false }), 450);
    return false;
  },

  switchMode(e) {
    this.setData({ mode: e.currentTarget.dataset.mode, errMsg: '' });
  },

  /** 微信一键登录：凭证未接通，暂未开放 */
  wechatLogin() {
    wx.showToast({ title: '微信登录暂未开放，请使用账号密码登录', icon: 'none' });
  },

  /** 微信绑定已有账号 */
  bindWechat() {
    const { openid, phone, password } = this.data;
    if (!phone || !password) {
      this.setData({ errMsg: '请输入手机号与密码完成绑定' });
      return;
    }
    app.request('/auth/wechat/bind', 'POST', { openid, phone, password }, true)
      .then((data) => this.afterLogin(data))
      .catch((err) => this.setData({ errMsg: (err && (err.msg || err.errMsg)) || '绑定失败' }));
  },

  /** 账号密码登录 */
  passwordLogin() {
    if (!this.requireAgree()) return;
    const { phone, password } = this.data;
    if (!phone || !password) {
      this.setData({ errMsg: '请输入手机号与密码' });
      return;
    }
    app.request('/auth/login', 'POST', { phone, password }, true)
      .then((data) => this.afterLogin(data))
      .catch((err) => this.setData({ errMsg: (err && (err.msg || err.errMsg)) || '手机号或密码错误' }));
  },

  /** 注册：手机号 + 用户名 + 密码 + 验证码 */
  register() {
    if (!this.requireAgree()) return;
    const { phone, password, username, verifyCode } = this.data;
    if (!phone || !username || !password || !verifyCode) {
      this.setData({ errMsg: '请完整填写手机号、用户名、密码与验证码' });
      return;
    }
    app.request('/auth/register', 'POST', { phone, username, password, verifyCode }, true)
      .then(() => {
        wx.showToast({ title: '注册成功，请使用手机号登录', icon: 'none' });
        this.setData({ mode: 'account', errMsg: '', verifyCode: '' });
      })
      .catch((err) => this.setData({ errMsg: (err && (err.msg || err.errMsg)) || '注册失败' }));
  },

  /** 登录/绑定成功后的统一处理 */
  afterLogin(data) {
    app.saveLogin(data.token, {
      userId: data.userId,
      userName: data.userName,
      phone: data.phone,
      role: data.role,
      campusAuthStatus: data.campusAuthStatus,
      campusType: data.campusType,
      campusNoMasked: data.campusNoMasked,
      campusName: data.campusName,
      campusVerifiedAt: data.campusVerifiedAt
    });
    wx.showToast({ title: '登录成功' });
    setTimeout(() => app.goByRole(), 500);
  },

  /** 用户协议 / 隐私政策：演示占位 */
  showAgreement() {
    wx.showModal({
      title: '用户协议与隐私政策',
      content: '本系统用于校园共享单车调度管理教学演示。登录即表示同意平台按最小必要原则收集手机号、角色等用于身份识别与任务派发。',
      showCancel: false
    });
  }
});
