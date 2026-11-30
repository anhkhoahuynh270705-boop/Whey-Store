export interface UserAccount {
  id: string;
  userId?: string;
  phoneNumber?: string;
  username: string;
  email: string;
  fullName: string;
  phone?: string;
  address?: string;
  role: 'ADMIN' | 'STAFF' | 'CUSTOMER';
  status: 'ACTIVE' | 'DISABLED';
  createdAt: string;
  updatedAt?: string;
  avatarUrl?: string | null;
}

export interface UpdateUserPayload {
  fullName: string;
  email: string;
  phone?: string;
  address?: string;
  role: 'ADMIN' | 'STAFF' | 'CUSTOMER';
}

export interface ChangePasswordPayload {
  newPassword: string;
  confirmPassword: string;
}