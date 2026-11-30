import { Component, EventEmitter, Output, inject, signal, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TelegramService } from '../../core/services/telegram.service';
import { CourseService } from '../../core/services/course.service';
import { TelegramConnectionDto, TelegramChatDto } from '../../core/models/telegram.model';

@Component({
  selector: 'app-telegram-modal',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="modal-backdrop" (click)="close.emit()">
      <div class="modal-card" (click)="$event.stopPropagation()">
        <div class="modal-header">
          <h3>Conectar Conta Telegram & Chats</h3>
          <button class="close-btn" (click)="close.emit()">✕</button>
        </div>

        <div class="modal-body">
          <!-- Step 1: Telefone -->
          <div *ngIf="connection()?.status === 'NOT_AUTHENTICATED' || connection()?.status === 'WAITING_PHONE'" class="auth-step">
            <p class="step-desc">Insira seu telefone com código do país (ex: <code>+5511999999999</code>) para receber o código no Telegram.</p>
            <div class="input-group">
              <input type="text" [(ngModel)]="phoneNumber" placeholder="+5511999999999" class="form-input" />
              <button class="btn btn-primary" [disabled]="loading() || !phoneNumber" (click)="startAuth()">
                {{ loading() ? 'Enviando...' : 'Enviar Código' }}
              </button>
            </div>
          </div>

          <!-- Step 2: Código -->
          <div *ngIf="connection()?.status === 'WAITING_CODE'" class="auth-step">
            <p class="step-desc">Código de verificação enviado para o seu aplicativo Telegram.</p>
            <div class="input-group">
              <input type="text" [(ngModel)]="authCode" placeholder="Código (ex: 12345)" class="form-input" />
              <button class="btn btn-primary" [disabled]="loading() || !authCode" (click)="submitCode()">
                {{ loading() ? 'Validando...' : 'Confirmar Código' }}
              </button>
            </div>
          </div>

          <!-- Step 3: Senha 2FA -->
          <div *ngIf="connection()?.status === 'WAITING_PASSWORD'" class="auth-step">
            <p class="step-desc">Sua conta possui verificação em duas etapas (2FA). Digite sua senha da nuvem.</p>
            <div class="input-group">
              <input type="password" [(ngModel)]="authPassword" placeholder="Sua senha 2FA" class="form-input" />
              <button class="btn btn-primary" [disabled]="loading() || !authPassword" (click)="submitPassword()">
                {{ loading() ? 'Autenticando...' : 'Entrar' }}
              </button>
            </div>
          </div>

          <!-- Step 4: Conectado -> Lista de chats para importar -->
          <div *ngIf="connection()?.status === 'READY'" class="chats-step">
            <div class="chats-header">
              <h4>Seus grupos e canais disponíveis</h4>
              <button class="btn btn-secondary btn-sm" (click)="loadChats()">Atualizar Chats</button>
            </div>

            <!-- Barra de Pesquisa de Chats -->
            <div class="chat-search-bar">
              <input type="text"
                     [(ngModel)]="chatSearchQuery"
                     (keyup.enter)="loadChats()"
                     placeholder="Buscar canais ou grupos no Telegram..."
                     class="form-input search-input" />
              <button class="btn btn-primary btn-sm" (click)="loadChats()">Buscar</button>
            </div>

            <div *ngIf="loadingChats()" class="loading-state">Carregando chats do Telegram...</div>

            <div *ngIf="!loadingChats() && chats().length === 0" class="empty-state">
              Nenhum grupo ou canal de vídeo encontrado.
            </div>

            <div class="chat-list" *ngIf="!loadingChats() && chats().length > 0">
              <div *ngFor="let chat of chats()" class="chat-item">
                <div class="chat-info">
                  <span class="chat-title">{{ chat.title }}</span>
                  <span class="chat-type">{{ chat.type }}</span>
                </div>
                <div class="chat-action">
                  <button *ngIf="!chat.isAlreadyAdded"
                          class="btn btn-primary btn-sm"
                          [disabled]="addingChatId() === chat.chatId"
                          (click)="addCourse(chat)">
                    {{ addingChatId() === chat.chatId ? 'Adicionando...' : '+ Adicionar Curso' }}
                  </button>
                  <span *ngIf="chat.isAlreadyAdded" class="badge-added">✓ Adicionado</span>
                </div>
              </div>
            </div>
          </div>

          <!-- Mensagens de erro -->
          <div *ngIf="errorMessage()" class="alert-error">
            {{ errorMessage() }}
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .modal-backdrop {
      position: fixed;
      inset: 0;
      background: rgba(0, 0, 0, 0.75);
      display: flex;
      align-items: center;
      justify-content: center;
      z-index: 100;
      backdrop-filter: blur(4px);
    }

    .modal-card {
      background: #161b26;
      border: 1px solid #283144;
      border-radius: 12px;
      width: 90%;
      max-width: 580px;
      max-height: 85vh;
      display: flex;
      flex-direction: column;
      box-shadow: 0 20px 40px rgba(0, 0, 0, 0.5);
      color: #f1f5f9;
    }

    .modal-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 1.25rem 1.5rem;
      border-bottom: 1px solid #242c3d;

      h3 { margin: 0; font-size: 1.15rem; font-weight: 600; }
      .close-btn { background: none; border: none; color: #94a3b8; font-size: 1.2rem; cursor: pointer; }
    }

    .modal-body {
      padding: 1.5rem;
      overflow-y: auto;
    }

    .step-desc {
      color: #94a3b8;
      font-size: 0.9rem;
      margin-top: 0;
      margin-bottom: 1rem;
      line-height: 1.5;
    }

    .input-group {
      display: flex;
      gap: 0.5rem;
    }

    .form-input {
      flex: 1;
      background: #0f131a;
      border: 1px solid #2e384d;
      border-radius: 6px;
      padding: 0.6rem 0.9rem;
      color: #f8fafc;
      font-size: 0.95rem;

      &:focus {
        outline: none;
        border-color: #38bdf8;
      }
    }

    .chats-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 0.75rem;
      h4 { margin: 0; font-size: 1rem; }
    }

    .chat-search-bar {
      display: flex;
      gap: 0.5rem;
      margin-bottom: 1rem;
      .search-input {
        flex: 1;
      }
    }

    .chat-list {
      display: flex;
      flex-direction: column;
      gap: 0.6rem;
      max-height: 380px;
      overflow-y: auto;
    }

    .chat-item {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 0.75rem 1rem;
      background: #1b212f;
      border: 1px solid #283144;
      border-radius: 8px;
    }

    .chat-info {
      display: flex;
      flex-direction: column;
      gap: 0.2rem;

      .chat-title { font-weight: 500; font-size: 0.95rem; }
      .chat-type { font-size: 0.75rem; color: #64748b; text-transform: uppercase; }
    }

    .badge-added {
      font-size: 0.8rem;
      color: #4ade80;
      background: rgba(34, 197, 94, 0.12);
      padding: 0.25rem 0.6rem;
      border-radius: 4px;
    }

    .alert-error {
      margin-top: 1rem;
      padding: 0.75rem 1rem;
      background: rgba(239, 68, 68, 0.15);
      border: 1px solid #ef4444;
      border-radius: 6px;
      color: #fca5a5;
      font-size: 0.85rem;
    }

    .btn {
      padding: 0.6rem 1rem;
      border-radius: 6px;
      font-weight: 500;
      border: none;
      cursor: pointer;
      transition: background 0.15s;

      &.btn-primary {
        background: #0284c7;
        color: white;
        &:hover:not(:disabled) { background: #0369a1; }
      }
      &.btn-secondary {
        background: #242c3d;
        color: #e2e8f0;
        &:hover { background: #333e54; }
      }
      &.btn-sm {
        padding: 0.35rem 0.7rem;
        font-size: 0.8rem;
      }
      &:disabled { opacity: 0.6; cursor: not-allowed; }
    }
  `]
})
export class TelegramModalComponent implements OnInit {
  @Output() close = new EventEmitter<void>();
  @Output() courseAdded = new EventEmitter<void>();

  private readonly telegramService = inject(TelegramService);
  private readonly courseService = inject(CourseService);

  readonly connection = signal<TelegramConnectionDto | null>(null);
  readonly chats = signal<TelegramChatDto[]>([]);
  readonly loading = signal(false);
  readonly loadingChats = signal(false);
  readonly addingChatId = signal<number | null>(null);
  readonly errorMessage = signal<string | null>(null);

  phoneNumber = '';
  authCode = '';
  authPassword = '';
  chatSearchQuery = '';

  ngOnInit(): void {
    this.refreshConnection();
  }

  refreshConnection(): void {
    this.telegramService.getConnection().subscribe({
      next: (conn) => {
        this.connection.set(conn);
        if (conn.status === 'READY') {
          this.loadChats();
        }
      },
      error: (err) => this.errorMessage.set('Não foi possível verificar status da conexão.')
    });
  }

  startAuth(): void {
    if (!this.phoneNumber) return;
    this.loading.set(true);
    this.errorMessage.set(null);
    this.telegramService.startConnection(this.phoneNumber).subscribe({
      next: (conn) => {
        this.loading.set(false);
        this.connection.set(conn);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(err.error?.detail || 'Erro ao enviar número de telefone.');
      }
    });
  }

  submitCode(): void {
    if (!this.authCode) return;
    this.loading.set(true);
    this.errorMessage.set(null);
    this.telegramService.submitCode(this.authCode).subscribe({
      next: (conn) => {
        this.loading.set(false);
        this.connection.set(conn);
        if (conn.status === 'READY') {
          this.loadChats();
        }
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(err.error?.detail || 'Código de verificação incorreto.');
      }
    });
  }

  submitPassword(): void {
    if (!this.authPassword) return;
    this.loading.set(true);
    this.errorMessage.set(null);
    this.telegramService.submitPassword(this.authPassword).subscribe({
      next: (conn) => {
        this.loading.set(false);
        this.connection.set(conn);
        if (conn.status === 'READY') {
          this.loadChats();
        }
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(err.error?.detail || 'Senha 2FA incorreta.');
      }
    });
  }

  loadChats(): void {
    this.loadingChats.set(true);
    this.errorMessage.set(null);
    this.telegramService.listChats(100, this.chatSearchQuery).subscribe({
      next: (res) => {
        this.chats.set(res.items);
        this.loadingChats.set(false);
      },
      error: (err) => {
        this.loadingChats.set(false);
        this.errorMessage.set('Erro ao carregar chats do Telegram.');
      }
    });
  }

  addCourse(chat: TelegramChatDto): void {
    this.addingChatId.set(chat.chatId);
    this.errorMessage.set(null);
    this.courseService.addCourse({ telegramChatId: chat.chatId }).subscribe({
      next: () => {
        this.addingChatId.set(null);
        chat.isAlreadyAdded = true;
        this.courseAdded.emit();
      },
      error: (err) => {
        this.addingChatId.set(null);
        this.errorMessage.set(err.error?.detail || 'Erro ao adicionar curso.');
      }
    });
  }
}
