export interface Branch {
  id: number;
  code: string;
  name: string;
  address: string;
  phone: string;
  managerName: string | null;
  email: string | null;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface BranchRequest {
  code: string;
  name: string;
  address: string;
  phone: string;
  managerName: string | null;
  email: string | null;
  active: boolean;
}
