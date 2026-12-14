const app = getApp();

Page({
  data: {
    flash: 'off',
    cameraReady: false,
    showInput: false,
    inputCode: ''
  },

  onLoad() {
    // 申请相机权限，失败时仍可手动输入
    wx.authorize({ scope: 'scope.camera' })
      .then(() => this.setData({ cameraReady: true }))
      .catch(() => this.setData({ cameraReady: false }));
  },

  toggleFlash() {
    this.setData({ flash: this.data.flash === 'off' ? 'on' : 'off' });
  },

  /** 扫码 */
  scanCode() {
    wx.scanCode({
      success: (res) => {
        if (res.result) {
          this.resolveCode(res.result);
        }
      },
      fail: () => {}
    });
  },

  toggleInput() {
    this.setData({ showInput: !this.data.showInput });
  },

  onInputCode(e) {
    this.setData({ inputCode: e.detail.value });
  },

  submitInput() {
    const code = (this.data.inputCode || '').trim();
    if (!code) {
      wx.showToast({ title: '请输入车辆或站点编号', icon: 'none' });
      return;
    }
    this.resolveCode(code);
  },

  /** 解析车身码 / 站点码，定位到对应作业页 */
  resolveCode(code) {
    wx.showLoading({ title: '识别中…' });
    // 先按车辆编号查
    app.request('/api/bikes?keyword=' + encodeURIComponent(code) + '&pageNum=1&pageSize=5', 'GET', {}, true)
      .then((d) => {
        const records = (d && d.records) || [];
        if (records.length > 0) {
          wx.hideLoading();
          wx.navigateTo({ url: '/pages/bike-operation/bike-operation?id=' + records[0].id });
          return;
        }
        return this.tryStation(code);
      })
      .catch(() => this.tryStation(code));
  },

  tryStation(code) {
    app.request('/api/stations?keyword=' + encodeURIComponent(code) + '&pageNum=1&pageSize=5', 'GET', {}, true)
      .then((d) => {
        wx.hideLoading();
        const records = (d && d.records) || [];
        if (records.length > 0) {
          wx.navigateTo({ url: '/pages/station-detail/station-detail?id=' + records[0].id });
        } else {
          wx.showToast({ title: '未识别到车辆或站点', icon: 'none' });
        }
      })
      .catch(() => {
        wx.hideLoading();
        wx.showToast({ title: '未识别到车辆或站点', icon: 'none' });
      });
  },

  onCameraError() {
    this.setData({ cameraReady: false });
  }
});
