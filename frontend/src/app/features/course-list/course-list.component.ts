import { Component, OnInit, OnDestroy, inject, signal, computed, viewChild, ElementRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, Router } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { Subscription, interval } from 'rxjs';
import { CourseService } from '../../core/services/course.service';
import { CourseDto, CourseExportDto } from '../../core/models/course.model';
import { TelegramService } from '../../core/services/telegram.service';

@Component({
  selector: 'app-course-list',
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule],
  template: `
    <div class="course-list-page" (click)="closeCourseMenu()">
      <!-- Telegram Connection Onboarding Banner -->
      <div *ngIf="!isTelegramConnected()" class="telegram-onboarding-banner">
        <div class="banner-content">
          <div class="banner-icon">✈</div>
          <div class="banner-text">
            <h3>Conecte sua conta do Telegram</h3>
            <p>Faça login na sua conta para importar seus canais e grupos de cursos, gerenciar aulas e sincronizar mídias.</p>
          </div>
        </div>
        <a routerLink="/connect" class="btn btn-primary banner-btn">Conectar Telegram Agora →</a>
      </div>

      <!-- Continue Watching Netflix-Style Carousel -->
      <section *ngIf="continueCourses().length > 0" class="netflix-section">
        <div class="netflix-header">
          <h2 class="netflix-title">Continuar assistindo</h2>
          <div class="netflix-nav-arrows" *ngIf="continueCourses().length > 1">
            <button class="arrow-btn" (click)="scrollCarousel(-1)">‹</button>
            <button class="arrow-btn" (click)="scrollCarousel(1)">›</button>
          </div>
        </div>

        <div class="netflix-carousel-container" #carouselTrack>
          <div *ngFor="let c of continueCourses()" class="netflix-card" (click)="resumeLesson(c)">
            <div class="netflix-card-cover">
              <img *ngIf="c.coverUrl" [src]="c.coverUrl" class="cover-img" alt="Capa do Curso" />
              <div *ngIf="!c.coverUrl" class="cover-fallback">
                <span class="cover-icon">📺</span>
              </div>
              <div class="play-overlay">
                <span class="play-icon">▶</span>
              </div>
              <div class="netflix-progress-bar">
                <div class="netflix-progress-fill" [style.width.%]="c.progressPercentage"></div>
              </div>
            </div>
            <div class="netflix-card-info">
              <h4 class="card-title">{{ c.continueLesson?.title || c.title }}</h4>
              <p class="card-subtitle">{{ c.title }}</p>
            </div>
          </div>
        </div>
      </section>

      <!-- Section Title & Controls -->
      <div class="section-header">
        <div>
          <h1 class="section-title">Meus Cursos</h1>
          <p class="section-subtitle">Grupos e canais importados do Telegram</p>
        </div>
        <div class="header-actions">
          <input type="text"
                 [ngModel]="searchCourseQuery()"
                 (ngModelChange)="searchCourseQuery.set($event)"
                 placeholder="Buscar nos meus cursos..."
                 class="search-input" />
          <button class="btn btn-secondary" (click)="loadCourses()">
            ↻ Atualizar
          </button>
        </div>
      </div>

      <!-- Loading State -->
      <div *ngIf="loading()" class="state-card">
        <div class="spinner"></div>
        <p>Carregando biblioteca de cursos...</p>
      </div>

      <!-- Empty State -->
      <div *ngIf="!loading() && filteredCourses().length === 0" class="state-card empty">
        <div class="empty-icon">📺</div>
        <h3 *ngIf="courses().length === 0">Nenhum curso na sua biblioteca</h3>
        <p *ngIf="courses().length === 0">Conecte sua conta do Telegram para adicionar seus canais e grupos de estudo.</p>
        <a *ngIf="courses().length === 0" routerLink="/connect" class="btn btn-primary" style="margin-top: 1rem; display: inline-flex; align-items: center; gap: 0.5rem;">
          ✈ Conectar Telegram & Importar
        </a>
        <h3 *ngIf="courses().length > 0">Nenhum curso encontrado para "{{ searchCourseQuery() }}"</h3>
      </div>

      <!-- Courses Grid -->
      <div *ngIf="!loading() && filteredCourses().length > 0" class="courses-grid">
        <div *ngFor="let course of filteredCourses()" class="course-card">
          <div class="card-cover">
            <button class="course-menu-trigger" type="button" aria-label="Opções do curso" aria-haspopup="menu"
                    (click)="$event.stopPropagation(); toggleCourseMenu(course.id)">⋮</button>
            <div *ngIf="openMenuCourseId() === course.id" class="course-menu" role="menu" (click)="$event.stopPropagation()">
              <button type="button" role="menuitem" (click)="syncCourse(course)">↻ Sincronizar</button>
              <button type="button" role="menuitem" (click)="openExportDialog(course)">⬇ Baixar curso</button>
              <button type="button" role="menuitem" class="danger" (click)="deleteCourse(course)">Remover</button>
            </div>
            <img *ngIf="course.coverUrl" [src]="course.coverUrl" class="card-cover-image" alt="Foto do Grupo" />
            <div *ngIf="!course.coverUrl" class="cover-placeholder">
              <span class="cover-icon">🎓</span>
            </div>
            <div class="sync-badge" [class]="course.syncStatus.toLowerCase()">
              {{ course.syncStatus }}
            </div>
            <!-- Barra de Progresso Azul estilo YouTube em cima da borda inferior da capa -->
            <div class="card-cover-progress" *ngIf="course.progressPercentage > 0">
              <div class="cover-progress-fill" [style.width.%]="course.progressPercentage"></div>
            </div>
          </div>

          <div class="card-body">
            <h3 class="course-title">{{ course.title }}</h3>
            <p class="course-desc">{{ course.description || 'Sem descrição informada' }}</p>

            <div class="progress-container">
              <div class="progress-bar">
                <div class="progress-fill" [style.width.%]="course.progressPercentage"></div>
              </div>
              <div class="progress-info">
                <span>{{ course.completedLessons }} de {{ course.lessonCount }} aulas</span>
                <span class="percentage">{{ course.progressPercentage }}%</span>
              </div>
            </div>

            <div class="card-footer">
              <!-- Bloqueia entrada caso o sync não esteja concluído -->
              <button class="btn btn-primary btn-sm"
                      [disabled]="course.syncStatus !== 'COMPLETED'"
                      [title]="course.syncStatus !== 'COMPLETED' ? 'Aguarde a conclusão do sync para acessar as aulas' : 'Acessar curso'"
                      (click)="openCourse(course)">
                <span *ngIf="course.syncStatus === 'COMPLETED'">▶ Acessar</span>
                <span *ngIf="course.syncStatus === 'SYNCING'">⏳ Sincronizando...</span>
                <span *ngIf="course.syncStatus !== 'COMPLETED' && course.syncStatus !== 'SYNCING'">Aguardando Sync</span>
              </button>

            </div>
          </div>
        </div>
      <div *ngIf="archiveCourse() as selectedCourse" class="archive-modal-backdrop" (click)="closeExportDialog()">
        <section class="archive-modal" role="dialog" aria-modal="true" aria-labelledby="archive-modal-title"
                 (click)="$event.stopPropagation()">
          <button class="archive-modal-close" type="button" aria-label="Fechar" (click)="closeExportDialog()">×</button>
          <h2 id="archive-modal-title">Baixar {{ selectedCourse.title }}</h2>
          <p class="archive-modal-intro">Escolha como organizar as {{ selectedCourse.lessonCount }} aulas no arquivo ZIP.</p>

          <label class="archive-option" [class.selected]="archiveStructure() === 'NUMBERED'">
            <input type="radio" name="archive-structure" value="NUMBERED"
                   [checked]="archiveStructure() === 'NUMBERED'" (change)="archiveStructure.set('NUMBERED')" />
            <span><strong>Numeradas por título</strong><small>001 - Título.mp4, 002 - Título.mp4...</small></span>
          </label>
          <label class="archive-option" [class.selected]="archiveStructure() === 'TOPIC_FOLDERS'">
            <input type="radio" name="archive-structure" value="TOPIC_FOLDERS"
                   [checked]="archiveStructure() === 'TOPIC_FOLDERS'" (change)="archiveStructure.set('TOPIC_FOLDERS')" />
            <span><strong>Pastas por tópicos</strong><small>Módulo / Tópico / 001 - Título.mp4</small></span>
          </label>

          <div *ngIf="archiveStarting()" class="archive-status">Preparando exportação...</div>
          <div *ngIf="archiveExport() as job" class="archive-status">
            <p *ngIf="job.status === 'RUNNING'">Preparando aula {{ job.completedLessons }} de {{ job.totalLessons }}...</p>
            <div *ngIf="job.status === 'RUNNING'" class="archive-progress"><span [style.width.%]="archiveProgressPercent()"></span></div>
            <p *ngIf="job.status === 'COMPLETED'" class="archive-success">ZIP pronto. O download deve começar automaticamente.</p>
            <p *ngIf="job.status === 'FAILED'" class="archive-error">{{ job.errorMessage || 'Não foi possível gerar o arquivo ZIP.' }}</p>
          </div>
          <p *ngIf="archiveError()" class="archive-error">{{ archiveError() }}</p>

          <div class="archive-modal-actions">
            <button class="btn btn-ghost" type="button" (click)="closeExportDialog()">Fechar</button>
            <button *ngIf="!archiveExport() || archiveExport()?.status === 'FAILED'" class="btn btn-primary"
                    type="button" [disabled]="archiveStarting()" (click)="startCourseExport(selectedCourse)">
              {{ archiveExport()?.status === 'FAILED' ? 'Tentar novamente' : 'Gerar ZIP' }}
            </button>
            <button *ngIf="archiveExport()?.status === 'COMPLETED'" class="btn btn-primary"
                    type="button" (click)="downloadArchive(archiveExport()!)">Baixar ZIP</button>
          </div>
        </section>
      </div>
      </div>
    </div>
  `,
  styles: [`
    .course-list-page {
      max-width: 1200px;
      margin: 0 auto;
      padding: 2rem 1.5rem;
    }

    .telegram-onboarding-banner {
      background: linear-gradient(135deg, rgba(14, 116, 144, 0.25) 0%, rgba(2, 132, 199, 0.15) 100%);
      border: 1px solid #0284c7;
      border-radius: 12px;
      padding: 1.25rem 1.75rem;
      margin-bottom: 2rem;
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 1.5rem;
      flex-wrap: wrap;

      .banner-content {
        display: flex;
        align-items: center;
        gap: 1.25rem;

        .banner-icon {
          font-size: 2.2rem;
          background: rgba(2, 132, 199, 0.2);
          width: 52px;
          height: 52px;
          border-radius: 50%;
          display: flex;
          align-items: center;
          justify-content: center;
          flex-shrink: 0;
        }

        .banner-text {
          h3 {
            margin: 0 0 0.25rem 0;
            color: #f8fafc;
            font-size: 1.15rem;
            font-weight: 700;
          }
          p {
            margin: 0;
            color: #94a3b8;
            font-size: 0.85rem;
          }
        }
      }

      .banner-btn {
        white-space: nowrap;
        font-weight: 600;
        padding: 0.7rem 1.4rem;
        box-shadow: 0 4px 14px rgba(2, 132, 199, 0.4);
      }
    }

    .netflix-section {
      margin-bottom: 2.5rem;

      .netflix-header {
        display: flex;
        justify-content: space-between;
        align-items: center;
        margin-bottom: 1rem;

        .netflix-title {
          font-size: 1.4rem;
          font-weight: 700;
          color: #f1f5f9;
          margin: 0;
        }

        .netflix-nav-arrows {
          display: flex;
          gap: 0.5rem;

          .arrow-btn {
            background: rgba(30, 41, 59, 0.8);
            border: 1px solid #334155;
            color: #f1f5f9;
            font-size: 1.3rem;
            width: 32px;
            height: 32px;
            border-radius: 50%;
            display: flex;
            align-items: center;
            justify-content: center;
            cursor: pointer;
            transition: all 0.15s;

            &:hover {
              background: #0284c7;
              border-color: #38bdf8;
            }
          }
        }
      }

      .netflix-carousel-container {
        display: flex;
        gap: 1.25rem;
        overflow-x: auto;
        scroll-behavior: smooth;
        padding-bottom: 0.75rem;
        scrollbar-width: thin;
        scrollbar-color: #334155 transparent;

        &::-webkit-scrollbar {
          height: 6px;
        }
        &::-webkit-scrollbar-thumb {
          background: #334155;
          border-radius: 3px;
        }
      }

      .netflix-card {
        flex: 0 0 260px;
        background: #161b26;
        border: 1px solid #242c3d;
        border-radius: 8px;
        overflow: hidden;
        cursor: pointer;
        transition: transform 0.2s, border-color 0.2s;

        &:hover {
          transform: scale(1.03);
          border-color: #38bdf8;

          .play-overlay {
            opacity: 1;
          }
        }

        .netflix-card-cover {
          height: 140px;
          background: #0a0e17;
          position: relative;
          display: flex;
          align-items: center;
          justify-content: center;

          .cover-img {
            width: 100%;
            height: 100%;
            object-fit: cover;
          }

          .cover-fallback {
            font-size: 2.5rem;
            opacity: 0.5;
          }

          .play-overlay {
            position: absolute;
            inset: 0;
            background: rgba(0, 0, 0, 0.45);
            display: flex;
            align-items: center;
            justify-content: center;
            opacity: 0;
            transition: opacity 0.2s;

            .play-icon {
              width: 44px;
              height: 44px;
              background: #0284c7;
              border-radius: 50%;
              display: flex;
              align-items: center;
              justify-content: center;
              color: white;
              font-size: 1.1rem;
              padding-left: 3px;
              box-shadow: 0 4px 12px rgba(2, 132, 199, 0.5);
            }
          }

          .netflix-progress-bar {
            position: absolute;
            bottom: 0;
            left: 0;
            right: 0;
            height: 4px;
            background: rgba(0, 0, 0, 0.7);

            .netflix-progress-fill {
              height: 100%;
              background: #ef4444; /* Vermelho Netflix/YouTube autêntico */
              box-shadow: 0 0 6px rgba(239, 68, 68, 0.8);
            }
          }
        }

        .netflix-card-info {
          padding: 0.85rem 1rem;

          .card-title {
            margin: 0 0 0.25rem 0;
            font-size: 0.9rem;
            font-weight: 600;
            color: #f8fafc;
            white-space: nowrap;
            overflow: hidden;
            text-overflow: ellipsis;
          }

          .card-subtitle {
            margin: 0;
            font-size: 0.75rem;
            color: #94a3b8;
            white-space: nowrap;
            overflow: hidden;
            text-overflow: ellipsis;
          }
        }
      }
    }

    .section-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-end;
      margin-bottom: 1.5rem;
      flex-wrap: wrap;
      gap: 1rem;

      .header-actions {
        display: flex;
        align-items: center;
        gap: 0.75rem;

        .search-input {
          background: #0f131a;
          border: 1px solid #2e384d;
          border-radius: 6px;
          padding: 0.5rem 0.8rem;
          color: #f8fafc;
          font-size: 0.85rem;
          min-width: 240px;
          &:focus { outline: none; border-color: #38bdf8; }
        }
      }

      .section-title {
        font-size: 1.6rem;
        font-weight: 700;
        color: #f1f5f9;
        margin: 0;
      }

      .section-subtitle {
        color: #64748b;
        margin: 0.25rem 0 0 0;
        font-size: 0.9rem;
      }
    }

    .courses-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
      gap: 1.5rem;
    }

    .course-card {
      background: #161b26;
      border: 1px solid #242c3d;
      border-radius: 10px;
      overflow: hidden;
      display: flex;
      flex-direction: column;
      transition: transform 0.2s, border-color 0.2s;

      &:hover {
        transform: translateY(-3px);
        border-color: #38bdf8;
      }
    }

    .card-cover {
      height: 140px;
      background: #0f131a;
      position: relative;
      display: flex;
      align-items: center;
      justify-content: center;

      .card-cover-image {
        width: 100%;
        height: 100%;
        object-fit: cover;
      }

      .cover-placeholder {
        font-size: 2.5rem;
        opacity: 0.5;
      }

      .card-cover-progress {
        position: absolute;
        bottom: 0;
        left: 0;
        right: 0;
        height: 4px;
        background: rgba(15, 23, 42, 0.8);
        .cover-progress-fill {
          height: 100%;
          background: #38bdf8;
          box-shadow: 0 0 6px rgba(56, 189, 248, 0.7);
        }
      }

      .sync-badge {
        position: absolute;
        top: 0.75rem;
        right: 0.75rem;
        font-size: 0.7rem;
        font-weight: 600;
        padding: 0.2rem 0.5rem;
        border-radius: 4px;
        text-transform: uppercase;

        &.completed { background: rgba(34, 197, 94, 0.2); color: #4ade80; }
        &.syncing { background: rgba(56, 189, 248, 0.2); color: #38bdf8; }
        &.pending { background: rgba(234, 179, 8, 0.2); color: #facc15; }
        &.failed { background: rgba(239, 68, 68, 0.2); color: #f87171; }
      }
    }

    .card-body {
      padding: 1.25rem;
      display: flex;
      flex-direction: column;
      flex: 1;

      .course-title {
        font-size: 1.1rem;
        font-weight: 600;
        color: #f8fafc;
        margin: 0 0 0.5rem 0;
      }

      .course-desc {
        font-size: 0.85rem;
        color: #94a3b8;
        margin: 0 0 1rem 0;
        display: -webkit-box;
        -webkit-line-clamp: 2;
        -webkit-box-orient: vertical;
        overflow: hidden;
        height: 2.6rem;
      }
    }

    .progress-container {
      margin-top: auto;
      margin-bottom: 1.25rem;

      .progress-bar {
        height: 6px;
        background: #242c3d;
        border-radius: 3px;
        overflow: hidden;

        .progress-fill {
          height: 100%;
          background: #38bdf8;
          border-radius: 3px;
        }
      }

      .progress-info {
        display: flex;
        justify-content: space-between;
        font-size: 0.75rem;
        color: #64748b;
        margin-top: 0.4rem;

        .percentage {
          font-weight: 600;
          color: #94a3b8;
        }
      }
    }

    .card-footer {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding-top: 0.75rem;
      border-top: 1px solid #1f2635;

      .card-options {
        display: flex;
        gap: 0.4rem;
      }
    }

    .course-menu-trigger {
      position: absolute;
      z-index: 3;
      top: 0.65rem;
      left: 0.7rem;
      width: 34px;
      height: 34px;
      border: 1px solid rgba(148, 163, 184, 0.35);
      border-radius: 50%;
      background: rgba(10, 14, 22, 0.82);
      color: #f8fafc;
      font-size: 1.35rem;
      line-height: 1;
      cursor: pointer;
      &:hover, &:focus-visible { background: #1e293b; border-color: #38bdf8; outline: none; }
    }

    .course-menu {
      position: absolute;
      z-index: 5;
      top: 3.2rem;
      left: 0.7rem;
      width: 190px;
      padding: 0.35rem;
      border: 1px solid #334155;
      border-radius: 8px;
      background: #111827;
      box-shadow: 0 12px 28px rgba(0, 0, 0, 0.5);
      button { display: block; width: 100%; padding: 0.65rem 0.7rem; border: 0; border-radius: 5px; background: transparent; color: #e2e8f0; text-align: left; cursor: pointer; }
      button:hover, button:focus-visible { outline: none; background: #1e293b; }
      .danger { color: #f87171; }
    }

    .archive-modal-backdrop {
      position: fixed; inset: 0; z-index: 1000; display: flex; align-items: center; justify-content: center;
      padding: 1rem; background: rgba(2, 6, 23, 0.78); backdrop-filter: blur(3px);
    }
    .archive-modal {
      position: relative; width: min(100%, 520px); padding: 1.6rem; border: 1px solid #334155;
      border-radius: 12px; background: #111722; color: #e2e8f0; box-shadow: 0 24px 70px rgba(0,0,0,.55);
      h2 { margin: 0 2rem 0.35rem 0; color: #f8fafc; font-size: 1.25rem; }
    }
    .archive-modal-close { position: absolute; top: .7rem; right: .8rem; border: 0; background: transparent; color: #94a3b8; font-size: 1.6rem; cursor: pointer; }
    .archive-modal-intro { margin: 0 0 1.1rem; color: #94a3b8; font-size: .88rem; }
    .archive-option { display: flex; align-items: center; gap: .75rem; margin: .65rem 0; padding: .85rem; border: 1px solid #334155; border-radius: 8px; cursor: pointer; }
    .archive-option.selected { border-color: #38bdf8; background: rgba(14, 116, 144, .12); }
    .archive-option input { accent-color: #0284c7; }
    .archive-option span { display: flex; flex-direction: column; gap: .2rem; }
    .archive-option small { color: #94a3b8; }
    .archive-status { margin-top: 1rem; color: #cbd5e1; font-size: .9rem; p { margin: .5rem 0; } }
    .archive-progress { height: 8px; overflow: hidden; border-radius: 8px; background: #263244; span { display: block; height: 100%; background: #0ea5e9; transition: width .2s ease; } }
    .archive-success { color: #4ade80; }
    .archive-error { color: #f87171; font-size: .88rem; }
    .archive-modal-actions { display: flex; justify-content: flex-end; gap: .6rem; margin-top: 1.2rem; }
    .state-card {
      text-align: center;
      padding: 4rem 2rem;
      background: #161b26;
      border: 1px solid #242c3d;
      border-radius: 10px;
      color: #94a3b8;

      &.empty {
        .empty-icon { font-size: 3rem; margin-bottom: 1rem; }
        h3 { color: #f1f5f9; margin-bottom: 0.5rem; }
      }
    }

    .btn-outline {
      background: transparent;
      border: 1px solid #2e384d;
      color: #94a3b8;
      &:hover { border-color: #38bdf8; color: #f8fafc; }
    }
    .text-danger {
      color: #f87171 !important;
    }
  `]
})
export class CourseListComponent implements OnInit, OnDestroy {
  private readonly courseService = inject(CourseService);
  private readonly telegramService = inject(TelegramService);
  private readonly router = inject(Router);

  readonly carouselTrack = viewChild<ElementRef<HTMLDivElement>>('carouselTrack');

  readonly courses = signal<CourseDto[]>([]);
  readonly loading = signal(true);
  readonly currentCarouselIndex = signal(0);
  readonly searchCourseQuery = signal('');
  readonly isTelegramConnected = signal(true);
  readonly openMenuCourseId = signal<number | null>(null);
  readonly archiveCourse = signal<CourseDto | null>(null);
  readonly archiveStructure = signal<'NUMBERED' | 'TOPIC_FOLDERS'>('NUMBERED');
  readonly archiveExport = signal<CourseExportDto | null>(null);
  readonly archiveStarting = signal(false);
  readonly archiveError = signal('');
  private archivePollSub?: Subscription;
  private archiveDownloadTriggered = false;

  private pollSub?: Subscription;

  readonly continueCourses = computed(() => {
    return this.courses().filter(c => c.continueLesson != null && c.completedLessons < c.lessonCount);
  });

  readonly activeContinueCourse = computed(() => {
    const list = this.continueCourses();
    const idx = this.currentCarouselIndex();
    if (list.length === 0) return null;
    return list[Math.min(idx, list.length - 1)];
  });

  readonly filteredCourses = computed(() => {
    const list = this.courses();
    const q = this.searchCourseQuery().trim().toLowerCase();
    if (!q) return list;
    return list.filter(c =>
      c.title.toLowerCase().includes(q) ||
      (c.description && c.description.toLowerCase().includes(q))
    );
  });

  ngOnInit(): void {
    this.loadCourses(true);
    this.checkTelegramConnection();

    // Polling inteligente e performático: atualiza a cada 4 segundos APENAS se houver curso em SYNCING ou PENDING
    this.pollSub = interval(4000).subscribe(() => {
      const hasPendingSync = this.courses().some(c => c.syncStatus === 'SYNCING' || c.syncStatus === 'PENDING');
      if (hasPendingSync) {
        this.loadCourses(false);
      }
    });
  }

  checkTelegramConnection(): void {
    this.telegramService.getConnection().subscribe({
      next: (conn) => {
        this.isTelegramConnected.set(conn.status === 'READY');
      },
      error: () => {
        this.isTelegramConnected.set(false);
      }
    });
  }

  ngOnDestroy(): void {
    this.pollSub?.unsubscribe();
    this.archivePollSub?.unsubscribe();
  }

  loadCourses(showSpinner = true): void {
    if (showSpinner) {
      this.loading.set(true);
    }
    this.courseService.listCourses().subscribe({
      next: (res) => {
        this.courses.set(res.items);
        if (showSpinner) {
          this.loading.set(false);
        }
      },
      error: () => {
        if (showSpinner) {
          this.loading.set(false);
        }
      }
    });
  }

  scrollCarousel(direction: number): void {
    const el = this.carouselTrack()?.nativeElement;
    if (el) {
      el.scrollBy({ left: direction * 320, behavior: 'smooth' });
    }
  }

  prevContinue(): void {
    if (this.currentCarouselIndex() > 0) {
      this.currentCarouselIndex.update(i => i - 1);
    }
  }

  nextContinue(): void {
    if (this.currentCarouselIndex() < this.continueCourses().length - 1) {
      this.currentCarouselIndex.update(i => i + 1);
    }
  }

  resumeLesson(course: CourseDto): void {
    if (course.continueLesson) {
      this.router.navigate(['/courses', course.id, 'lessons', course.continueLesson.id]);
    } else {
      this.openCourse(course);
    }
  }

  openCourse(course: CourseDto): void {
    this.router.navigate(['/courses', course.id]);
  }

  toggleCourseMenu(courseId: number): void {
    this.openMenuCourseId.update(current => current === courseId ? null : courseId);
  }

  closeCourseMenu(): void {
    this.openMenuCourseId.set(null);
  }

  openExportDialog(course: CourseDto): void {
    this.closeCourseMenu();
    this.archiveCourse.set(course);
    this.archiveStructure.set('NUMBERED');
    this.archiveExport.set(null);
    this.archiveError.set('');
    this.archiveStarting.set(false);
    this.archiveDownloadTriggered = false;
  }

  closeExportDialog(): void {
    this.archiveCourse.set(null);
  }

  startCourseExport(course: CourseDto): void {
    this.archiveStarting.set(true);
    this.archiveError.set('');
    this.archiveExport.set(null);
    this.archiveDownloadTriggered = false;
    this.courseService.startCourseExport(course.id, this.archiveStructure()).subscribe({
      next: job => {
        this.archiveStarting.set(false);
        this.archiveExport.set(job);
        this.watchCourseExport(job.jobId);
      },
      error: err => {
        this.archiveStarting.set(false);
        this.archiveError.set(err?.error?.detail || err?.error?.message || 'Não foi possível iniciar a exportação.');
      }
    });
  }

  private watchCourseExport(jobId: string): void {
    this.archivePollSub?.unsubscribe();
    this.archivePollSub = interval(1500).subscribe(() => {
      this.courseService.getCourseExport(jobId).subscribe({
        next: job => {
          this.archiveExport.set(job);
          if (job.status === 'COMPLETED') {
            this.archivePollSub?.unsubscribe();
            if (!this.archiveDownloadTriggered) {
              this.archiveDownloadTriggered = true;
              this.downloadArchive(job);
            }
          } else if (job.status === 'FAILED') {
            this.archivePollSub?.unsubscribe();
          }
        },
        error: err => {
          this.archivePollSub?.unsubscribe();
          this.archiveError.set(err?.error?.detail || 'Não foi possível acompanhar a exportação.');
        }
      });
    });
  }

  archiveProgressPercent(): number {
    const job = this.archiveExport();
    if (!job || job.totalLessons <= 0) return 0;
    return Math.min(100, Math.round(job.completedLessons / job.totalLessons * 100));
  }

  downloadArchive(job: CourseExportDto): void {
    if (!job.downloadUrl) return;
    const link = document.createElement('a');
    link.href = this.courseService.getCourseExportDownloadUrl(job.jobId);
    link.download = '';
    document.body.appendChild(link);
    link.click();
    link.remove();
  }
  syncCourse(course: CourseDto): void {
    this.closeCourseMenu();
    this.courseService.triggerSync(course.id).subscribe({
      next: () => this.loadCourses()
    });
  }

  deleteCourse(course: CourseDto): void {
    this.closeCourseMenu();
    if (confirm(`Deseja remover o curso "${course.title}" da sua biblioteca local? (O conteúdo no Telegram permanece intacto)`)) {
      this.courseService.deleteCourse(course.id).subscribe({
        next: () => this.loadCourses()
      });
    }
  }
}
