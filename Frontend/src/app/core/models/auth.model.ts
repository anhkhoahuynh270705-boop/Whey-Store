export interface UserProfile {
  id: string;
  username: string;
  email: string;
  fullName: string;
  phone: string;
  address?: string | null;
  role?: string;
  status?: string;
  createdAt?: string | null;
  avatarUrl?: string | null;
}

export interface BffSession {
  authenticated: boolean;
  userId?: string | null;
  username?: string | null;
  fullName?: string | null;
  firstName?: string | null;
  lastName?: string | null;
  email?: string | null;
  emailVerified?: boolean;
  phone?: string | null;
  address?: string | null;
  roles?: string[];
  avatarUrl?: string | null;
}

export interface MembershipInfo {
  userId: string;
  points: number;
  lifetimePoints: number;
  tier: string;
  tierLabel: string;
  discountPercent: number;
  nextTier?: string | null;
  nextTierLabel?: string | null;
  pointsToNextTier?: number | null;
}