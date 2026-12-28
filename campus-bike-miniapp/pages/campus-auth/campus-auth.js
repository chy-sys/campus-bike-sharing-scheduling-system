const app = getApp();

Page({
  data: {
    name: '',
    campusNo: '',
    campusType: 'STUDENT',
    submitting: false,
    errMsg: ''
  },

  onLoad() {
    if (!app.isLogin()) {
      wx.redirectTo({ url: '/pages/login/login' });
    }
  },

  onNameInput(e) {
    this.setData({ name: e.detail.value, errMsg: '' });
  },

  onCampusNoInput(e) {
    this.setData({ campusNo: e.detail.value, errMsg: '' });
  },

  chooseCampusType(e) {
    const campusType = e.currentTarget.dataset.type;
    if (campusType !== 'STUDENT' && campusType !== 'TEACHER') return;
    this.setData({ campusType, errMsg: '' });
  },

  submitAuth() {
    if (this.data.submitting) return;
    const name = (this.data.name || '').trim();
    const campusNo = (this.data.campusNo || '').trim();
    const campusType = this.data.campusType;
    if (!name || !campusNo) {
      this.setData({ errMsg: '请完整填写姓名与学号/工号' });
      return;
    }

    this.setData({ submitting: true, errMsg: '' });
    app.request('/api/users/campus-auth', 'POST', { name, campusNo, campusType }, true)
      .then((profile) => {
        // 只有本次服务端响应明确返回 VERIFIED 才持久化并放行
        if (!profile || !app.isCampusVerified(profile)) {
          if (profile) app.saveUserInfo(profile);
          this.setData({ errMsg: '服务端尚未确认认证通过，请核对信息后重试' });
          return;
        }
        app.saveUserInfo(profile);
        wx.showToast({ title: '校园认证成功', icon: 'success' });
        // USER 与从“个人用车”进入的 STAFF/ADMIN 认证后都进入骑行页
        setTimeout(() => wx.redirectTo({ url: '/pages/ride/ride' }), 500);
      })
      .catch((err) => {
        this.setData({
          errMsg: (err && (err.msg || err.errMsg)) || '校园认证失败，请稍后重试'
        });
      })
      .finally(() => this.setData({ submitting: false }));
  }
});
