export interface NotificationItem {
  id: number;
  userId: string;
  title: string;
  content: string;
  type: string;
  referenceId?: number;
  linkUrl?: string;
  read: boolean;
  createdAt: string;
}
