const app = getApp();

const TYPE_ICON = { task: '调', repair: '修', system: '系' };
const TYPE_CLASS = { task: 'icon-task', repair: 'icon-repair', system: 'icon-sys' };

Page({
  data: {
    tab: 'all',
    list: [],
    viewList: [],
    unread: 0,
    loading: true
  },

  onShow() {
    if (!app.isLogin()) {
      wx.navigateTo({ url: '/pages/login/login' });
      return;
    }
    const u = app.globalData.userInfo || {};
    if (Number(u.role) === 0) {
      wx.redirectTo({ url: '/pages/ride/ride' });
      return;
    }
    this.load();
  },

  load() {
    this.setData({ loading: true });
    app.request('/api/messages?limit=30', 'GET', {}, true)
      .then((list) => {
        const read = wx.getStorageSync('msgReadIds') || [];
        const decorated = (list || []).map((m) => ({
          ...m,
          typeIcon: TYPE_ICON[m.type] || '信',
          typeClass: TYPE_CLASS[m.type] || 'icon-sys',
          timeText: app.timeAgo(m.time),
          read: read.indexOf(m.id) >= 0
        }));
        this.setData({ list: decorated, loading: false });
        this.applyFilter();
        this.recount();
      })
      .catch(() => this.setData({ loading: false }));
  },

  onTab(e) {
    this.setData({ tab: e.currentTarget.dataset.tab });
    this.applyFilter();
  },

  applyFilter() {
    const tab = this.data.tab;
    let viewList = this.data.list;
    if (tab !== 'all') {
      viewList = this.data.list.filter((m) => m.type === tab);
    }
    this.setData({ viewList });
  },

  recount() {
    this.setData({ unread: this.data.list.filter((m) => !m.read).length });
  },

  markRead(id) {
    const read = wx.getStorageSync('msgReadIds') || [];
    if (read.indexOf(id) < 0) {
      read.push(id);
      wx.setStorageSync('msgReadIds', read);
    }
  },

  onMessage(e) {
    const { type, id, bizid } = e.currentTarget.dataset;
    this.markRead(id);
    const list = this.data.list.map((m) => (m.id === id ? { ...m, read: true } : m));
    this.setData({ list });
    this.applyFilter();
    this.recount();
    if (type === 'task' && bizid) {
      wx.navigateTo({ url: '/pages/task-detail/task-detail?id=' + bizid });
    } else if (type === 'repair' && bizid) {
      wx.navigateTo({ url: '/pages/repair-detail/repair-detail?id=' + bizid });
    }
  },

  markAll() {
    const ids = this.data.list.map((m) => m.id);
    wx.setStorageSync('msgReadIds', ids);
    this.setData({ list: this.data.list.map((m) => ({ ...m, read: true })) });
    this.applyFilter();
    this.recount();
    wx.showToast({ title: '已全部标记为已读', icon: 'none' });
  },

  onPullDownRefresh() {
    this.load();
    wx.stopPullDownRefresh();
  }
});
