/**
 * 用户模式 - 故障报修
 * 提交报修（可拍照上传）、我的报修记录、退出登录
 */
const app = getApp();

const STATUS_TEXT = { 0: '待处理', 1: '处理中', 2: '已修复', 3: '无法修复' };
const STATUS_CLASS = { 0: 'tag-gray', 1: 'tag-warn', 2: 'tag-ok', 3: 'tag-gray' };
const FAULT_TYPES = [
  { id: 1, name: '刹车失灵' },
  { id: 2, name: '轮胎损坏' },
  { id: 3, name: '链条故障' },
  { id: 4, name: '电量不足' },
  { id: 5, name: '其他' }
];

/** /uploads/xxx 是可访问相对路径，展示时补上后端域名；已经是完整 URL 则原样返回 */
function imageUrl(path) {
  if (!path) return '';
  return /^https?:\/\//.test(path) ? path : app.globalData.baseUrl + path;
}

Page({
  data: {
    bikes: [],
    bikeIndex: -1,
    bikeLabel: '',
    faultTypes: FAULT_TYPES,
    faultIndex: -1,
    faultLabel: '',
    description: '',
    images: [],
    displayImages: [],
    repairs: [],
    submitting: false
  },

  onShow() {
    if (!app.isLogin()) {
      wx.redirectTo({ url: '/pages/login/login' });
      return;
    }
    this.load();
  },

  load() {
    Promise.all([
      app.request('/api/bikes', 'GET', { pageNum: 1, pageSize: 100 }),
      app.request('/api/repairs', 'GET', { pageNum: 1, pageSize: 50, mine: true })
    ])
      .then(([bikePage, repairPage]) => {
        const records = (bikePage && bikePage.records) || [];
        const repairRecords = (repairPage && repairPage.records) || [];
        this.setData({
          bikes: records.map((b) => ({ ...b, label: b.bikenumber + (b.status === 0 ? '（已报故障）' : '') })),
          repairs: repairRecords.map((item) => ({
            ...item,
            statusText: STATUS_TEXT[item.status] || '-',
            statusClass: STATUS_CLASS[item.status] || 'tag-gray',
            faultName: (FAULT_TYPES.find((f) => f.id === item.faultType) || {}).name || '其他'
          }))
        });
      })
      .catch(() => { });
  },

  onPickBike(e) {
    const idx = Number(e.detail.value);
    this.setData({ bikeIndex: idx, bikeLabel: this.data.bikes[idx].label });
  },

  onPickFault(e) {
    const idx = Number(e.detail.value);
    this.setData({ faultIndex: idx, faultLabel: FAULT_TYPES[idx].name });
  },

  onDescription(e) {
    this.setData({ description: e.detail.value });
  },

  /** 选择并上传照片（可多选，最多 3 张） */
  chooseImage() {
    wx.chooseMedia({
      count: 3 - this.data.images.length,
      mediaType: ['image'],
      sizeType: ['compressed'],
      success: (res) => {
        const files = res.tempFiles || [];
        wx.showLoading({ title: '上传中' });
        Promise.all(files.map((f) => this.uploadImage(f.tempFilePath)))
          .then((urls) => {
            const images = this.data.images.concat(urls);
            this.setData({ images: images, displayImages: images.map(imageUrl) });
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
        fail: () => reject(new Error('网络连接失败'))
      });
    });
  },

  removeImage(e) {
    const idx = Number(e.currentTarget.dataset.index);
    const images = this.data.images.slice();
    images.splice(idx, 1);
    this.setData({ images: images, displayImages: images.map(imageUrl) });
  },

  previewImage(e) {
    const url = e.currentTarget.dataset.url;
    if (!url) return;
    wx.previewImage({
      urls: url.split(',').map(imageUrl)
    });
  },

  /** 提交报修：POST /api/repairs */
  submit() {
    if (this.data.submitting) return;
    const { bikeIndex, faultIndex, description, images } = this.data;
    if (bikeIndex < 0) {
      wx.showToast({ title: '请选择故障车辆', icon: 'none' });
      return;
    }
    if (faultIndex < 0) {
      wx.showToast({ title: '请选择故障类型', icon: 'none' });
      return;
    }
    if (!description.trim()) {
      wx.showToast({ title: '请填写故障描述', icon: 'none' });
      return;
    }
    this.setData({ submitting: true });
    app.request('/api/repairs', 'POST', {
      bikeId: this.data.bikes[bikeIndex].id,
      faultType: FAULT_TYPES[faultIndex].id,
      description: description.trim(),
      images: images.join(',')
    })
      .then(() => {
        wx.showToast({ title: '报修提交成功', icon: 'success' });
        this.setData({ bikeIndex: -1, bikeLabel: '', faultIndex: -1, faultLabel: '', description: '', images: [], displayImages: [] });
        this.load();
      })
      .catch(() => { })
      .finally(() => this.setData({ submitting: false }));
  },

  logout() {
    wx.showModal({
      title: '提示',
      content: '确定退出登录吗？',
      success: (res) => {
        if (res.confirm) {
          app.clearLogin();
          wx.reLaunch({ url: '/pages/login/login' });
        }
      }
    });
  },

  onPullDownRefresh() {
    this.load();
    wx.stopPullDownRefresh();
  },

  rateRepair(e) {
    const id = e.currentTarget.dataset.id;
    wx.showActionSheet({
      itemList: ['5 分 - 非常满意', '4 分 - 满意', '3 分 - 一般', '2 分 - 不满意', '1 分 - 很差'],
      success: (res) => {
        const score = 5 - res.tapIndex;
        app.request('/api/repairs/' + id + '/rate', 'POST', { score, comment: '用户评价' + score + '分' })
          .then(() => {
            wx.showToast({ title: '评价成功' });
            this.load();
          })
          .catch(() => { });
      }
    });
  }
});
