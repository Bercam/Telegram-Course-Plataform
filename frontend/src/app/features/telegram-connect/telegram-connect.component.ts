import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule, Router } from '@angular/router';
import { TelegramService } from '../../core/services/telegram.service';
import { CourseService } from '../../core/services/course.service';
import { TelegramConnectionDto, TelegramChatDto } from '../../core/models/telegram.model';

@Component({
  selector: 'app-telegram-connect',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  template: `
    <div class="connect-page">
      <div class="connect-container">
        <!-- Logo & Header -->
        <div class="brand-header">
          <div class="telegram-avatar">
            <span class="paper-plane">✈</span>
          </div>
          <h1 class="page-title">Conectar ao Telegram</h1>
          <p class="page-subtitle">
            Acesse seus cursos, canais e grupos de vídeo com sincronização local e streaming rápido.
          </p>
        </div>

        <!-- Stepper Visual -->
        <div class="stepper-bar">
          <div class="step-item" [class.active]="currentStep() === 1" [class.done]="currentStep() > 1">
            <div class="step-circle">1</div>
            <span class="step-label">Telefone</span>
          </div>
          <div class="step-line" [class.done]="currentStep() > 1"></div>

          <div class="step-item" [class.active]="currentStep() === 2" [class.done]="currentStep() > 2">
            <div class="step-circle">2</div>
            <span class="step-label">Código</span>
          </div>
          <div class="step-line" [class.done]="currentStep() > 2"></div>

          <div class="step-item" [class.active]="currentStep() === 3" [class.done]="currentStep() > 3">
            <div class="step-circle">3</div>
            <span class="step-label">Senha 2FA</span>
          </div>
          <div class="step-line" [class.done]="currentStep() === 4"></div>

          <div class="step-item" [class.active]="currentStep() === 4" [class.done]="currentStep() === 4">
            <div class="step-circle">✓</div>
            <span class="step-label">Conectado</span>
          </div>
        </div>

        <!-- Card Principal -->
        <div class="auth-card">
          <!-- Alerta de Erro -->
          <div *ngIf="errorMessage()" class="alert-box error">
            <span class="alert-icon">⚠️</span>
            <div class="alert-content">
              <strong>Falha na autenticação:</strong>
              <span>{{ errorMessage() }}</span>
            </div>
          </div>

          <!-- Loading Inicial -->
          <div *ngIf="checkingInitialStatus()" class="loading-panel">
            <div class="spinner"></div>
            <p>Verificando conexão com o Telegram...</p>
          </div>

          <!-- PASSO 1: Telefone -->
          <div *ngIf="!checkingInitialStatus() && currentStep() === 1" class="step-panel">
            <h3 class="panel-title">📱 Informe seu número de telefone</h3>
            <p class="panel-desc">
              Digite seu número com o código do país (DDI) e DDD. O Telegram enviará um código oficial no seu aplicativo.
            </p>

            <form (ngSubmit)="startAuth()" class="auth-form">
              <div class="form-group">
                <label for="phone">Número de Celular</label>
                <input id="phone"
                       type="tel"
                       [(ngModel)]="phoneNumber"
                       name="phoneNumber"
                       placeholder="+55 11 99999-9999"
                       required
                       autofocus
                       class="form-control" />
                <span class="input-hint">Exemplo: +5511999999999 (formato internacional E.164)</span>
              </div>

              <div class="form-actions">
                <button type="submit"
                        class="btn btn-primary btn-lg full-width"
                        [disabled]="loading() || !phoneNumber.trim()">
                  <span *ngIf="!loading()">Enviar Código de Acesso →</span>
                  <span *ngIf="loading()">Enviando para Telegram...</span>
                </button>
              </div>
            </form>

            <div class="security-badge">
              <span>🔒 <strong>Privacidade Garantida:</strong> A sessão TDLib roda 100% no seu computador local. Suas credenciais nunca saem da sua máquina.</span>
            </div>
          </div>

          <!-- PASSO 2: Código -->
          <div *ngIf="!checkingInitialStatus() && currentStep() === 2" class="step-panel">
            <h3 class="panel-title">💬 Digite o código recebido</h3>
            <p class="panel-desc">
              O Telegram enviou um código de segurança para o seu app Telegram ativo
              <strong *ngIf="phoneNumber">({{ phoneNumber }})</strong>.
            </p>

            <form (ngSubmit)="submitCode()" class="auth-form">
              <div class="form-group">
                <label for="code">Código de Verificação</label>
                <input id="code"
                       type="text"
                       [(ngModel)]="authCode"
                       name="authCode"
                       placeholder="12345"
                       maxlength="10"
                       required
                       autofocus
                       class="form-control code-input" />
              </div>

              <div class="form-actions">
                <button type="submit"
                        class="btn btn-primary btn-lg full-width"
                        [disabled]="loading() || !authCode.trim()">
                  <span *ngIf="!loading()">Validar Código →</span>
                  <span *ngIf="loading()">Verificando...</span>
                </button>
              </div>

              <div class="back-action">
                <button type="button" class="btn btn-ghost btn-sm" (click)="resetToPhoneStep()">
                  ← Alterar número de telefone
                </button>
              </div>
            </form>
          </div>

          <!-- PASSO 3: Senha 2FA -->
          <div *ngIf="!checkingInitialStatus() && currentStep() === 3" class="step-panel">
            <h3 class="panel-title">🔒 Verificação em Duas Etapas (2FA)</h3>
            <p class="panel-desc">
              Sua conta do Telegram está protegida por uma senha em nuvem. Digite sua senha para concluir.
            </p>

            <form (ngSubmit)="submitPassword()" class="auth-form">
              <div class="form-group">
                <label for="password">Senha de Proteção 2FA</label>
                <input id="password"
                       type="password"
                       [(ngModel)]="authPassword"
                       name="authPassword"
                       placeholder="Sua senha da nuvem"
                       required
                       autofocus
                       class="form-control" />
              </div>

              <div class="form-actions">
                <button type="submit"
                        class="btn btn-primary btn-lg full-width"
                        [disabled]="loading() || !authPassword.trim()">
                  <span *ngIf="!loading()">Concluir Login →</span>
                  <span *ngIf="loading()">Autenticando...</span>
                </button>
              </div>

              <div class="back-action">
                <button type="button" class="btn btn-ghost btn-sm" (click)="resetToPhoneStep()">
                  ← Voltar ao início
                </button>
              </div>
            </form>
          </div>

          <!-- PASSO 4: Conectado com Sucesso & Seleção de Canais -->
          <div *ngIf="!checkingInitialStatus() && currentStep() === 4" class="step-panel ready-panel">
            <div class="connected-badge-card">
              <span class="check-icon">✓</span>
              <div>
                <h4 class="connected-title">Conta Conectada com Sucesso!</h4>
                <p class="connected-phone">{{ connection()?.phoneNumberHint || 'Telegram Conectado' }}</p>
              </div>
              <a routerLink="/courses" class="btn btn-primary btn-sm btn-go-courses">
                Ver Meus Cursos →
              </a>
            </div>

            <div class="chats-section">
              <div class="chats-toolbar">
                <div>
                  <h4 class="section-heading">Seus Canais e Grupos de Estudo</h4>
                  <p class="section-subheading">Escolha quais grupos deseja importar como cursos na plataforma:</p>
                </div>
                <button class="btn btn-secondary btn-sm" (click)="loadChats()">
                  ↻ Atualizar Canais
                </button>
              </div>

              <!-- Busca de Grupos/Canais -->
              <div class="chat-search-row">
                <input type="text"
                       [(ngModel)]="chatSearchQuery"
                       (keyup.enter)="loadChats()"
                       placeholder="Filtrar grupos e canais no Telegram..."
                       class="form-control search-field" />
                <button class="btn btn-secondary" (click)="loadChats()">
                  Buscar
                </button>
              </div>

              <div *ngIf="loadingChats()" class="chats-loading">
                <div class="spinner"></div>
                <span>Carregando seus chats do Telegram...</span>
              </div>

              <div *ngIf="!loadingChats() && chats().length === 0" class="empty-chats">
                Nenhum canal ou grupo de vídeo encontrado. Crie ou entre em um grupo no seu Telegram para importá-lo.
              </div>

              <div *ngIf="!loadingChats() && chats().length > 0" class="chats-list-grid">
                <div *ngFor="let chat of chats()" class="chat-card-item">
                  <div class="chat-main-info">
                    <span class="chat-card-title">{{ chat.title }}</span>
                    <span class="chat-card-type">{{ chat.type }}</span>
                  </div>
                  <div class="chat-card-action">
                    <button *ngIf="!chat.isAlreadyAdded"
                            class="btn btn-primary btn-sm"
                            [disabled]="addingChatId() === chat.chatId"
                            (click)="addCourse(chat)">
                      {{ addingChatId() === chat.chatId ? 'Adicionando...' : '+ Adicionar Curso' }}
                    </button>
                    <span *ngIf="chat.isAlreadyAdded" class="added-pill">✓ Adicionado</span>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- Escape / Ver cursos locais -->
        <div class="footer-navigation">
          <a routerLink="/courses" class="ghost-link">
            ← Ir para a biblioteca de cursos
          </a>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .connect-page {
      min-height: calc(100vh - 61px);
      background: radial-gradient(circle at top, #151d2a 0%, #0b0e14 70%);
      display: flex;
      justify-content: center;
      padding: 3rem 1.5rem;
    }

    .connect-container {
      width: 100%;
      max-width: 680px;
      display: flex;
      flex-direction: column;
      gap: 1.75rem;
    }

    .brand-header {
      text-align: center;

      .telegram-avatar {
        width: 68px;
        height: 68px;
        margin: 0 auto 1.25rem auto;
        background: linear-gradient(135deg, #0088cc 0%, #29b6f6 100%);
        border-radius: 50%;
        display: flex;
        align-items: center;
        justify-content: center;
        box-shadow: 0 10px 25px rgba(0, 136, 204, 0.4);

        .paper-plane {
          color: white;
          font-size: 2rem;
          transform: rotate(-20deg) translate(-2px, -2px);
          display: inline-block;
        }
      }

      .page-title {
        font-size: 1.85rem;
        font-weight: 700;
        color: #f8fafc;
        margin: 0 0 0.5rem 0;
      }

      .page-subtitle {
        color: #94a3b8;
        font-size: 0.95rem;
        margin: 0 auto;
        max-width: 460px;
        line-height: 1.5;
      }
    }

    /* Stepper */
    .stepper-bar {
      display: flex;
      align-items: center;
      justify-content: space-between;
      padding: 0 1rem;

      .step-item {
        display: flex;
        flex-direction: column;
        align-items: center;
        gap: 0.35rem;

        .step-circle {
          width: 32px;
          height: 32px;
          border-radius: 50%;
          background: #1e2433;
          border: 2px solid #334155;
          display: flex;
          align-items: center;
          justify-content: center;
          font-size: 0.85rem;
          font-weight: 600;
          color: #94a3b8;
          transition: all 0.2s;
        }

        .step-label {
          font-size: 0.75rem;
          color: #64748b;
          font-weight: 500;
        }

        &.active {
          .step-circle {
            background: #0284c7;
            border-color: #38bdf8;
            color: white;
            box-shadow: 0 0 12px rgba(56, 189, 248, 0.5);
          }
          .step-label {
            color: #38bdf8;
            font-weight: 600;
          }
        }

        &.done {
          .step-circle {
            background: #10b981;
            border-color: #34d399;
            color: white;
          }
          .step-label {
            color: #34d399;
          }
        }
      }

      .step-line {
        flex: 1;
        height: 2px;
        background: #1e293b;
        margin: 0 0.5rem -1rem 0.5rem;

        &.done {
          background: #10b981;
        }
      }
    }

    /* Auth Card */
    .auth-card {
      background: #161b26;
      border: 1px solid #283347;
      border-radius: 12px;
      padding: 2rem;
      box-shadow: 0 20px 40px rgba(0, 0, 0, 0.45);
    }

    .step-panel {
      .panel-title {
        font-size: 1.25rem;
        font-weight: 600;
        color: #f8fafc;
        margin: 0 0 0.5rem 0;
      }

      .panel-desc {
        font-size: 0.9rem;
        color: #94a3b8;
        line-height: 1.5;
        margin-bottom: 1.75rem;
      }
    }

    .auth-form {
      display: flex;
      flex-direction: column;
      gap: 1.25rem;

      .form-group {
        display: flex;
        flex-direction: column;
        gap: 0.4rem;

        label {
          font-size: 0.85rem;
          color: #cbd5e1;
          font-weight: 500;
        }

        .input-hint {
          font-size: 0.75rem;
          color: #64748b;
        }
      }

      .form-control {
        background: #0d1117;
        border: 1px solid #30363d;
        color: #f1f5f9;
        padding: 0.75rem 1rem;
        border-radius: 8px;
        font-size: 1rem;
        outline: none;
        transition: border-color 0.2s, box-shadow 0.2s;

        &:focus {
          border-color: #38bdf8;
          box-shadow: 0 0 0 3px rgba(56, 189, 248, 0.15);
        }

        &.code-input {
          font-family: monospace;
          font-size: 1.5rem;
          letter-spacing: 0.3em;
          text-align: center;
        }
      }

      .full-width {
        width: 100%;
        justify-content: center;
      }

      .back-action {
        text-align: center;
        margin-top: 0.5rem;
      }
    }

    .security-badge {
      margin-top: 2rem;
      padding: 0.85rem 1rem;
      background: rgba(56, 189, 248, 0.05);
      border: 1px solid rgba(56, 189, 248, 0.15);
      border-radius: 8px;
      font-size: 0.8rem;
      color: #94a3b8;
      line-height: 1.4;

      strong {
        color: #38bdf8;
      }
    }

    /* Ready State */
    .ready-panel {
      .connected-badge-card {
        display: flex;
        align-items: center;
        gap: 1rem;
        padding: 1.25rem;
        background: rgba(16, 185, 129, 0.1);
        border: 1px solid rgba(16, 185, 129, 0.25);
        border-radius: 10px;
        margin-bottom: 2rem;

        .check-icon {
          width: 38px;
          height: 38px;
          background: #10b981;
          color: white;
          border-radius: 50%;
          display: flex;
          align-items: center;
          justify-content: center;
          font-size: 1.25rem;
          font-weight: 700;
          flex-shrink: 0;
        }

        .connected-title {
          margin: 0;
          font-size: 1rem;
          color: #34d399;
          font-weight: 600;
        }

        .connected-phone {
          margin: 0.15rem 0 0 0;
          font-size: 0.85rem;
          color: #94a3b8;
        }

        .btn-go-courses {
          margin-left: auto;
          white-space: nowrap;
        }
      }

      .chats-section {
        .chats-toolbar {
          display: flex;
          justify-content: space-between;
          align-items: flex-start;
          margin-bottom: 1rem;

          .section-heading {
            margin: 0;
            font-size: 1.1rem;
            color: #f1f5f9;
            font-weight: 600;
          }

          .section-subheading {
            margin: 0.2rem 0 0 0;
            font-size: 0.8rem;
            color: #64748b;
          }
        }

        .chat-search-row {
          display: flex;
          gap: 0.5rem;
          margin-bottom: 1rem;

          .search-field {
            flex: 1;
            padding: 0.55rem 0.85rem;
            font-size: 0.88rem;
          }
        }

        .chats-loading {
          text-align: center;
          padding: 2.5rem;
          color: #94a3b8;
          display: flex;
          flex-direction: column;
          align-items: center;
          gap: 0.75rem;
        }

        .empty-chats {
          text-align: center;
          padding: 2.5rem;
          background: #0f131a;
          border: 1px dashed #283347;
          border-radius: 8px;
          color: #64748b;
          font-size: 0.9rem;
        }

        .chats-list-grid {
          display: flex;
          flex-direction: column;
          gap: 0.5rem;
          max-height: 380px;
          overflow-y: auto;
          padding-right: 0.25rem;

          .chat-card-item {
            display: flex;
            justify-content: space-between;
            align-items: center;
            padding: 0.85rem 1rem;
            background: #11141c;
            border: 1px solid #242c3d;
            border-radius: 8px;
            transition: background 0.15s;

            &:hover {
              background: #19202c;
            }

            .chat-main-info {
              display: flex;
              flex-direction: column;
              gap: 0.2rem;

              .chat-card-title {
                font-weight: 500;
                font-size: 0.92rem;
                color: #f1f5f9;
              }

              .chat-card-type {
                font-size: 0.72rem;
                color: #64748b;
                text-transform: uppercase;
              }
            }

            .added-pill {
              font-size: 0.78rem;
              color: #4ade80;
              background: rgba(34, 197, 94, 0.15);
              padding: 0.25rem 0.55rem;
              border-radius: 4px;
              font-weight: 500;
            }
          }
        }
      }
    }

    .alert-box {
      display: flex;
      align-items: flex-start;
      gap: 0.75rem;
      padding: 1rem;
      border-radius: 8px;
      margin-bottom: 1.5rem;

      &.error {
        background: rgba(239, 68, 68, 0.12);
        border: 1px solid rgba(239, 68, 68, 0.4);
        color: #fca5a5;
        font-size: 0.88rem;

        .alert-icon { font-size: 1.15rem; }
        .alert-content { display: flex; flex-direction: column; gap: 0.15rem; }
      }
    }

    .loading-panel {
      text-align: center;
      padding: 3rem;
      color: #94a3b8;
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 1rem;
    }

    .footer-navigation {
      text-align: center;

      .ghost-link {
        color: #64748b;
        text-decoration: none;
        font-size: 0.88rem;
        transition: color 0.15s;

        &:hover {
          color: #38bdf8;
        }
      }
    }
  `]
})
export class TelegramConnectComponent implements OnInit {
  private readonly telegramService = inject(TelegramService);
  private readonly courseService = inject(CourseService);
  private readonly router = inject(Router);

  readonly connection = signal<TelegramConnectionDto | null>(null);
  readonly checkingInitialStatus = signal(true);
  readonly loading = signal(false);
  readonly loadingChats = signal(false);
  readonly addingChatId = signal<number | null>(null);
  readonly errorMessage = signal<string | null>(null);
  readonly chats = signal<TelegramChatDto[]>([]);

  phoneNumber = '';
  authCode = '';
  authPassword = '';
  chatSearchQuery = '';

  currentStep(): number {
    const status = this.connection()?.status;
    if (status === 'READY') return 4;
    if (status === 'WAITING_PASSWORD') return 3;
    if (status === 'WAITING_CODE') return 2;
    return 1;
  }

  ngOnInit(): void {
    this.refreshConnection();
  }

  refreshConnection(): void {
    this.checkingInitialStatus.set(true);
    this.errorMessage.set(null);
    this.telegramService.getConnection().subscribe({
      next: (conn) => {
        this.checkingInitialStatus.set(false);
        this.connection.set(conn);
        if (conn.status === 'READY') {
          this.loadChats();
        }
      },
      error: () => {
        this.checkingInitialStatus.set(false);
        this.errorMessage.set('Não foi possível verificar status da conexão com a TDLib.');
      }
    });
  }

  startAuth(): void {
    if (!this.phoneNumber.trim()) return;
    this.loading.set(true);
    this.errorMessage.set(null);

    this.telegramService.startConnection(this.phoneNumber.trim()).subscribe({
      next: (conn) => {
        this.loading.set(false);
        this.connection.set(conn);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(err.error?.detail || err.error?.message || 'Erro ao enviar número de telefone.');
      }
    });
  }

  submitCode(): void {
    if (!this.authCode.trim()) return;
    this.loading.set(true);
    this.errorMessage.set(null);

    this.telegramService.submitCode(this.authCode.trim()).subscribe({
      next: (conn) => {
        this.loading.set(false);
        this.connection.set(conn);
        if (conn.status === 'READY') {
          this.loadChats();
        }
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(err.error?.detail || err.error?.message || 'Código de verificação incorreto ou expirado.');
      }
    });
  }

  submitPassword(): void {
    if (!this.authPassword.trim()) return;
    this.loading.set(true);
    this.errorMessage.set(null);

    this.telegramService.submitPassword(this.authPassword.trim()).subscribe({
      next: (conn) => {
        this.loading.set(false);
        this.connection.set(conn);
        if (conn.status === 'READY') {
          this.loadChats();
        }
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(err.error?.detail || err.error?.message || 'Senha 2FA incorreta.');
      }
    });
  }

  resetToPhoneStep(): void {
    this.authCode = '';
    this.authPassword = '';
    this.errorMessage.set(null);
    this.connection.set({ status: 'WAITING_PHONE' });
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
        this.errorMessage.set('Erro ao carregar lista de canais do Telegram.');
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
      },
      error: (err) => {
        this.addingChatId.set(null);
        this.errorMessage.set(err.error?.detail || err.error?.message || 'Erro ao adicionar curso.');
      }
    });
  }
}
