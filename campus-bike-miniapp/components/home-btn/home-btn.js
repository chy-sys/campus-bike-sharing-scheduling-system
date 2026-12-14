/**
 * 小房子首页按钮：左上角返回运维工作台，样式对齐用户端导航栏的「返回首页」图标
 * mode: inline 跟随所在 flex 行排布 / abs 绝对定位到相对定位父容器的左上角
 */
Component({
  properties: {
    mode: { type: String, value: 'inline' }
  },

  methods: {
    goHome() {
      wx.switchTab({ url: '/pages/index/index' });
    }
  }
});
