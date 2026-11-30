import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { TelegramConnectionDto, TelegramChatDto, ChatListResponse } from '../models/telegram.model';

@Injectable({
  providedIn: 'root'
})
export class TelegramService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = 'http://127.0.0.1:8080/api/v1/telegram';

  getConnection(): Observable<TelegramConnectionDto> {
    return this.http.get<TelegramConnectionDto>(`${this.baseUrl}/connection`);
  }

  startConnection(phoneNumber: string): Observable<TelegramConnectionDto> {
    return this.http.post<TelegramConnectionDto>(`${this.baseUrl}/connection`, { phoneNumber });
  }

  submitCode(code: string): Observable<TelegramConnectionDto> {
    return this.http.post<TelegramConnectionDto>(`${this.baseUrl}/connection/code`, { code });
  }

  submitPassword(password: string): Observable<TelegramConnectionDto> {
    return this.http.post<TelegramConnectionDto>(`${this.baseUrl}/connection/password`, { password });
  }

  listChats(limit = 100, query?: string): Observable<ChatListResponse<TelegramChatDto>> {
    let url = `${this.baseUrl}/chats?limit=${limit}`;
    if (query) {
      url += `&query=${encodeURIComponent(query)}`;
    }
    return this.http.get<ChatListResponse<TelegramChatDto>>(url);
  }
}
