import { CheckoutAttempt } from '../model/checkout.model';

export function selectAttempt(
  previous: CheckoutAttempt | null,
  fingerprint: string,
): CheckoutAttempt {
  if (previous && previous.state !== 'completed' && previous.state !== 'failed') {
    if (previous.processId) return previous;
    if (previous.fingerprint !== fingerprint) {
      throw new Error(
        'Lần đặt hàng trước chưa rõ kết quả. Giữ nguyên thông tin để thử lại hoặc kiểm tra đơn hàng trước.',
      );
    }
    return previous;
  }
  return { key: `v2:${crypto.randomUUID()}`, fingerprint, state: 'pending' };
}

export async function requestFingerprint(request: unknown): Promise<string> {
  const bytes = new TextEncoder().encode(JSON.stringify(request));
  const hash = await crypto.subtle.digest('SHA-256', bytes);
  return Array.from(new Uint8Array(hash), (byte) => byte.toString(16).padStart(2, '0')).join('');
}
