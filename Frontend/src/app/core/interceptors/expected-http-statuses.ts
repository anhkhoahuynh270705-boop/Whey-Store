import { HttpContextToken } from '@angular/common/http';

// Only suppress global notifications for statuses the caller explicitly handles.
export const EXPECTED_HTTP_STATUSES = new HttpContextToken<readonly number[]>(() => []);
