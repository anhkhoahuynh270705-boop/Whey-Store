import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { EXPECTED_HTTP_STATUSES } from '../../../core/interceptors/expected-http-statuses';
import { AiChatHistory, AiChatResponse } from '../model/ai-chat.model';


@Injectable({ providedIn: 'root' })
export class AiChatService {
  private readonly http = inject(HttpClient);
  private readonly api = environment.apiUrl;

  send(sessionId: string | null, message: string): Observable<AiChatResponse> {
    return this.http.post<AiChatResponse>(
      `${this.api}/ai/chat`,
      { sessionId, message },
      {
        context: new HttpContext().set(EXPECTED_HTTP_STATUSES, [0, 400, 404, 429, 502, 503, 504]),
      },
    );
  }

  history(sessionId: string): Observable<AiChatHistory> {
    return this.http.get<AiChatHistory>(`${this.api}/ai/chat/${sessionId}`, {
      context: new HttpContext().set(EXPECTED_HTTP_STATUSES, [0, 404]),
    });
  }

  deleteSession(sessionId: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/ai/chat/${sessionId}`, {
      context: new HttpContext().set(EXPECTED_HTTP_STATUSES, [0, 404]),
    });
  }
}
