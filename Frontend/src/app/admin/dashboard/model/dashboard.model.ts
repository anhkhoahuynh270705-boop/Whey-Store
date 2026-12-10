export interface RevenuePoint {
  label: string;
  date: string;
  value: number;
}
export interface StatusSlice {
  status: string;
  label: string;
  tone: string;
  count: number;
  percent: number;
}

export interface DashboardFilterSelection {
  type: 'date' | 'status' | 'province';
  value: string;
}

export interface ProvinceWheySales {
  code: string;
  name: string;
  x: number;
  y: number;
  buyers: number;
  units: number;
  favoriteType: string;
  favoriteProduct: string;
}

export interface WheyTypeSales {
  name: string;
  units: number;
  share: number;
}

export interface NationwideWheyAnalytics {
  totalBuyers: number;
  totalUnits: number;
  favoriteType: string;
  favoriteTypeUnits: number;
  favoriteProduct: string;
  unlocatedBuyers: number;
  types: WheyTypeSales[];
  provinces: ProvinceWheySales[];
}

export interface ProvinceDefinition {
  code: string;
  name: string;
  aliases: string[];
  x: number;
  y: number;
}

