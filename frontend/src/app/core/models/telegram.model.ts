export interface TelegramConnectionDto {
  status: 'NOT_AUTHENTICATED' | 'WAITING_PHONE' | 'WAITING_CODE' | 'WAITING_PASSWORD' | 'READY' | 'ERROR';
  phoneNumberHint?: string;
  errorMessage?: string;
}

export interface TelegramChatDto {
  chatId: number;
  title: string;
  type: string;
  isAlreadyAdded: boolean;
}

export interface ChatListResponse<T> {
  items: T[];
  nextCursor?: string | null;
}
