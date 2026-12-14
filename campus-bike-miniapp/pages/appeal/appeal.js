const app = getApp();

/** 申诉原因枚举，与后端 OrderAppeal.REASON_* 对应，便于后台统计分布 */
const REASON_TYPES = [
  { id: 1, name: '计费异常' },
  { id: 2, name: '关锁异常' },
  { id: 3, name: '围栏误判' },
  { id: 4, name: '车辆故障' },
  { id: 5, name: '其他' }
];

/** /uploads/xxx 相对路径补后端域名 */
function imageUrl(path) {
  if (!path) return '';
  return /^https?:\/\//.test(path) ? path : app.globalData.baseUrl + path;
}

Page({
  data: {
    orderId: null,
    orderNo: '',
    reasonTypes: REASON_TYPES,
    reasonIndex: -1,
    reasonLabel: '',
    reason: '',
    image: '',
    imagePreview: '',
    submitting: false
  },

  onLoad(options) {
    this.setData({
      orderId: options.orderId ? Number(options.orderId) : null,
      orderNo: options.orderNo || ''
    });
  },

  /** 选择原因类型 */
  onReasonType(e) {
    const idx = Number(e.detail.value);
    this.setData({ reasonIndex: idx, reasonLabel: REASON_TYPES[idx].name });
  },

  onReason(e) {
    this.setData({ reason: e.detail.value });
  },

  /** 选择一张图并上传 */
  chooseImage() {
    if (this.data.image) return;
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sizeType: ['compressed'],
      success: (res) => {
        const files = res.tempFiles || [];
        if (!files.length) return;
        wx.showLoading({ title: '上传中' });
        this.uploadImage(files[0].tempFilePath)
          .then((url) => {
            this.setData({ image: url, imagePreview: imageUrl(url) });
            wx.showToast({ title: '上传成功' });
          })
          .catch((err) => {
            wx.showToast({ title: (err && err.message) || '上传失败', icon: 'none' });
          })
          .finally(() => wx.hideLoading());
      },
      fail: () => { }
    });
  },

  removeImage() {
    this.setData({ image: '', imagePreview: '' });
  },

  previewImage() {
    if (this.data.imagePreview) {
      wx.previewImage({ urls: [this.data.imagePreview] });
    }
  },

  /** wx.uploadFile 走 /api/files/upload，返回 {code,msg,data:"/uploads/xxx"} */
  uploadImage(filePath) {
    return new Promise((resolve, reject) => {
      wx.uploadFile({
        url: app.globalData.baseUrl + '/api/files/upload',
        filePath: filePath,
        name: 'file',
        header: {
          Authorization: app.globalData.token ? 'Bearer ' + app.globalData.token : ''
        },
        success: (res) => {
          try {
            const body = JSON.parse(res.data);
            if (body.code === 200) {
              resolve(body.data);
            } else {
              reject(new Error(body.msg || '上传失败'));
            }
          } catch (e) {
            reject(new Error('上传返回格式异常'));
          }
        },
        fail: () => reject(new Error('上传失败'))
      });
    });
  },

  submit() {
    if (this.data.submitting) return;
    if (!this.data.orderId) {
      wx.showToast({ title: '订单信息无效', icon: 'none' });
      return;
    }
    if (this.data.reasonIndex < 0) {
      wx.showToast({ title: '请选择申诉原因类型', icon: 'none' });
      return;
    }
    const reason = this.data.reason.trim();
    if (!reason) {
      wx.showToast({ title: '请填写申诉说明', icon: 'none' });
      return;
    }
    this.setData({ submitting: true });
    app.request('/api/appeals/order/' + this.data.orderId, 'POST', {
      reasonType: REASON_TYPES[this.data.reasonIndex].id,
      reason: reason,
      image: this.data.image
    })
      .then(() => {
        wx.showToast({ title: '申诉已提交' });
        setTimeout(() => wx.navigateBack(), 1200);
      })
      .catch(() => { })
      .finally(() => this.setData({ submitting: false }));
  }
});
