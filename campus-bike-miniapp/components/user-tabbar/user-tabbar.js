/**
 * 用户模式底部导航（非 tabBar 页面共用，redirectTo 切换避免页面栈膨胀）
 */
Component({
  properties: {
    /** 当前选中项：ride / order / repair / me */
    current: { type: String, value: 'ride' }
  },

  data: {
    items: [
      { key: 'ride', text: '用车', url: '/pages/ride/ride' },
      { key: 'order', text: '订单', url: '/pages/myorder/myorder' },
      { key: 'repair', text: '报修', url: '/pages/myrepair/myrepair' },
      { key: 'me', text: '我的', url: '/pages/wallet/wallet' }
    ]
  },

  methods: {
    onTap(e) {
      const key = e.currentTarget.dataset.key;
      if (key === this.data.current) {
        return;
      }
      const target = this.data.items.find((item) => item.key === key);
      if (target) {
        wx.redirectTo({ url: target.url });
      }
    }
  }
});
