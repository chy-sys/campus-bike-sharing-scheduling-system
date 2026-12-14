const app = getApp();

Page({
  data: {
    period: 'week',
    areas: [],
    activeArea: '',
    loading: true,
    metrics: [],
    chartTrend: [],
    ranking: [],
    mine: null,
    onlineText: '-'
  },

  onLoad() {
    if (!app.isLogin()) {
      wx.navigateTo({ url: '/pages/login/login' });
      return;
    }
    const u = app.globalData.userInfo || {};
    if (Number(u.role) === 0) {
      wx.redirectTo({ url: '/pages/ride/ride' });
      return;
    }
    this.loadAll();
  },

  onShow() {
    if (this._loaded) this.loadAll();
  },

  onPullDownRefresh() {
    this.loadAll();
    wx.stopPullDownRefresh();
  },

  loadAll() {
    this.setData({ loading: true });
    Promise.all([
      app.request('/api/stats/overview', 'GET', {}, true).catch(() => null),
      app.request('/api/stats/trend', 'GET', {}, true).catch(() => []),
      app.request('/api/stats/mine', 'GET', {}, true).catch(() => null),
      app.request('/api/stations/all', 'GET', {}, true).catch(() => [])
    ]).then(([overview, trend, mine, stations]) => {
      this.overview = overview || {};
      this.trend = trend || [];
      this.mine = mine;
      this.stations = stations || [];
      this._loaded = true;

      const derived = this.computeDerived();
      this.setData({
        loading: false,
        mine,
        onlineText: (mine && mine.onlineMinutes > 0) ? (mine.onlineMinutes + ' 分钟') : '-',
        areas: this.buildAreas(),
        ranking: this.buildRanking(),
        metrics: derived.metrics,
        chartTrend: derived.chartTrend
      }, () => this.drawChart());
    });
  },

  buildAreas() {
    const areas = [];
    this.stations.forEach((s) => { if (s.area && areas.indexOf(s.area) < 0) areas.push(s.area); });
    return areas;
  },

  buildRanking() {
    const { activeArea } = this.data;
    const list = this.stations
      .filter((s) => !activeArea || s.area === activeArea)
      .map((s) => {
        const rate = s.capacity > 0 ? Math.round((s.currentCount / s.capacity) * 100) : 0;
        return { id: s.id, name: s.name, area: s.area, rate, count: s.currentCount, cap: s.capacity };
      })
      .sort((a, b) => b.rate - a.rate)
      .slice(0, 5);
    return list.map((s, i) => ({
      ...s,
      rank: i + 1,
      barWidth: Math.max(8, Math.min(100, s.rate))
    }));
  },

  onPeriod(e) {
    this.setData({ period: e.currentTarget.dataset.period });
    const derived = this.computeDerived();
    this.setData({ metrics: derived.metrics }, () => this.drawChart());
  },

  onArea(e) {
    this.setData({ activeArea: e.currentTarget.dataset.area, ranking: this.buildRanking() });
  },

  /** 根据当前 period 计算四指标卡；趋势图始终为近7日 */
  computeDerived() {
    const overview = this.overview || {};
    const period = this.data.period;
    const trend = this.trend || [];
    const disp = trend.map((t) => Number(t.dispatchCount) || 0);
    const sum = disp.reduce((a, b) => a + b, 0);
    const days = Math.max(1, disp.length);
    const today = Number(overview.dispatchToday) || 0;

    let dispValue, dispLabel;
    if (period === 'today') {
      dispValue = today;
      dispLabel = '今日调度';
    } else {
      dispValue = Math.round(sum / days);
      dispLabel = '日均调度';
    }

    let delta = 0;
    if (disp.length >= 2) delta = disp[disp.length - 1] - disp[disp.length - 2];
    const deltaText = delta > 0 ? '↑ ' + delta : (delta < 0 ? '↓ ' + (-delta) : '—');
    const deltaClass = delta > 0 ? 'delta-up' : (delta < 0 ? 'delta-down' : '');

    const turnover = overview.bikeTurnoverRate;
    const metrics = [
      { label: '车辆周转率', value: turnover == null ? '-' : Number(turnover).toFixed(2), sub: '环比 —', subClass: '' },
      { label: dispLabel, value: String(dispValue), sub: '环比 ' + deltaText, subClass: deltaClass },
      { label: '车辆故障率', value: app.pct(overview.faultRate), sub: '环比 —', subClass: '' },
      { label: '工单办结率', value: app.pct(overview.repairFinishRate), sub: '环比 —', subClass: '' }
    ];

    return { metrics, chartTrend: trend };
  },

  drawChart() {
    const trend = this.data.chartTrend || [];
    const query = wx.createSelectorQuery().in(this);
    query.select('#trendChart').fields({ node: true, size: true }).exec((res) => {
      const info = res && res[0];
      if (!info || !info.node || !info.width) return;
      const canvas = info.node;
      let dpr = 2;
      try { dpr = wx.getSystemInfoSync().pixelRatio || 2; } catch (e) {}
      const W = info.width;
      const H = info.height;
      canvas.width = W * dpr;
      canvas.height = H * dpr;
      const ctx = canvas.getContext('2d');
      ctx.scale(dpr, dpr);
      ctx.clearRect(0, 0, W, H);

      const padL = 34, padR = 12, padT = 14, padB = 24;
      const plotW = W - padL - padR;
      const plotH = H - padT - padB;

      if (!trend.length) {
        ctx.fillStyle = '#C9CDD4';
        ctx.font = '12px sans-serif';
        ctx.textAlign = 'center';
        ctx.fillText('暂无数据', W / 2, H / 2);
        return;
      }

      const n = trend.length;
      const disp = trend.map((t) => Number(t.dispatchCount) || 0);
      const ord = trend.map((t) => Number(t.orderCount) || 0);
      const maxV = Math.max(1, ...disp, ...ord);

      // 横向网格与 Y 轴刻度
      ctx.strokeStyle = '#F2F3F5';
      ctx.fillStyle = '#C9CDD4';
      ctx.font = '10px sans-serif';
      ctx.textAlign = 'right';
      const steps = 4;
      for (let i = 0; i <= steps; i++) {
        const y = padT + plotH - (plotH * i / steps);
        const val = Math.round(maxV * i / steps);
        ctx.beginPath();
        ctx.moveTo(padL, y);
        ctx.lineTo(W - padR, y);
        ctx.stroke();
        ctx.fillText(String(val), padL - 6, y + 3);
      }

      // X 轴日期
      ctx.textAlign = 'center';
      ctx.fillStyle = '#C9CDD4';
      trend.forEach((t, i) => {
        const x = padL + (n === 1 ? plotW / 2 : plotW * i / (n - 1));
        ctx.fillText(String(t.date || '').slice(5).replace('-', '/'), x, H - 8);
      });

      const drawLine = (vals, color) => {
        ctx.strokeStyle = color;
        ctx.lineWidth = 2;
        ctx.lineJoin = 'round';
        ctx.beginPath();
        vals.forEach((v, i) => {
          const x = padL + (n === 1 ? plotW / 2 : plotW * i / (n - 1));
          const y = padT + plotH - (plotH * v / maxV);
          if (i === 0) ctx.moveTo(x, y); else ctx.lineTo(x, y);
        });
        ctx.stroke();
        vals.forEach((v, i) => {
          const x = padL + (n === 1 ? plotW / 2 : plotW * i / (n - 1));
          const y = padT + plotH - (plotH * v / maxV);
          ctx.fillStyle = color;
          ctx.beginPath();
          ctx.arc(x, y, 3, 0, Math.PI * 2);
          ctx.fill();
        });
      };

      drawLine(disp, '#10C9AE');
      drawLine(ord, '#FF7D00');
    });
  }
});
