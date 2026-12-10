export interface AiChatMessage {
  role: 'user' | 'assistant';
  content: string;
  contactNotice?: boolean;
}

export interface AiChatResponse {
  sessionId: string;
  reply: string;
}

export interface AiChatHistory {
  sessionId: string;
  messages: AiChatMessage[];
}
