/**
 * 用户模式 - 用车页
 * 扫码/手动选车开锁、骑行中计时与费用、围栏判定与还车结算
 *
 * 约定：
 * - 扫码内容为车辆编号，与 Android 端一致
 * - 计费规则来自后端 /api/pricing/rules，页面不硬编码价格
 * - 计时基于服务端返回的 startTime，切后台/杀进程后 onShow 重新校准
 */
const app = getApp();

function num(v, def) {
  const n = Number(v);
  return isNaN(n) ? def : n;
}

function money(v) {
  return num(v, 0).toFixed(2);
}

/**
 * 按后端规则计算费用明细
 * 规则字段：basePrice / baseMinutes / unitPrice / unitMinutes / capPrice
 */
function feeDetail(minutes, rules) {
  if (!rules) return null;
  const baseMinutes = num(rules.baseMinutes, 30);
  const unitMinutes = num(rules.unitMinutes, 15);
  const basePrice = num(rules.basePrice, 0);
  const unitPrice = num(rules.unitPrice, 0);
  let extraUnits = 0;
  let extraAmount = 0;
  if (minutes > baseMinutes) {
    extraUnits = Math.ceil((minutes - baseMinutes) / unitMinutes);
    extraAmount = unitPrice * extraUnits;
  }
  let ride = basePrice + extraAmount;
  const cap = num(rules.capPrice, 0);
  let capDiscount = 0;
  if (cap > 0 && ride > cap) {
    capDiscount = ride - cap;
    ride = cap;
  }
  return {
    baseMinutes: baseMinutes,
    basePrice: basePrice,
    extraUnits: extraUnits,
    unitPrice: unitPrice,
    extraAmount: extraAmount,
    capPrice: cap,
    capDiscount: capDiscount,
    capped: capDiscount > 0,
    ride: ride
  };
}

function calcFee(minutes, rules) {
  const detail = feeDetail(minutes, rules);
  return detail ? detail.ride : null;
}

/** 秒数格式化为 HH:MM:SS */
function fmtClock(ms) {
  const total = Math.max(0, Math.floor(ms / 1000));
  const pad = (n) => (n < 10 ? '0' + n : '' + n);
  return pad(Math.floor(total / 3600)) + ':' + pad(Math.floor((total % 3600) / 60)) + ':' + pad(total % 60);
}

/** 后端返回毫秒时间戳，格式化为 月-日 时:分 */
function fmtTime(v) {
  if (!v) return '-';
  const d = new Date(v);
  if (isNaN(d.getTime())) return String(v);
  const pad = (n) => (n < 10 ? '0' + n : '' + n);
  return (d.getMonth() + 1) + '-' + d.getDate() + ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
}

/** Haversine 距离（米），与后端 GeoUtils 一致 */
function distanceMeter(lng1, lat1, lng2, lat2) {
  const R = 6371393;
  const rad = (d) => d * Math.PI / 180;
  const dLat = rad(lat2 - lat1);
  const dLng = rad(lng2 - lng1);
  const a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
    + Math.cos(rad(lat1)) * Math.cos(rad(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
  return 2 * R * Math.asin(Math.sqrt(a));
}

Page({
  data: {
    riding: null,
    elapsedText: '00:00:00',
    feeText: '--',
    stations: [],
    bikes: [],
    pickedBikeIndex: -1,
    pickedBikeLabel: '',
    endStationIndex: -1,
    endStationLabel: '',
    // 计费规则与余额：规则取自后端，页面只负责渲染
    rules: null,
    ruleText: '',
    balance: 0,
    balanceText: '0.00',
    starting: false,
    // 地图与围栏
    mapCenter: { longitude: 108.29, latitude: 22.84 },
    mapMarkers: [],
    mapCircles: [],
    nearbyStation: null,
    parking: null,
    locating: false,
    ending: false,
    // 后端位置注入生效中（演示模式），定位取自后端配置而非本机 GPS
    locationInjected: false
  },

  rideStartMs: 0,
  timer: null,
  location: null,
  mockPromise: null,
  profileChecking: false,

  onShow() {
    if (!app.isLogin()) {
      wx.redirectTo({ url: '/pages/login/login' });
      return;
    }
    if (this.profileChecking) return;
    this.profileChecking = true;
    // 每次进入都先向服务端确认校园状态，本地缓存不能直接放行
    app.syncUserProfile()
      .then((userInfo) => {
        if (!userInfo || !app.isCampusVerified(userInfo)) {
          wx.redirectTo({ url: '/pages/campus-auth/campus-auth' });
          return;
        }
        return this.init(userInfo);
      })
      .catch(() => {
        if (app.isLogin()) {
          wx.showToast({ title: '校园状态同步失败，请稍后重试', icon: 'none' });
        }
      })
      .finally(() => {
        this.profileChecking = false;
      });
  },

  onHide() {
    this.stopTimer();
  },

  onUnload() {
    this.stopTimer();
  },

  init(profile) {
    wx.showLoading({ title: '加载中' });
    return Promise.all([
      app.request('/api/stations/all'),
      app.request('/api/bikes', 'GET', { pageNum: 1, pageSize: 100, status: 1 }),
      app.request('/api/orders', 'GET', { pageNum: 1, pageSize: 1, status: 0 }, true).catch(() => null),
      app.getPricingRules(),
      profile ? Promise.resolve(profile) : app.syncUserProfile().catch(() => null)
    ])
      .then(([stations, bikePage, ridePage, rules, profile]) => {
        const stationList = stations || [];
        const nameMap = {};
        stationList.forEach((s) => {
          nameMap[s.id] = s.name;
          const remain = Math.max(0, (s.capacity || 0) - (s.currentCount || 0));
          s.pickLabel = s.name + ' · 余位 ' + remain;
        });

        const records = (bikePage && bikePage.records) || [];
        const ride = ridePage && ridePage.records && ridePage.records[0];
        const riding = ride ? {
          ...ride,
          startTimeText: fmtTime(ride.startTime),
          startStationName: nameMap[ride.startStationId] || ('站点' + ride.startStationId)
        } : null;
        const balance = profile ? num(profile.balance, 0) : 0;

        this.setData({
          stations: stationList,
          riding: riding,
          rules: rules,
          ruleText: rules ? rules.ruleText : '',
          balance: balance,
          balanceText: money(balance),
          bikes: records.map((b) => ({
            ...b,
            label: b.bikenumber + ' · ' + (nameMap[b.stationId] || '未绑定站点') + ' · 电量' + (b.battery == null ? '-' : b.battery) + '%'
          }))
        });

        // 与订单/报修/我的保持一致：使用原生导航栏，仅切换标题
        wx.setNavigationBarTitle({ title: riding ? '骑行中' : '扫码用车' });

        if (!riding) {
          this.stopTimer();
          return;
        }

        // 以服务端 startTime 为唯一时间基准，前端只负责呈现
        this.rideStartMs = new Date(riding.startTime).getTime();
        this.tick();
        this.startTimer();

        const startStation = stationList.find((s) => s.id === riding.startStationId);
        if (startStation && startStation.longitude != null) {
          this.setData({
            mapCenter: { longitude: Number(startStation.longitude), latitude: Number(startStation.latitude) }
          });
        }

        app.request('/api/bikes/' + riding.bikeId, 'GET', {}, true)
          .then((bike) => {
            if (bike && bike.bikenumber && this.data.riding) {
              this.setData({ 'riding.bikeNumber': bike.bikenumber });
            }
          })
          .catch(() => { });

        this.locateAndCheck();
      })
      .catch(() => { })
      .finally(() => wx.hideLoading());
  },

  /** 每秒刷新计时与预估费用 */
  startTimer() {
    this.stopTimer();
    this.timer = setInterval(() => this.tick(), 1000);
  },

  stopTimer() {
    if (this.timer) {
      clearInterval(this.timer);
      this.timer = null;
    }
  },

  tick() {
    if (!this.rideStartMs) return;
    const elapsed = Math.max(0, Date.now() - this.rideStartMs);
    const minutes = Math.max(1, Math.floor(elapsed / 60000));
    const fee = calcFee(minutes, this.data.rules);
    this.setData({
      elapsedText: fmtClock(elapsed),
      feeText: fee == null ? '--' : money(fee)
    });
  },

  /** 后端位置注入配置（开发调试/答辩演示用），每次现取，避免后端重启后拿到旧值 */
  mockConfig() {
    return app.request('/api/config/location', 'GET', {}, true).catch(() => null);
  },

  /** 取本机定位，失败返回 null 由调用方兜底；带超时避免 wx.getLocation 不回调卡住流程 */
  currentPosition() {
    return new Promise((resolve) => {
      let done = false;
      const finish = (pos) => {
        if (!done) {
          done = true;
          resolve(pos);
        }
      };
      wx.getLocation({
        type: 'gcj02',
        success: (res) => finish({ longitude: res.longitude, latitude: res.latitude }),
        fail: () => finish(null)
      });
      setTimeout(() => finish(null), 3000);
    });
  },

  /** 解析当前位置：后端位置注入优先，其次本机 GPS；都不可用时返回 null */
  resolvePosition() {
    return Promise.all([this.mockConfig(), this.currentPosition()])
      .then(([mock, gps]) => {
        const injected = mock && mock.enabled && mock.longitude != null && mock.latitude != null
          ? { longitude: Number(mock.longitude), latitude: Number(mock.latitude) }
          : null;
        return { pos: injected || gps, injected: !!injected };
      })
      .catch(() => ({ pos: null, injected: false }));
  },

  /**
   * 定位并判定最近停车区
   * 后端开启位置注入时以注入坐标为准，保证地图、最近站点提示与围栏判定一致
   */
  locateAndCheck() {
    this.setData({ locating: true });
    this.resolvePosition()
      .then(({ pos, injected }) => {
        if (!pos) {
          this.setData({ locating: false, parking: null });
          return;
        }
        this.applyPosition(pos, injected);
      })
      .catch(() => this.setData({ locating: false, parking: null }));
  },

  /** 按给定坐标渲染地图与最近站点，并复用后端判定结果 */
  applyPosition(pos, injected) {
    this.location = { longitude: pos.longitude, latitude: pos.latitude };
    let nearest = null;
    let min = Infinity;
    this.data.stations.forEach((s) => {
      if (s.longitude == null || s.latitude == null) return;
      const d = distanceMeter(pos.longitude, pos.latitude, Number(s.longitude), Number(s.latitude));
      if (d < min) {
        min = d;
        nearest = s;
      }
    });
    if (!nearest) {
      this.setData({ locating: false });
      return;
    }
    const radius = nearest.fenceRadius || 100;
    this.setData({
      locating: false,
      locationInjected: injected,
      mapCenter: { longitude: pos.longitude, latitude: pos.latitude },
      mapMarkers: [{
        id: nearest.id,
        longitude: Number(nearest.longitude),
        latitude: Number(nearest.latitude),
        callout: {
          content: nearest.name,
          display: 'ALWAYS',
          color: '#1D2129',
          fontSize: 12,
          borderRadius: 6,
          bgColor: '#ffffff',
          padding: 6
        }
      }],
      mapCircles: [{
        longitude: Number(nearest.longitude),
        latitude: Number(nearest.latitude),
        radius: radius,
        color: '#10C9AE66',
        fillColor: '#10C9AE22',
        strokeWidth: 2
      }],
      nearbyStation: {
        id: nearest.id,
        name: nearest.name,
        distance: Math.round(min),
        radius: radius
      }
    });
    // 复用后端 /api/parking/check，避免前端自行算出的结论与后端不一致
    const query = '/api/parking/check?stationId=' + nearest.id
      + '&longitude=' + pos.longitude + '&latitude=' + pos.latitude;
    app.request(query, 'POST', {}, true)
      .then((r) => {
        if (r) {
          const fine = r.fineAmount && Number(r.fineAmount) > 0;
          this.setData({
            parking: {
              allowed: r.allowed,
              reason: r.reason,
              distanceMeter: r.distanceMeter,
              fineAmount: r.fineAmount,
              fine: fine
            }
          });
        }
      })
      .catch(() => { })
      .finally(() => this.setData({ locating: false }));
  },

  /** 导航到最近停车点 */
  navigateToStation() {
    const near = this.data.nearbyStation;
    if (!near) return;
    const station = this.data.stations.find((s) => s.id === near.id);
    if (!station) return;
    wx.openLocation({
      longitude: Number(station.longitude),
      latitude: Number(station.latitude),
      name: station.name,
      scale: 16
    });
  },

  onEndStation(e) {
    const idx = Number(e.detail.value);
    const s = this.data.stations[idx];
    this.setData({ endStationIndex: idx, endStationLabel: s.pickLabel || s.name });
  },

  /** 余额行点击：去「我的」充值 */
  goWallet() {
    wx.navigateTo({ url: '/pages/wallet/wallet' });
  },

  /** 还车结算：默认自动识别停车区，手动选择仅作定位失败兜底 */
  endRide() {
    const riding = this.data.riding;
    if (!riding || this.data.ending) return;
    this.setData({ ending: true });

    const settle = (stationId, longitude, latitude) => {
      if (stationId == null) {
        wx.showModal({
          title: '请先选择还车站点',
          content: '定位未能识别到可用停车区，请在上方选择你实际所在的还车站点。',
          showCancel: false,
          confirmText: '知道了',
          confirmColor: '#10C9AE'
        });
        return;
      }
      this.confirmSettle(stationId, longitude, latitude);
    };

    // 每次都重新解析定位（后端位置注入优先），避免使用骑行开始时缓存的旧坐标
    this.resolvePosition()
      .then(({ pos }) => {
        const lng = pos ? pos.longitude : null;
        const lat = pos ? pos.latitude : null;

        let stationId = this.data.endStationIndex >= 0
          ? this.data.stations[this.data.endStationIndex].id
          : null;

        if (stationId == null && this.data.parking && this.data.parking.allowed && this.data.nearbyStation) {
          stationId = this.data.nearbyStation.id;
        }

        // 兜底：按最新定位找最近站点（位置注入/演示模式下会落到站点围栏内）
        if (stationId == null && pos) {
          let nearest = null;
          let min = Infinity;
          this.data.stations.forEach((s) => {
            if (s.longitude == null || s.latitude == null) return;
            const d = distanceMeter(pos.longitude, pos.latitude, Number(s.longitude), Number(s.latitude));
            if (d < min) { min = d; nearest = s; }
          });
          if (nearest && min <= (nearest.fenceRadius || 100)) {
            stationId = nearest.id;
          }
        }

        this.setData({ ending: false });
        settle(stationId, lng, lat);
      })
      .catch(() => {
        this.setData({ ending: false });
        wx.showToast({ title: '定位解析失败，请重试', icon: 'none' });
      });
  },

  /** 付款前最后一次确认：时长、起步价、超出单元、调度费逐项列明 */
  confirmSettle(stationId, longitude, latitude) {
    const rules = this.data.rules;
    if (!rules) {
      wx.showToast({ title: '计费规则未加载，请稍后重试', icon: 'none' });
      return;
    }
    const minutes = Math.max(1, Math.floor((Date.now() - this.rideStartMs) / 60000));
    const detail = feeDetail(minutes, rules);
    const dispatch = (this.data.parking && this.data.parking.fine) ? num(rules.dispatchFee, 0) : 0;
    const total = detail.ride + dispatch;
    const balance = num(this.data.balance, 0);
    const enough = balance >= total;

    const lines = [
      '骑行时长：' + minutes + ' 分钟',
      '计费规则：' + detail.baseMinutes + ' 分钟内 ¥' + money(detail.basePrice)
    ];
    if (detail.extraUnits > 0) {
      lines.push('超出计费：' + detail.extraUnits + ' 个计费单元 × ¥' + money(detail.unitPrice)
        + ' = ¥' + money(detail.extraAmount));
    }
    if (detail.capped) {
      lines.push('封顶减免：-¥' + money(detail.capDiscount));
    }
    if (dispatch > 0) {
      lines.push('调度费：¥' + money(dispatch));
    }
    lines.push('应付金额：¥' + money(total));
    lines.push('当前余额：¥' + money(balance));
    if (!enough) {
      lines.push('余额不足，还车后将生成待支付账单');
    }

    wx.showModal({
      title: '确认还车',
      content: lines.join('\n'),
      confirmText: enough ? '确认还车并支付' : '确认还车',
      cancelText: '继续骑行',
      confirmColor: '#10C9AE',
      success: (res) => {
        if (res.confirm) {
          this.doEndRide(stationId, longitude, latitude);
        }
      }
    });
  },

  /** 调用还车接口，余额不足时提示待支付并引导充值 */
  doEndRide(stationId, longitude, latitude) {
    const riding = this.data.riding;
    if (!riding || this.data.ending) return;
    const body = { endStationId: stationId };
    if (longitude != null && latitude != null) {
      body.longitude = longitude;
      body.latitude = latitude;
    }
    this.setData({ ending: true });
    app.request('/api/orders/' + riding.id + '/end', 'PUT', body)
      .then((order) => {
        this.stopTimer();
        const total = money(num(order.amount, 0) + num(order.dispatchAmount, 0));
        const unpaid = order.status === 3;
        wx.showModal({
          title: unpaid ? '还车成功，账单待支付' : '还车成功',
          content: unpaid
            ? '本次骑行 ' + order.duration + ' 分钟\n应付 ¥' + total + '\n余额不足，请充值后在「订单」中支付'
            : '本次骑行 ' + order.duration + ' 分钟\n已支付 ¥' + total,
          showCancel: unpaid,
          confirmText: unpaid ? '去充值' : '完成',
          cancelText: '稍后处理',
          confirmColor: '#10C9AE',
          success: (res) => {
            if (unpaid && res.confirm) {
              wx.navigateTo({ url: '/pages/wallet/wallet' });
            }
            this.setData({
              endStationIndex: -1,
              endStationLabel: '',
              parking: null,
              nearbyStation: null,
              riding: null
            });
            this.init();
          }
        });
      })
      .catch((err) => {
        wx.showToast({ title: (err && err.msg) || '还车失败', icon: 'none' });
      })
      .finally(() => this.setData({ ending: false }));
  },

  /** 扫码开锁 */
  scanRide() {
    wx.scanCode({
      success: (res) => {
        const bikeNumber = (res.result || '').trim();
        if (!bikeNumber) {
          return;
        }
        app.request('/api/bikes', 'GET', { pageNum: 1, pageSize: 10, keyword: bikeNumber })
          .then((data) => {
            const records = (data && data.records) || [];
            if (!records.length) {
              wx.showToast({ title: '未找到车辆：' + bikeNumber, icon: 'none' });
              return;
            }
            const bike = records[0];
            if (bike.status !== 1) {
              wx.showToast({ title: '该车辆当前不可使用', icon: 'none' });
              return;
            }
            this.confirmStart(bike, 1);
          })
          .catch(() => { });
      },
      fail: () => { }
    });
  },

  onPickBike(e) {
    const idx = Number(e.detail.value);
    this.setData({ pickedBikeIndex: idx, pickedBikeLabel: this.data.bikes[idx].label });
  },

  manualRide() {
    const idx = this.data.pickedBikeIndex;
    if (idx < 0) {
      wx.showToast({ title: '请先选择车辆', icon: 'none' });
      return;
    }
    const bike = this.data.bikes[idx];
    this.confirmStart(bike, 2);
  },

  /**
   * 扫码后、开锁前的确认弹层
   * 用户决定「骑不骑」的那一刻，必须看到价格与余额
   */
  confirmStart(bike, unlockType) {
    if (this.data.starting) return;
    const rules = this.data.rules;
    if (!rules) {
      wx.showToast({ title: '计费规则未加载，请稍后重试', icon: 'none' });
      return;
    }
    const basePrice = num(rules.basePrice, 0);
    const balance = num(this.data.balance, 0);
    const enough = balance >= basePrice;
    const lines = [
      '车辆 ' + (bike.bikenumber || bike.id),
      '计费：' + rules.ruleText,
      '禁停区还车另收调度费 ' + money(rules.dispatchFee) + ' 元',
      '当前余额 ¥' + money(balance)
    ];
    if (!enough) {
      lines.push('');
      lines.push('余额不足，请先充值（起步价 ¥' + money(basePrice) + '）');
    }
    wx.showModal({
      title: enough ? '确认开锁' : '余额不足',
      content: lines.join('\n'),
      showCancel: enough,
      confirmText: enough ? '确认开锁' : '去充值',
      cancelText: '再想想',
      confirmColor: '#10C9AE',
      success: (res) => {
        if (!res.confirm) return;
        if (!enough) {
          wx.navigateTo({ url: '/pages/wallet/wallet' });
          return;
        }
        this.startRide(bike.id, bike.stationId, unlockType);
      }
    });
  },

  /** 开锁用车：POST /api/orders/start */
  startRide(bikeId, stationId, unlockType) {
    if (!stationId) {
      wx.showToast({ title: '该车辆未绑定站点，暂不可租', icon: 'none' });
      return;
    }
    if (this.data.starting) return;
    const body = { bikeId: bikeId, startStationId: stationId, unlockType: unlockType || 1 };
    // 手选开锁需上报用户定位，后端据此做距离校验
    if (this.location) {
      body.longitude = this.location.longitude;
      body.latitude = this.location.latitude;
    }
    this.setData({ starting: true });
    app.request('/api/orders/start', 'POST', body)
      .then(() => {
        wx.showToast({ title: '开锁成功', icon: 'success' });
        this.setData({ pickedBikeIndex: -1, pickedBikeLabel: '' });
        this.init();
      })
      .catch((err) => {
        wx.showToast({ title: (err && err.msg) || '开锁失败', icon: 'none' });
      })
      .finally(() => this.setData({ starting: false }));
  }
});
