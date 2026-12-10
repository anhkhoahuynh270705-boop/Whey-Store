import { BankInfo } from '../../orders/model/order.model';

export function bankQrUrl(info: BankInfo): string | null {
  if (
    !info.bankName?.trim() ||
    !info.accountNumber?.trim() ||
    !Number.isFinite(info.amount) ||
    info.amount <= 0
  )
    return null;
  const params = new URLSearchParams({
    amount: String(info.amount),
    addInfo: info.transferContent,
    accountName: info.accountHolder,
  });
  return `https://img.vietqr.io/image/${encodeURIComponent(info.bankName.trim())}-${encodeURIComponent(info.accountNumber.trim())}-compact2.svg?${params}`;
}
