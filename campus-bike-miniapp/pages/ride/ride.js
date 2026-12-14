/**
 * 用户模式 - 用车页
 * 扫码/手动选车开锁、骑行中计时与费用、围栏判定与还车结算
 *
 * 约定：
 * - 扫码内容为车辆编号，与 Android 端一致
 * - 计费以服务端为准，前端仅按同一规则呈现，防止改本机时间作弊
 * - 计时基于服务端返回的 startTime，切后台/杀进程后 onShow 重新校准
 */
const app = getApp();

/** 与后端 application.yml 的 bike.billing 保持一致，仅用于前端预估展示 */
const BILLING = {
  basePrice: 1.5,
  baseMinutes: 15,
  unitPrice: 1,
  unitMinutes: 15
};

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

/** 与后端 RideOrderServiceImpl.calcFee 同规则 */
function calcFee(minutes) {
  if (minutes <= BILLING.baseMinutes) return BILLING.basePrice;
  const extra = minutes - BILLING.baseMinutes;
  const units = Math.ceil(extra / BILLING.unitMinutes);
  return BILLING.basePrice + BILLING.unitPrice * units;
}

Page({
  data: {
    riding: null,
    elapsedText: '00:00:00',
    feeText: '1.50',
    stations: [],
    bikes: [],
    pickedBikeIndex: -1,
    pickedBikeLabel: '',
    endStationIndex: -1,
    endStationLabel: '',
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

  onShow() {
    if (!app.isLogin()) {
      wx.redirectTo({ url: '/pages/login/login' });
      return;
    }
    this.init();
  },

  onHide() {
    this.stopTimer();
  },

  onUnload() {
    this.stopTimer();
  },

  init() {
    wx.showLoading({ title: '加载中' });
    Promise.all([
      app.request('/api/stations/all'),
      app.request('/api/bikes', 'GET', { pageNum: 1, pageSize: 100, status: 1 }),
      app.request('/api/orders', 'GET', { pageNum: 1, pageSize: 1, status: 0 }, true).catch(() => null)
    ])
      .then(([stations, bikePage, ridePage]) => {
        const stationList = stations || [];
        const nameMap = {};
        stationList.forEach((s) => { nameMap[s.id] = s.name; });

        const records = (bikePage && bikePage.records) || [];
        const ride = ridePage && ridePage.records && ridePage.records[0];
        const riding = ride ? {
          ...ride,
          startTimeText: fmtTime(ride.startTime),
          startStationName: nameMap[ride.startStationId] || ('站点' + ride.startStationId)
        } : null;

        this.setData({
          stations: stationList,
          riding: riding,
          bikes: records.map((b) => ({
            ...b,
            label: b.bikenumber + ' · ' + (nameMap[b.stationId] || '未绑定站点') + ' · 电量' + (b.battery == null ? '-' : b.battery) + '%'
          }))
        });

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
    this.setData({
      elapsedText: fmtClock(elapsed),
      feeText: calcFee(minutes).toFixed(2)
    });
  },

  /** 后端位置注入配置（开发调试/答辩演示用），只请求一次 */
  mockConfig() {
    if (!this.mockPromise) {
      this.mockPromise = app.request('/api/config/location', 'GET', {}, true).catch(() => null);
    }
    return this.mockPromise;
  },

  /** 取本机定位，失败返回 null 由调用方兜底 */
  currentPosition() {
    return new Promise((resolve) => {
      wx.getLocation({
        type: 'gcj02',
        success: (res) => resolve({ longitude: res.longitude, latitude: res.latitude }),
        fail: () => resolve(null)
      });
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
    this.setData({ endStationIndex: idx, endStationLabel: this.data.stations[idx].name });
  },

  /** 还车结算：默认自动识别停车区，手动选择仅作定位失败兜底 */
  endRide() {
    const riding = this.data.riding;
    if (!riding || this.data.ending) return;
    const finish = (longitude, latitude) => {
      let stationId = this.data.endStationIndex >= 0
        ? this.data.stations[this.data.endStationIndex].id
        : null;
      if (stationId == null && this.data.parking && this.data.parking.allowed && this.data.nearbyStation) {
        stationId = this.data.nearbyStation.id;
      }
      if (stationId == null) {
        wx.showToast({ title: '不在停车区，请导航到站点或手动选择还车点', icon: 'none' });
        return;
      }
      const body = { endStationId: stationId };
      if (longitude != null && latitude != null) {
        body.longitude = longitude;
        body.latitude = latitude;
      }
      this.setData({ ending: true });
      app.request('/api/orders/' + riding.id + '/end', 'PUT', body)
        .then((order) => {
          this.stopTimer();
          const minutes = order.duration == null ? '-' : order.duration + ' 分钟';
          const fee = order.amount == null ? '-' : order.amount + ' 元';
          wx.showModal({
            title: '还车成功',
            content: '本次骑行 ' + minutes + '\n费用 ' + fee,
            showCancel: false,
            confirmText: '完成',
            confirmColor: '#10C9AE',
            success: () => {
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
    };

    if (this.location) {
      finish(this.location.longitude, this.location.latitude);
    } else {
      // 定位尚未完成：同样走位置注入优先的解析，避免注入模式下误用真实 GPS
      this.resolvePosition().then(({ pos }) => {
        if (pos) {
          finish(pos.longitude, pos.latitude);
        } else {
          finish();
        }
      });
    }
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
            this.startRide(bike.id, bike.stationId);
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
    this.startRide(bike.id, bike.stationId);
  },

  /** 开锁用车：POST /api/orders/start */
  startRide(bikeId, stationId) {
    if (!stationId) {
      wx.showToast({ title: '该车辆未绑定站点，暂不可租', icon: 'none' });
      return;
    }
    app.request('/api/orders/start', 'POST', { bikeId: bikeId, startStationId: stationId })
      .then(() => {
        wx.showToast({ title: '开锁成功', icon: 'success' });
        this.setData({ pickedBikeIndex: -1, pickedBikeLabel: '' });
        this.init();
      })
      .catch(() => { });
  }
});
