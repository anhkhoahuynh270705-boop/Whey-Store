import { CommonModule } from '@angular/common';
import { Component, ElementRef, OnInit, ViewChild, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AiChatService } from '../service/ai-chat.service';
import { AiChatMessage } from '../model/ai-chat.model';

@Component({
  selector: 'app-ai-chat',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './ai-chat.component.html',
  styleUrl: './ai-chat.component.scss',
})
export class AiChatComponent implements OnInit {
  @ViewChild('messageList') private messageList?: ElementRef<HTMLDivElement>;

  private readonly autoReplyNotice =
    'Đây là tin nhắn tự động. Bạn vui lòng đợi trong giây lát. Để được phản hồi nhanh hơn, vui lòng liên hệ qua Zalo: 0932082976, Facebook hoặc Instagram.';

  readonly messages: AiChatMessage[] = [
    {
      role: 'assistant',
      content: 'Xin chào! Mình là trợ lý GAINOVA. Bạn cần tư vấn về dinh dưỡng thể thao hay cách đặt hàng?',
    },
  ];

  isOpen = false;
  isSending = false;
  draft = '';
  private sessionId: string | null = null;
  private hasShownAutoReplyNotice = false;

  private readonly chatService = inject(AiChatService);

  ngOnInit(): void {
    this.sessionId = sessionStorage.getItem('gainova-ai-chat-session');
    if (!this.sessionId) return;
    this.hasShownAutoReplyNotice = true;

    this.chatService.history(this.sessionId).subscribe({
      next: (history) => {
        this.messages.splice(1, this.messages.length - 1, ...history.messages);
        this.scrollToLatest();
      },
      error: (error: { status?: number }) => {
        if (error.status === 404) {
          this.sessionId = null;
          this.hasShownAutoReplyNotice = false;
          sessionStorage.removeItem('gainova-ai-chat-session');
        }
      },
    });
  }

  toggle(): void {
    this.isOpen = !this.isOpen;
    if (this.isOpen) this.scrollToLatest();
  }

  send(): void {
    const content = this.draft.trim();
    if (!content || this.isSending) return;

    this.messages.push({ role: 'user', content });
    if (!this.sessionId && !this.hasShownAutoReplyNotice) {
      this.messages.push({ role: 'assistant', content: this.autoReplyNotice, contactNotice: true });
      this.hasShownAutoReplyNotice = true;
    }
    this.draft = '';
    this.isSending = true;
    this.scrollToLatest();

    this.chatService.send(this.sessionId, content).subscribe({
      next: ({ sessionId, reply }) => {
        this.sessionId = sessionId;
        sessionStorage.setItem('gainova-ai-chat-session', sessionId);
        this.messages.push({ role: 'assistant', content: reply });
        this.isSending = false;
        this.scrollToLatest();
      },
      error: (error: { status?: number }) => {
        const message = error.status === 429
          ? 'Bạn gửi hơi nhanh. Hãy đợi một phút rồi thử lại nhé.'
          : error.status === 503
            ? 'Groq chưa nhận API key hợp lệ. Vui lòng kiểm tra cấu hình GROQ_API_KEY.'
            : error.status === 502
              ? 'Groq chưa xử lý được yêu cầu. Vui lòng kiểm tra model và log của ai-chat-service.'
            : 'Mình chưa kết nối được với trợ lý AI. Bạn thử gửi lại sau nhé.';
        this.messages.push({ role: 'assistant', content: message });
        this.isSending = false;
        this.scrollToLatest();
      },
    });
  }

  onEnter(event: Event): void {
    if (event instanceof KeyboardEvent && event.shiftKey) return;
    event.preventDefault();
    this.send();
  }

  newConversation(): void {
    const oldSessionId = this.sessionId;
    this.sessionId = null;
    this.hasShownAutoReplyNotice = false;
    sessionStorage.removeItem('gainova-ai-chat-session');
    this.messages.splice(0, this.messages.length, {
      role: 'assistant',
      content: 'Xin chào! Mình là trợ lý GAINOVA. Bạn cần tư vấn về dinh dưỡng thể thao hay cách đặt hàng?',
    });
    if (oldSessionId) this.chatService.deleteSession(oldSessionId).subscribe();
  }

  private scrollToLatest(): void {
    setTimeout(() => {
      const element = this.messageList?.nativeElement;
      if (element) element.scrollTop = element.scrollHeight;
    });
  }
}
