/**
 * 运维端顶部导航条：绿色渐变底 + 左侧小房子 + 居中标题
 * 固定在页面顶部，并输出等高占位块，避免内容滚动到状态栏下方
 */
Component({
  properties: {
    title: { type: String, value: '' }
  },

  data: {
    statusBarHeight: 20,
    navHeight: 44,
    totalHeight: 64
  },

  lifetimes: {
    attached() {
      const win = wx.getWindowInfo ? wx.getWindowInfo() : wx.getSystemInfoSync();
      const statusBarHeight = (win.safeArea && win.safeArea.top) || win.statusBarHeight || 20;
      // 88rpx 的导航条本体换算成 px，保证占位高度与实际高度一致
      const navHeight = Math.round(88 * (win.windowWidth || 375) / 750);
      this.setData({
        statusBarHeight,
        navHeight,
        totalHeight: statusBarHeight + navHeight
      });
    }
  }
});
