/**
 * WGS-84 → GCJ-02（火星坐标）单向转换，仅用于地图展示。
 *
 * 背景：浏览器 Geolocation 给的是 WGS-84，腾讯地图底图是 GCJ-02，
 * 直接用会整体偏移几百米。库里坐标一律保留原值，只在渲染层转一次，
 * 避免「存之前转一次、显示再转一次」的二次偏移。
 *
 * 只对 locationSourceType=1（当前定位）的点使用；手动填写的坐标来源不明，
 * 转换反而可能引入偏移，因此原样展示。算法为公开的 GCJ-02 正向偏移公式。
 */
const PI = Math.PI;
/** 克拉索夫斯基椭球长半轴 / 偏心率平方 */
const A = 6378245.0;
const EE = 0.00669342162296594323;

/** 境外坐标不偏移（GCJ-02 只在国内生效） */
function outOfChina(lat: number, lng: number): boolean {
  return lng < 72.004 || lng > 137.8347 || lat < 0.8293 || lat > 55.8271;
}

function transformLat(x: number, y: number): number {
  let ret =
    -100.0 +
    2.0 * x +
    3.0 * y +
    0.2 * y * y +
    0.1 * x * y +
    0.2 * Math.sqrt(Math.abs(x));
  ret +=
    ((20.0 * Math.sin(6.0 * x * PI) + 20.0 * Math.sin(2.0 * x * PI)) * 2.0) /
    3.0;
  ret +=
    ((20.0 * Math.sin(y * PI) + 40.0 * Math.sin((y / 3.0) * PI)) * 2.0) / 3.0;
  ret +=
    ((160.0 * Math.sin((y / 12.0) * PI) + 320.0 * Math.sin((y * PI) / 30.0)) *
      2.0) /
    3.0;
  return ret;
}

function transformLng(x: number, y: number): number {
  let ret =
    300.0 +
    x +
    2.0 * y +
    0.1 * x * x +
    0.1 * x * y +
    0.1 * Math.sqrt(Math.abs(x));
  ret +=
    ((20.0 * Math.sin(6.0 * x * PI) + 20.0 * Math.sin(2.0 * x * PI)) * 2.0) /
    3.0;
  ret +=
    ((20.0 * Math.sin(x * PI) + 40.0 * Math.sin((x / 3.0) * PI)) * 2.0) / 3.0;
  ret +=
    ((150.0 * Math.sin((x / 12.0) * PI) + 300.0 * Math.sin((x / 30.0) * PI)) *
      2.0) /
    3.0;
  return ret;
}

export function toGcj02(
  latitude: number,
  longitude: number
): { lat: number; lng: number } {
  if (outOfChina(latitude, longitude)) {
    return { lat: latitude, lng: longitude };
  }
  const dLat = transformLat(longitude - 105.0, latitude - 35.0);
  const dLng = transformLng(longitude - 105.0, latitude - 35.0);
  const radLat = (latitude / 180.0) * PI;
  let magic = Math.sin(radLat);
  magic = 1 - EE * magic * magic;
  const sqrtMagic = Math.sqrt(magic);
  const lat =
    latitude + (dLat * 180.0) / (((A * (1 - EE)) / (magic * sqrtMagic)) * PI);
  const lng =
    longitude + (dLng * 180.0) / ((A / sqrtMagic) * Math.cos(radLat) * PI);
  return { lat, lng };
}

/** 按定位来源决定地图展示坐标：当前定位=WGS-84 需要转；手动填写保持原值 */
export function displayLatLng(point: {
  latitude: number;
  longitude: number;
  locationSourceType?: number;
}): { lat: number; lng: number } {
  if (point.locationSourceType === 1) {
    return toGcj02(point.latitude, point.longitude);
  }
  return { lat: point.latitude, lng: point.longitude };
}
