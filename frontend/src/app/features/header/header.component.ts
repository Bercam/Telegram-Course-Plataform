import { Component, EventEmitter, Output, inject, signal, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { TelegramService } from '../../core/services/telegram.service';
import { TelegramConnectionDto } from '../../core/models/telegram.model';

@Component({
  selector: 'app-header',
  standalone: true,
  imports: [CommonModule, RouterModule],
  template: `
    <header class="app-header">
      <a class="brand" routerLink="/courses" aria-label="Telegram Courses - Página inicial">
        <div class="logo-icon">▶</div>
        <span class="brand-title">Telegram <strong>Courses</strong></span>
      </a>

      <div class="header-actions">
        <div class="status-indicator" [class]="statusClass()" routerLink="/connect" title="Clique para abrir status de conexão">
          <span class="status-dot"></span>
          <span class="status-label">{{ statusLabel() }}</span>
        </div>

        <a routerLink="/connect" class="btn btn-secondary btn-sm">
          <span class="icon">✈</span> {{ connection()?.status === 'READY' ? 'Gerenciar Telegram' : 'Conectar Telegram' }}
        </a>
      </div>
    </header>
  `,
  styles: [`
    .app-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 0.75rem 1.5rem;
      background: #11141c;
      border-bottom: 1px solid #1f2430;
      color: #e2e8f0;
      position: sticky;
      top: 0;
      z-index: 50;
    }

    .brand {
      display: flex;
      align-items: center;
      gap: 0.6rem;
      cursor: pointer;
      text-decoration: none;
      color: inherit;
    }

    .logo-icon {
      width: 32px;
      height: 32px;
      background: linear-gradient(135deg, #0088cc, #00c6ff);
      border-radius: 8px;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 0.9rem;
      color: white;
    }

    .brand-title {
      font-size: 1.15rem;
      font-weight: 500;
      letter-spacing: -0.02em;

      strong {
        color: #38bdf8;
      }
    }

    .header-actions {
      display: flex;
      align-items: center;
      gap: 1rem;
    }

    .status-indicator {
      display: flex;
      align-items: center;
      gap: 0.4rem;
      font-size: 0.8rem;
      padding: 0.25rem 0.6rem;
      border-radius: 9999px;
      background: rgba(255, 255, 255, 0.05);

      .status-dot {
        width: 8px;
        height: 8px;
        border-radius: 50%;
      }

      &.ready {
        color: #4ade80;
        .status-dot { background: #22c55e; box-shadow: 0 0 8px #22c55e; }
      }
      &.waiting {
        color: #facc15;
        .status-dot { background: #eab308; }
      }
      &.not-auth {
        color: #94a3b8;
        .status-dot { background: #64748b; }
      }
      &.error {
        color: #f87171;
        .status-dot { background: #ef4444; }
      }
    }

    .btn {
      display: inline-flex;
      align-items: center;
      gap: 0.4rem;
      padding: 0.45rem 0.9rem;
      border-radius: 6px;
      font-size: 0.85rem;
      font-weight: 500;
      border: 1px solid transparent;
      cursor: pointer;
      transition: all 0.15s ease;

      &.btn-secondary {
        background: #1e2433;
        border-color: #2e384d;
        color: #f1f5f9;

        &:hover {
          background: #283247;
          border-color: #38bdf8;
        }
      }
    }
  `]
})
export class HeaderComponent implements OnInit {
  @Output() openTelegramModal = new EventEmitter<void>();

  private readonly telegramService = inject(TelegramService);
  readonly connection = signal<TelegramConnectionDto | null>(null);

  ngOnInit(): void {
    this.refreshConnection();
  }

  refreshConnection(): void {
    this.telegramService.getConnection().subscribe({
      next: (conn) => this.connection.set(conn),
      error: () => this.connection.set(null)
    });
  }

  statusLabel(): string {
    const status = this.connection()?.status;
    switch (status) {
      case 'READY': return 'Conectado';
      case 'WAITING_CODE': return 'Aguardando Código';
      case 'WAITING_PASSWORD': return 'Aguardando 2FA';
      case 'WAITING_PHONE': return 'Aguardando Telefone';
      case 'NOT_AUTHENTICATED': return 'Desconectado';
      case 'ERROR': return 'Erro Conexão';
      default: return 'Verificando...';
    }
  }

  statusClass(): string {
    const status = this.connection()?.status;
    if (status === 'READY') return 'ready';
    if (status?.startsWith('WAITING')) return 'waiting';
    if (status === 'ERROR') return 'error';
    return 'not-auth';
  }
}
