const app = getApp();

function rateOf(s) {
  return s.capacity > 0 ? Math.round((s.currentCount / s.capacity) * 100) : 0;
}

function rateColor(rate) {
  if (rate > 85) return '#F53F3F';
  if (rate < 20) return '#FF7D00';
  return '#10C9AE';
}

function rateLabel(rate) {
  if (rate > 85) return '满负荷';
  if (rate < 20) return '低负荷';
  return '正常';
}

function rateClass(rate) {
  if (rate > 85) return 'tag-danger';
  if (rate < 20) return 'tag-warn';
  return 'tag-ok';
}

function barClass(rate) {
  if (rate > 85) return 'meter-danger';
  if (rate < 20) return 'meter-warn';
  return '';
}

Page({
  data: {
    viewMode: 'list',
    keyword: '',
    areas: [],
    activeArea: '',
    stations: [],
    markers: [],
    center: { latitude: 22.8437, longitude: 108.2913 },
    popup: null
  },

  onShow() {
    if (!app.isLogin()) {
      wx.navigateTo({ url: '/pages/login/login' });
      return;
    }
    this.load();
  },

  load() {
    app.request('/api/stations/all')
      .then((list) => {
        const enriched = (list || []).map((s) => {
          const rate = rateOf(s);
          return {
            ...s,
            rate,
            rateText: rate + '%',
            rateLabel: rateLabel(rate),
            rateClass: rateClass(rate),
            barClass: barClass(rate),
            color: rateColor(rate)
          };
        });
        const areas = [];
        enriched.forEach((s) => { if (s.area && areas.indexOf(s.area) < 0) areas.push(s.area); });
        let center = this.data.center;
        if (enriched.length > 0) {
          center = { latitude: Number(enriched[0].latitude), longitude: Number(enriched[0].longitude) };
        }
        this.setData({ stations: enriched, areas, center });
        this.applyFilter();
      })
      .catch(() => {});
  },

  onKeyword(e) {
    this.setData({ keyword: e.detail.value });
    this.applyFilter();
  },

  onArea(e) {
    this.setData({ activeArea: e.currentTarget.dataset.area });
    this.applyFilter();
  },

  switchView(e) {
    this.setData({ viewMode: e.currentTarget.dataset.mode });
  },

  applyFilter() {
    const { keyword, activeArea, stations } = this.data;
    const filtered = stations.filter((s) => {
      const kwOk = !keyword || (s.name && s.name.indexOf(keyword) >= 0);
      const areaOk = !activeArea || s.area === activeArea;
      return kwOk && areaOk;
    });
    const markers = filtered.map((s, i) => ({
      id: s.id,
      latitude: Number(s.latitude),
      longitude: Number(s.longitude),
      width: 24,
      height: 24,
      callout: {
        content: s.name + ' ' + s.currentCount + '/' + s.capacity,
        bgColor: s.color,
        color: '#ffffff',
        fontSize: 12,
        padding: 6,
        borderRadius: 8,
        display: 'ALWAYS'
      }
    }));
    this.setData({ filtered, markers });
  },

  onMarkerTap(e) {
    const id = e.detail.markerId;
    const s = this.data.filtered.find((x) => x.id === id);
    if (s) this.setData({ popup: s });
  },

  closePopup() {
    this.setData({ popup: null });
  },

  goDetail(e) {
    const id = e.currentTarget.dataset.id;
    this.setData({ popup: null });
    wx.navigateTo({ url: '/pages/station-detail/station-detail?id=' + id });
  },

  /** 回到我的位置 */
  locate() {
    wx.getLocation({
      type: 'gcj02',
      success: (res) => {
        this.setData({ center: { latitude: res.latitude, longitude: res.longitude } });
      },
      fail: () => {
        wx.showToast({ title: '定位失败，已显示校园范围', icon: 'none' });
      }
    });
  },

  onPullDownRefresh() {
    this.load();
    wx.stopPullDownRefresh();
  }
});
