import { Order } from '../../orders/model/order.model';
import { NationwideWheyAnalytics, ProvinceDefinition } from '../model/dashboard.model';


// Current province/city labels; predecessor names are included to read older saved addresses.
const PROVINCES: ProvinceDefinition[] = [
  { code: 'laichau', name: 'Lai Châu', aliases: ['Lai Châu'], x: 11, y: 10 },
  { code: 'dienbien', name: 'Điện Biên', aliases: ['Điện Biên'], x: 8, y: 17 },
  { code: 'sonla', name: 'Sơn La', aliases: ['Sơn La'], x: 18, y: 22 },
  { code: 'langson', name: 'Lạng Sơn', aliases: ['Lạng Sơn'], x: 45, y: 18 },
  { code: 'caobang', name: 'Cao Bằng', aliases: ['Cao Bằng'], x: 43, y: 9 },
  { code: 'quangninh', name: 'Quảng Ninh', aliases: ['Quảng Ninh'], x: 54, y: 20 },
  { code: 'thanhhoa', name: 'Thanh Hóa', aliases: ['Thanh Hóa', 'Thanh Hoá'], x: 31, y: 30 },
  { code: 'nghean', name: 'Nghệ An', aliases: ['Nghệ An'], x: 23, y: 36 },
  { code: 'hatinh', name: 'Hà Tĩnh', aliases: ['Hà Tĩnh'], x: 32, y: 42 },
  {
    code: 'hanoi',
    name: 'Hà Nội',
    aliases: ['Hà Nội', 'Ha Noi', 'Hanoi', 'TP Hà Nội', 'Thành phố Hà Nội'],
    x: 36,
    y: 18,
  },
  {
    code: 'hue',
    name: 'Huế',
    aliases: ['Huế', 'Thừa Thiên Huế', 'Thua Thien Hue', 'TP Huế', 'Thành phố Huế'],
    x: 48,
    y: 52,
  },
  {
    code: 'tuyenquang',
    name: 'Tuyên Quang',
    aliases: ['Tuyên Quang', 'Hà Giang', 'Ha Giang'],
    x: 29,
    y: 15,
  },
  { code: 'laocai', name: 'Lào Cai', aliases: ['Lào Cai', 'Yên Bái', 'Yen Bai'], x: 20, y: 11 },
  {
    code: 'thainguyen',
    name: 'Thái Nguyên',
    aliases: ['Thái Nguyên', 'Bắc Kạn', 'Bac Kan'],
    x: 37,
    y: 14,
  },
  {
    code: 'phutho',
    name: 'Phú Thọ',
    aliases: ['Phú Thọ', 'Hòa Bình', 'Hoa Binh', 'Vĩnh Phúc', 'Vinh Phuc'],
    x: 28,
    y: 21,
  },
  {
    code: 'bacninh',
    name: 'Bắc Ninh',
    aliases: ['Bắc Ninh', 'Bắc Giang', 'Bac Giang'],
    x: 42,
    y: 20,
  },
  {
    code: 'hungyen',
    name: 'Hưng Yên',
    aliases: ['Hưng Yên', 'Thái Bình', 'Thai Binh'],
    x: 41,
    y: 23,
  },
  {
    code: 'ninhbinh',
    name: 'Ninh Bình',
    aliases: ['Ninh Bình', 'Hà Nam', 'Ha Nam', 'Nam Định', 'Nam Dinh'],
    x: 37,
    y: 26,
  },
  {
    code: 'quangtri',
    name: 'Quảng Trị',
    aliases: ['Quảng Trị', 'Quảng Bình', 'Quang Binh'],
    x: 44,
    y: 48,
  },
  {
    code: 'danang',
    name: 'Đà Nẵng',
    aliases: ['Đà Nẵng', 'Da Nang', 'TP Đà Nẵng', 'Thành phố Đà Nẵng', 'Quảng Nam', 'Quang Nam'],
    x: 51,
    y: 55,
  },
  { code: 'quangngai', name: 'Quảng Ngãi', aliases: ['Quảng Ngãi', 'Kon Tum'], x: 54, y: 61 },
  { code: 'gialai', name: 'Gia Lai', aliases: ['Gia Lai', 'Bình Định', 'Binh Dinh'], x: 42, y: 69 },
  {
    code: 'daklak',
    name: 'Đắk Lắk',
    aliases: ['Đắk Lắk', 'Dak Lak', 'Phú Yên', 'Phu Yen'],
    x: 39,
    y: 73,
  },
  {
    code: 'khanhhoa',
    name: 'Khánh Hòa',
    aliases: ['Khánh Hòa', 'Khánh Hoà', 'Ninh Thuận', 'Ninh Thuan'],
    x: 57,
    y: 75,
  },
  {
    code: 'lamdong',
    name: 'Lâm Đồng',
    aliases: ['Lâm Đồng', 'Đắk Nông', 'Dak Nong', 'Bình Thuận', 'Binh Thuan'],
    x: 47,
    y: 81,
  },
  {
    code: 'dongnai',
    name: 'Đồng Nai',
    aliases: ['Đồng Nai', 'Bình Phước', 'Binh Phuoc'],
    x: 43,
    y: 84,
  },
  { code: 'taynguyen', name: 'Tây Ninh', aliases: ['Tây Ninh', 'Long An'], x: 34, y: 85 },
  {
    code: 'dongthap',
    name: 'Đồng Tháp',
    aliases: ['Đồng Tháp', 'Tiền Giang', 'Tien Giang'],
    x: 28,
    y: 90,
  },
  {
    code: 'vinhlong',
    name: 'Vĩnh Long',
    aliases: ['Vĩnh Long', 'Bến Tre', 'Ben Tre', 'Trà Vinh', 'Tra Vinh'],
    x: 35,
    y: 92,
  },
  { code: 'camau', name: 'Cà Mau', aliases: ['Cà Mau', 'Bạc Liêu', 'Bac Lieu'], x: 25, y: 98 },
  {
    code: 'angiang',
    name: 'An Giang',
    aliases: ['An Giang', 'Kiên Giang', 'Kien Giang'],
    x: 19,
    y: 92,
  },
  {
    code: 'cantho',
    name: 'Cần Thơ',
    aliases: [
      'Cần Thơ',
      'Can Tho',
      'TP Cần Thơ',
      'Thành phố Cần Thơ',
      'Hậu Giang',
      'Hau Giang',
      'Sóc Trăng',
      'Soc Trang',
    ],
    x: 31,
    y: 93,
  },
  {
    code: 'haiphong',
    name: 'Hải Phòng',
    aliases: [
      'Hải Phòng',
      'Hai Phong',
      'TP Hải Phòng',
      'Thành phố Hải Phòng',
      'Hải Dương',
      'Hai Duong',
    ],
    x: 48,
    y: 23,
  },
  {
    code: 'hochiminh',
    name: 'TP. Hồ Chí Minh',
    aliases: [
      'Hồ Chí Minh',
      'Ho Chi Minh',
      'TP Hồ Chí Minh',
      'TP. Hồ Chí Minh',
      'Thành phố Hồ Chí Minh',
      'Sai Gon',
      'Sài Gòn',
      'Bà Rịa Vũng Tàu',
      'Ba Ria Vung Tau',
      'Bình Dương',
      'Binh Duong',
    ],
    x: 39,
    y: 87,
  },
];

const normalize = (value: string): string =>
  value
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/gi, 'd')
    .toLocaleLowerCase('vi')
    .replace(/[^a-z0-9]+/g, ' ')
    .trim()
    .replace(/\s+/g, ' ');

const provinceNames = new Map(PROVINCES.map((province) => [province.code, province.name]));

function detailsOf(order: Order): Record<string, unknown> {
  const raw = order.shippingDetails;
  if (!raw) return {};
  try {
    const details: unknown = JSON.parse(raw);
    return details && typeof details === 'object' ? (details as Record<string, unknown>) : {};
  } catch {
    return {};
  }
}

export function provinceCodeForOrder(order: Order): string | null {
  const details = detailsOf(order);
  const explicit = [details['province'], details['provinceName'], details['city']]
    .filter((value): value is string => typeof value === 'string' && value.trim().length > 0)
    .join(' ');
  const address = ` ${normalize(
    [explicit, order.shippingAddress, details['addressLine'], details['district'], details['ward']]
      .filter((value): value is string => typeof value === 'string')
      .join(' '),
  )} `;
  if (address.trim().length === 0) return null;

  let best: { code: string; length: number; index: number } | null = null;
  for (const province of PROVINCES) {
    for (const alias of province.aliases) {
      const normalizedAlias = normalize(alias);
      const exactIndex = address.lastIndexOf(` ${normalizedAlias} `);
      if (
        exactIndex >= 0 &&
        (!best ||
          normalizedAlias.length > best.length ||
          (normalizedAlias.length === best.length && exactIndex > best.index))
      ) {
        best = { code: province.code, length: normalizedAlias.length, index: exactIndex };
      }
    }
  }
  return best?.code ?? null;
}

export function provinceName(code: string): string {
  return provinceNames.get(code) ?? code;
}

export function provinceCodeForBoundaryName(name: string): string | null {
  const candidate = normalize(name)
    .replace(/\b(city|province|municipality|tinh|thanh pho)\b/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
  return (
    PROVINCES.find((province) =>
      [province.name, ...province.aliases].some((alias) => normalize(alias) === candidate),
    )?.code ?? null
  );
}

function wheyType(productName: string): string | null {
  const name = normalize(productName);
  if (/\b(hydrolyzed|hydrolysate|hydroly|hydro)\b/.test(name)) return 'Whey Hydrolyzed';
  if (/\b(isolate|iso 100|iso100)\b/.test(name)) return 'Whey Isolate';
  if (/\bwhey\b/.test(name)) return 'Whey Blend / Concentrate';
  return null;
}

export function nationwideWheyAnalytics(orders: Order[]): NationwideWheyAnalytics {
  const validOrders = orders.filter(
    (order) => !['CANCELLED', 'PAYMENT_FAILED'].includes(order.status),
  );
  const buyers = new Set<string>();
  const unlocatedBuyers = new Set<string>();
  const globalTypes = new Map<string, { units: number; products: Map<string, number> }>();
  const regionData = new Map(
    PROVINCES.map((province) => [
      province.code,
      {
        buyers: new Set<string>(),
        units: 0,
        types: new Map<string, number>(),
        products: new Map<string, number>(),
      },
    ]),
  );
  let totalUnits = 0;

  for (const order of validOrders) {
    const wheyItems = (order.items ?? [])
      .map((item) => ({ item, type: wheyType(item.productName) }))
      .filter(
        (entry): entry is { item: (typeof order.items)[number]; type: string } => !!entry.type,
      );
    if (!wheyItems.length) continue;

    buyers.add(order.userId);
    const provinceCode = provinceCodeForOrder(order);
    const region = provinceCode ? regionData.get(provinceCode) : undefined;
    if (region) region.buyers.add(order.userId);
    else unlocatedBuyers.add(order.userId);

    for (const { item, type } of wheyItems) {
      const units = Math.max(0, Number(item.quantity) || 0);
      totalUnits += units;
      const global = globalTypes.get(type) ?? { units: 0, products: new Map<string, number>() };
      global.units += units;
      global.products.set(item.productName, (global.products.get(item.productName) ?? 0) + units);
      globalTypes.set(type, global);
      if (region) {
        region.units += units;
        region.types.set(type, (region.types.get(type) ?? 0) + units);
        region.products.set(item.productName, (region.products.get(item.productName) ?? 0) + units);
      }
    }
  }

  const types = [...globalTypes]
    .map(([name, value]) => ({
      name,
      units: value.units,
      share: totalUnits ? value.units / totalUnits : 0,
    }))
    .sort((a, b) => b.units - a.units);
  const favorite = types[0];
  const favoriteProduct = favorite
    ? ([...(globalTypes.get(favorite.name)?.products ?? [])].sort((a, b) => b[1] - a[1])[0]?.[0] ??
      '')
    : '';

  return {
    totalBuyers: buyers.size,
    totalUnits,
    favoriteType: favorite?.name ?? 'Chưa có dữ liệu',
    favoriteTypeUnits: favorite?.units ?? 0,
    favoriteProduct,
    unlocatedBuyers: unlocatedBuyers.size,
    types,
    provinces: PROVINCES.map((province) => {
      const value = regionData.get(province.code)!;
      const favoriteType =
        [...value.types].sort((a, b) => b[1] - a[1])[0]?.[0] ?? 'Chưa có dữ liệu';
      const favoriteProduct = [...value.products].sort((a, b) => b[1] - a[1])[0]?.[0] ?? '';
      return {
        code: province.code,
        name: province.name,
        x: province.x,
        y: province.y,
        buyers: value.buyers.size,
        units: value.units,
        favoriteType,
        favoriteProduct,
      };
    }),
  };
}
