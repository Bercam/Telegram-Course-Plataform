import { Component, OnInit, OnDestroy, inject, signal, viewChild, ElementRef, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { CourseService } from '../../core/services/course.service';
import { LessonService } from '../../core/services/lesson.service';
import { CourseDto } from '../../core/models/course.model';
import { LessonDto, LessonDetailDto } from '../../core/models/lesson.model';
import { Subscription, interval } from 'rxjs';

@Component({
  selector: 'app-course-player',
  standalone: true,
  imports: [CommonModule, RouterModule],
  template: `
    <div class="player-layout">
      <!-- Main Content (Player & Details) -->
      <main class="player-main">
        <div class="top-nav">
          <button class="btn btn-ghost btn-sm" routerLink="/courses">
            ← Voltar para Cursos
          </button>
          <span class="course-name">{{ course()?.title }}</span>
        </div>

        <div class="video-container">
          <!-- Video element if READY -->
          <video #videoPlayer
                 *ngIf="currentLesson()?.mediaStatus === 'READY'"
                 class="video-element"
                 controls
                 playsinline
                 preload="auto"
                 [src]="currentStreamUrl()"
                 (loadedmetadata)="onMetadataLoaded()"
                 (canplay)="onPlayerCanPlay()"
                 (playing)="onPlayerPlaying()"
                 (waiting)="onPlayerWaiting()"
                 (stalled)="onPlayerStalled()"
                 (error)="onPlayerError($event)"
                 (seeking)="onPlayerSeeking()"
                 (seeked)="onPlayerSeeked()"
                 (pause)="onPlayerPause()"
                 (ended)="onPlayerEnded()"
                 (timeupdate)="onTimeUpdate()">
          </video>

          <!-- Buffering / Recovery Overlay -->
          <div *ngIf="isBuffering() && currentLesson()?.mediaStatus === 'READY'" class="video-buffering-overlay">
            <div class="buffering-spinner"></div>
            <div class="buffering-text">Carregando buffer...</div>
            <button *ngIf="showManualRecovery()" class="btn btn-outline btn-sm recovery-btn" (click)="forceStreamRecovery()">
              ↻ Destravar / Recarregar Vídeo
            </button>
          </div>

          <!-- Preparation / Download state if not READY -->
          <div *ngIf="currentLesson() && currentLesson()?.mediaStatus !== 'READY'" class="media-prep-card">
            <div class="prep-icon" *ngIf="currentLesson()?.mediaStatus !== 'FAILED'">⏳</div>
            <div class="prep-icon text-danger" *ngIf="currentLesson()?.mediaStatus === 'FAILED'">⚠️</div>

            <h3 *ngIf="currentLesson()?.mediaStatus !== 'FAILED'">Mídia em preparação</h3>
            <h3 *ngIf="currentLesson()?.mediaStatus === 'FAILED'" class="text-danger">Falha no Carregamento do Vídeo</h3>

            <p *ngIf="currentLesson()?.mediaStatus === 'REMOTE'">
              Este vídeo ainda não foi baixado do Telegram para o seu armazenamento local.
            </p>
            <p *ngIf="currentLesson()?.mediaStatus === 'DOWNLOADING' || currentLesson()?.mediaStatus === 'QUEUED'">
              Baixando arquivo via TDLib sob demanda... Aguarde alguns instantes.
            </p>
            <p *ngIf="currentLesson()?.mediaStatus === 'FAILED'" class="text-danger">
              {{ failureReason() || 'Ocorreu uma falha ao obter este vídeo do Telegram. Clique abaixo para tentar novamente.' }}
            </p>

            <button *ngIf="currentLesson()?.mediaStatus === 'REMOTE' || currentLesson()?.mediaStatus === 'FAILED'"
                    class="btn btn-primary"
                    [disabled]="requestingDownload()"
                    (click)="startMediaDownload()">
              <span *ngIf="!requestingDownload()">
                {{ currentLesson()?.mediaStatus === 'FAILED' ? '↻ Tentar Baixar Novamente' : 'Baixar Vídeo Agora' }}
              </span>
              <span *ngIf="requestingDownload()">Solicitando download...</span>
            </button>

            <div *ngIf="currentLesson()?.mediaStatus === 'DOWNLOADING'" class="spinner"></div>
          </div>
        </div>

        <!-- Player Controls Bar: Velocidade, Offline & Atalhos -->
        <div class="player-controls-bar">
          <div class="speed-group">
            <span class="speed-label">⚡ Velocidade:</span>
            <button *ngFor="let s of availableSpeeds"
                    class="speed-pill"
                    [class.active]="playbackSpeed() === s"
                    (click)="setSpeed(s)">
              {{ s }}x
            </button>
          </div>

          <div class="shortcuts-hint">
            ⌨ <b>Atalhos:</b> Espaço (pause) • Setas (±10s) • F (tela cheia) • M (mudo)
          </div>

          <button class="btn btn-secondary btn-sm"
                  *ngIf="currentLesson()?.mediaStatus === 'READY'"
                  (click)="toggleOffline()">
            {{ isOfflineSaved() ? '✓ Salvo Offline' : '💾 Manter Offline' }}
          </button>
        </div>

        <div class="lesson-meta" *ngIf="currentLesson()">
          <div class="lesson-header-row">
            <div>
              <div class="lesson-breadcrumbs" *ngIf="currentLesson()?.moduleTitle || currentLesson()?.topicTitle">
                <span *ngIf="currentLesson()?.moduleTitle" class="badge-module">{{ currentLesson()?.moduleTitle }}</span>
                <span *ngIf="currentLesson()?.topicTitle" class="badge-topic">{{ currentLesson()?.topicTitle }}</span>
                <span *ngIf="currentLesson()?.hashtag" class="badge-hashtag">{{ currentLesson()?.hashtag }}</span>
              </div>
              <span class="lesson-pos-badge">Aula {{ currentLesson()?.position }}</span>
              <h1 class="lesson-title">{{ currentLesson()?.title }}</h1>
            </div>

            <div class="lesson-actions">
              <button *ngIf="hasNextLesson()" class="btn btn-primary btn-sm" (click)="goToNextLesson()">
                Próxima Aula →
              </button>
            </div>
          </div>

          <div *ngIf="currentLesson()?.description" class="lesson-description">
            <p>{{ currentLesson()?.description }}</p>
          </div>
        </div>
      </main>

      <!-- Sidebar Playlist com Grupos de Módulos e Tópicos -->
      <aside class="playlist-sidebar">
        <div class="sidebar-header">
          <h3>Conteúdo do Curso</h3>
          <span class="lesson-count-badge">{{ lessons().length }} aulas</span>
        </div>

        <div class="playlist-items">
          <!-- Modo Agrupado se houver módulos identificados -->
          <ng-container *ngIf="groupedModules().length > 0; else fallbackGroups">
            <div *ngFor="let mod of groupedModules()" class="module-group">
              <div class="module-header" (click)="toggleGroup(mod.id)">
                <span class="module-arrow">{{ isGroupOpen(mod.id) ? '▼' : '▶' }}</span>
                <span class="module-name">{{ mod.name }}</span>
                <span class="module-progress-badge" [class.all-done]="mod.progressPercentage === 100">
                  {{ mod.completedLessons }}/{{ mod.totalLessons }} ({{ mod.progressPercentage }}%)
                </span>
              </div>

              <div *ngIf="isGroupOpen(mod.id)" class="module-content">
                <div *ngFor="let top of mod.topics" class="topic-group">
                  <div *ngIf="top.name !== 'Aulas do Módulo'" class="topic-header" (click)="toggleTopic(top.id)">
                    <span class="topic-arrow">{{ isTopicOpen(top.id) ? '▼' : '▶' }}</span>
                    <span class="topic-bullet">•</span>
                    <span class="topic-name">{{ top.name }}</span>
                    <span class="topic-count-badge">{{ top.lessons.length }}</span>
                  </div>

                  <div *ngIf="top.name === 'Aulas do Módulo' || isTopicOpen(top.id)" class="topic-content">
                    <div *ngFor="let lesson of top.lessons"
                         class="playlist-item"
                         [attr.data-lesson-id]="lesson.id"
                         [class.active]="lesson.id === currentLessonId()"
                         [class.completed-item]="lesson.completed"
                         (click)="selectLesson(lesson)">
                      <div class="item-checkbox" [class.completed]="lesson.completed">
                        <span *ngIf="lesson.completed">✓</span>
                        <span *ngIf="!lesson.completed">{{ lesson.position }}</span>
                      </div>

                      <div class="item-details">
                        <span class="item-title">{{ lesson.title }}</span>
                        <div class="item-meta">
                          <span *ngIf="lesson.hashtag" class="tag-hashtag">{{ lesson.hashtag }}</span>
                          <span>{{ formatDuration(lesson.durationSeconds) }}</span>
                          <span class="status-tag" [class]="lesson.mediaStatus.toLowerCase()">
                            {{ lesson.mediaStatus }}
                          </span>
                        </div>
                      </div>

                      <div *ngIf="lesson.id === currentLessonId()" class="now-playing-icon">
                        ▶
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </ng-container>

          <!-- Fallback: Paginação compacta de 20 em 20 se não houver tópicos/módulos -->
          <ng-template #fallbackGroups>
            <div *ngFor="let chunk of pagedChunks()" class="module-group">
              <div class="module-header" (click)="toggleGroup(chunk.id)">
                <span class="module-arrow">{{ isGroupOpen(chunk.id) ? '▼' : '▶' }}</span>
                <span class="module-name">{{ chunk.name }}</span>
                <span class="module-progress-badge" [class.all-done]="chunk.progressPercentage === 100">
                  {{ chunk.completedLessons }}/{{ chunk.totalLessons }} ({{ chunk.progressPercentage }}%)
                </span>
              </div>

              <div *ngIf="isGroupOpen(chunk.id)" class="module-content">
                <div *ngFor="let lesson of chunk.lessons"
                     class="playlist-item"
                     [attr.data-lesson-id]="lesson.id"
                     [class.active]="lesson.id === currentLessonId()"
                     [class.completed-item]="lesson.completed"
                     (click)="selectLesson(lesson)">
                  <div class="item-checkbox" [class.completed]="lesson.completed">
                    <span *ngIf="lesson.completed">✓</span>
                    <span *ngIf="!lesson.completed">{{ lesson.position }}</span>
                  </div>

                  <div class="item-details">
                    <span class="item-title">{{ lesson.title }}</span>
                    <div class="item-meta">
                      <span *ngIf="lesson.hashtag" class="tag-hashtag">{{ lesson.hashtag }}</span>
                      <span>{{ formatDuration(lesson.durationSeconds) }}</span>
                      <span class="status-tag" [class]="lesson.mediaStatus.toLowerCase()">
                        {{ lesson.mediaStatus }}
                      </span>
                    </div>
                  </div>

                  <div *ngIf="lesson.id === currentLessonId()" class="now-playing-icon">
                    ▶
                  </div>
                </div>
              </div>
            </div>
          </ng-template>
        </div>
      </aside>
    </div>
  `,
  styles: [`
    .player-layout {
      display: grid;
      grid-template-columns: 1fr 380px;
      height: calc(100vh - 61px);
      background: #0b0e14;
      color: #f1f5f9;
      overflow: hidden;
    }

    @media (max-width: 900px) {
      .player-layout {
        grid-template-columns: 1fr;
        height: auto;
        overflow-y: auto;
        .playlist-sidebar { position: sticky; top: 0; height: min(65vh, 620px); }
      }
    }

    .player-main {
      display: flex;
      flex-direction: column;
      overflow-y: auto;
      padding: 1.25rem 2rem;
    }

    .top-nav {
      display: flex;
      align-items: center;
      gap: 1rem;
      margin-bottom: 1rem;

      .course-name {
        color: #94a3b8;
        font-size: 0.9rem;
        font-weight: 500;
      }
    }

    .video-container {
      width: 100%;
      background: black;
      border-radius: 10px;
      overflow: hidden;
      aspect-ratio: 16 / 9;
      position: relative;
      display: flex;
      align-items: center;
      justify-content: center;
      box-shadow: 0 10px 30px rgba(0, 0, 0, 0.7);

      .video-element {
        width: 100%;
        height: 100%;
        outline: none;
      }

      .video-buffering-overlay {
        position: absolute;
        inset: 0;
        background: rgba(0, 0, 0, 0.65);
        backdrop-filter: blur(3px);
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        gap: 0.75rem;
        z-index: 10;
        pointer-events: auto;

        .buffering-spinner {
          width: 46px;
          height: 46px;
          border: 4px solid rgba(56, 189, 248, 0.2);
          border-top-color: #38bdf8;
          border-radius: 50%;
          animation: spin 0.8s linear infinite;
        }

        .buffering-text {
          color: #f1f5f9;
          font-size: 0.95rem;
          font-weight: 500;
          letter-spacing: 0.3px;
        }

        .recovery-btn {
          margin-top: 0.25rem;
          font-size: 0.8rem;
          padding: 0.4rem 0.9rem;
          background: rgba(30, 41, 59, 0.9);
          border-color: #38bdf8;
          color: #38bdf8;
          cursor: pointer;
          border-radius: 6px;
          &:hover {
            background: #38bdf8;
            color: #0b0e14;
          }
        }
      }
    }

    .media-prep-card {
      text-align: center;
      padding: 2.5rem;
      color: #cbd5e1;

      .prep-icon { font-size: 3rem; margin-bottom: 1rem; }
      h3 { margin-top: 0; color: #f8fafc; }
      p { max-width: 420px; margin: 0.5rem auto 1.5rem auto; font-size: 0.95rem; color: #94a3b8; }
      .spinner { margin: 1.5rem auto; }
    }

    .lesson-meta {
      margin-top: 1.5rem;

      .lesson-header-row {
        display: flex;
        justify-content: space-between;
        align-items: flex-start;
      }

      .lesson-breadcrumbs {
        display: flex;
        gap: 0.5rem;
        margin-bottom: 0.5rem;
        flex-wrap: wrap;

        .badge-module {
          background: #1e293b;
          color: #38bdf8;
          font-size: 0.75rem;
          padding: 0.2rem 0.5rem;
          border-radius: 4px;
          border: 1px solid #0284c7;
        }

        .badge-topic {
          background: #1e293b;
          color: #94a3b8;
          font-size: 0.75rem;
          padding: 0.2rem 0.5rem;
          border-radius: 4px;
          border: 1px solid #334155;
        }

        .badge-hashtag {
          background: #3b0764;
          color: #d8b4fe;
          font-size: 0.75rem;
          padding: 0.2rem 0.5rem;
          border-radius: 4px;
        }
      }

      .lesson-pos-badge {
        font-size: 0.8rem;
        color: #38bdf8;
        font-weight: 600;
        text-transform: uppercase;
        letter-spacing: 0.05em;
      }

      .lesson-title {
        font-size: 1.5rem;
        font-weight: 700;
        margin: 0.25rem 0 0 0;
        color: #f8fafc;
      }

      .lesson-description {
        margin-top: 1rem;
        padding-top: 1rem;
        border-top: 1px solid #1e2433;
        color: #94a3b8;
        line-height: 1.6;
        font-size: 0.95rem;
      }
    }

    .playlist-sidebar {
      background: #11141c;
      border-left: 1px solid #1f2635;
      display: flex;
      flex-direction: column;
      position: sticky;
      top: 0;
      align-self: start;
      height: 100%;
      overflow: hidden;

      .sidebar-header {
        padding: 1.25rem;
        border-bottom: 1px solid #1f2635;
        display: flex;
        justify-content: space-between;
        align-items: center;

        h3 { margin: 0; font-size: 1rem; font-weight: 600; }
        .lesson-count-badge { font-size: 0.75rem; color: #64748b; }
      }

      .playlist-items {
        flex: 1;
        overflow-y: auto;
        overflow-x: hidden;
        padding: 0.5rem;
        display: flex;
        flex-direction: column;
        gap: 0.5rem;
        min-height: 0;
      }
    }

    .module-group {
      flex-shrink: 0;
      border: 1px solid #1e293b;
      border-radius: 6px;
      overflow: hidden;
      margin-bottom: 0.35rem;

      .module-header {
        background: #1e2433;
        padding: 0.65rem 0.75rem;
        min-height: 44px;
        font-size: 0.84rem;
        font-weight: 600;
        color: #f1f5f9;
        cursor: pointer;
        display: flex;
        align-items: center;
        gap: 0.5rem;
        user-select: none;
        flex-shrink: 0;

        &:hover {
          background: #252e40;
        }

        .module-arrow {
          font-size: 0.7rem;
          color: #38bdf8;
          width: 14px;
          flex-shrink: 0;
        }

        .module-name {
          flex: 1;
          line-height: 1.35;
          word-break: break-word;
        }
      }

      .module-content {
        padding: 0.35rem 0.5rem;
        background: #0f131a;
      }
    }

    .topic-group {
      margin-top: 0.4rem;
      flex-shrink: 0;

      .topic-header {
        display: flex;
        align-items: center;
        gap: 0.4rem;
        padding: 0.45rem 0.55rem;
        min-height: 38px;
        font-size: 0.8rem;
        font-weight: 600;
        color: #94a3b8;
        border-left: 2px solid #334155;
        margin-bottom: 0.25rem;
        cursor: pointer;
        border-radius: 4px;
        transition: background 0.15s;
        flex-shrink: 0;

        &:hover {
          background: #19202c;
          color: #f1f5f9;
        }

        .topic-arrow {
          font-size: 0.65rem;
          color: #64748b;
          width: 14px;
          flex-shrink: 0;
        }

        .topic-bullet {
          color: #38bdf8;
          flex-shrink: 0;
        }

        .topic-name {
          flex: 1;
          line-height: 1.35;
          word-break: break-word;
        }

        .topic-count-badge {
          font-size: 0.68rem;
          background: #1e2433;
          color: #64748b;
          padding: 0.1rem 0.35rem;
          border-radius: 9999px;
          flex-shrink: 0;
        }
      }

      .topic-content {
        padding-left: 0.3rem;
        max-height: 600px;
        overflow-y: auto;
      }
    }

    .tag-hashtag {
      background: #3b0764;
      color: #e9d5ff;
      padding: 0.1rem 0.35rem;
      border-radius: 3px;
      font-size: 0.65rem;
      font-weight: 600;
    }

    .playlist-item {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      padding: 0.65rem 0.75rem;
      border-radius: 6px;
      margin-bottom: 0.35rem;
      cursor: pointer;
      min-height: 54px;
      flex-shrink: 0;
      transition: background 0.15s;

      &:hover {
        background: #19202c;
      }

      &.active {
        background: #1e283a;
        border-left: 3px solid #38bdf8;
      }

      &.completed-item {
        background: rgba(20, 83, 45, 0.45) !important;
        border: 1px solid rgba(34, 197, 94, 0.4) !important;

        &:hover {
          background: rgba(20, 83, 45, 0.65) !important;
        }
      }
    }

    .item-checkbox {
      width: 24px;
      height: 24px;
      border-radius: 50%;
      background: #1e2433;
      border: 1px solid #334155;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 0.75rem;
      color: #94a3b8;
      flex-shrink: 0;

      &.completed {
        background: #22c55e;
        border-color: #22c55e;
        color: white;
      }
    }

    .item-details {
      flex: 1;
      overflow: hidden;

      .item-title {
        display: block;
        font-size: 0.88rem;
        font-weight: 500;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
        color: #f1f5f9;
      }

      .item-meta {
        display: flex;
        align-items: center;
        gap: 0.5rem;
        font-size: 0.75rem;
        color: #64748b;
        margin-top: 0.2rem;

        .status-tag {
          text-transform: uppercase;
          font-size: 0.65rem;
          padding: 0.1rem 0.3rem;
          border-radius: 3px;

          &.ready { color: #4ade80; background: rgba(34, 197, 94, 0.1); }
          &.remote { color: #94a3b8; background: rgba(148, 163, 184, 0.1); }
          &.downloading { color: #38bdf8; background: rgba(56, 189, 248, 0.1); }
          &.failed { color: #f87171; background: rgba(239, 68, 68, 0.1); }
        }
      }
    }

    .now-playing-icon {
      color: #38bdf8;
      font-size: 0.8rem;
    }

    .player-controls-bar {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-top: 0.75rem;
      padding: 0.6rem 0.85rem;
      background: #11141c;
      border: 1px solid #1f2635;
      border-radius: 8px;
      flex-wrap: wrap;
      gap: 0.5rem;

      .speed-group {
        display: flex;
        align-items: center;
        gap: 0.35rem;

        .speed-label {
          font-size: 0.75rem;
          color: #94a3b8;
          margin-right: 0.25rem;
        }

        .speed-pill {
          background: #1a202c;
          border: 1px solid #334155;
          color: #cbd5e1;
          font-size: 0.75rem;
          padding: 0.2rem 0.5rem;
          border-radius: 4px;
          cursor: pointer;
          transition: all 0.15s;

          &:hover {
            background: #2d3748;
          }

          &.active {
            background: #0284c7;
            border-color: #38bdf8;
            color: white;
            font-weight: 600;
          }
        }
      }

      .shortcuts-hint {
        font-size: 0.72rem;
        color: #64748b;
      }
    }

    .module-progress-badge {
      font-size: 0.68rem;
      color: #94a3b8;
      background: #11141c;
      padding: 0.15rem 0.45rem;
      border-radius: 9999px;
      margin-left: auto;
      border: 1px solid #242c3d;
      flex-shrink: 0;

      &.all-done {
        color: #4ade80;
        border-color: rgba(34, 197, 94, 0.4);
      }
    }
  `]
})
export class CoursePlayerComponent implements OnInit, OnDestroy {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly courseService = inject(CourseService);
  private readonly lessonService = inject(LessonService);

  readonly videoPlayer = viewChild<ElementRef<HTMLVideoElement>>('videoPlayer');

  readonly course = signal<CourseDto | null>(null);
  readonly lessons = signal<LessonDto[]>([]);
  readonly currentLesson = signal<LessonDetailDto | null>(null);
  readonly currentLessonId = signal<number | null>(null);
  readonly currentStreamUrl = signal<string>('');
  readonly isBuffering = signal<boolean>(false);
  readonly showManualRecovery = signal<boolean>(false);
  readonly requestingDownload = signal(false);
  readonly failureReason = signal<string>('');
  readonly openGroupIds = signal<Set<string>>(new Set());
  readonly openTopicIds = signal<Set<string>>(new Set());
  readonly playbackSpeed = signal<number>(1);
  readonly availableSpeeds = [0.75, 1, 1.25, 1.5, 2];
  readonly isOfflineSaved = signal<boolean>(false);

  setSpeed(speed: number): void {
    this.playbackSpeed.set(speed);
    const video = this.videoPlayer()?.nativeElement;
    if (video) {
      video.playbackRate = speed;
    }
    localStorage.setItem('preferredPlaybackSpeed', speed.toString());
  }

  cycleSpeed(direction: number): void {
    const speeds = this.availableSpeeds;
    const current = this.playbackSpeed();
    let idx = speeds.indexOf(current);
    if (idx === -1) idx = 1;
    const nextIdx = Math.max(0, Math.min(speeds.length - 1, idx + direction));
    this.setSpeed(speeds[nextIdx]);
  }

  toggleOffline(): void {
    const lesson = this.currentLesson();
    if (!lesson) return;
    const nextState = !this.isOfflineSaved();
    this.lessonService.toggleOffline(lesson.id, nextState).subscribe({
      next: () => {
        this.isOfflineSaved.set(nextState);
      }
    });
  }

  @HostListener('window:keydown', ['$event'])
  handleKeyboardEvent(event: KeyboardEvent): void {
    // Keydown repete enquanto a tecla fica pressionada; alternâncias como Espaço
    // devem responder apenas à primeira pressão, evitando pausar e retomar em sequência.
    if (event.repeat) return;

    const target = event.target as HTMLElement;
    if (target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA')) {
      return;
    }

    const video = this.videoPlayer()?.nativeElement;
    if (event.code === 'MediaTrackNext' || event.key === 'MediaTrackNext') {
      event.preventDefault();
      this.goToNextLesson();
      return;
    }
    if (event.code === 'MediaTrackPrevious' || event.key === 'MediaTrackPrevious') {
      event.preventDefault();
      this.goToPreviousLesson();
      return;
    }
    if (!video) return;

    if (event.code === 'Space' || event.key === 'k') {
      const fullscreenElement = document.fullscreenElement;
      const eventTarget = event.target;
      const videoOwnsFocus = eventTarget === video
        || (eventTarget instanceof Node && video.contains(eventTarget));
      const videoIsFullscreen = fullscreenElement !== null
        && (fullscreenElement === video || fullscreenElement.contains(video));
      if ((event.code === 'Space' || event.key === ' ') && (videoOwnsFocus || videoIsFullscreen)) {
        // Os controles nativos do vídeo já tratam Espaço quando o player está focado ou em fullscreen.
        return;
      }

      event.preventDefault();
      if (video.paused) {
        video.play();
      } else {
        video.pause();
      }
    } else if (event.code === 'ArrowRight' || event.key === 'l') {
      event.preventDefault();
      video.currentTime = Math.min(video.currentTime + 10, video.duration || (video.currentTime + 10));
    } else if (event.code === 'ArrowLeft' || event.key === 'j') {
      event.preventDefault();
      video.currentTime = Math.max(video.currentTime - 10, 0);
    } else if (event.key === 'f' || event.key === 'F') {
      event.preventDefault();
      if (!document.fullscreenElement) {
        video.requestFullscreen().catch(() => {});
      } else {
        document.exitFullscreen().catch(() => {});
      }
    } else if (event.key === 'm' || event.key === 'M') {
      event.preventDefault();
      video.muted = !video.muted;
    } else if (event.key === '>') {
      event.preventDefault();
      this.cycleSpeed(1);
    } else if (event.key === '<') {
      event.preventDefault();
      this.cycleSpeed(-1);
    }
  }

  // Agrupamento computado de Módulos e Tópicos com filtragem inteligente:
  // Se tópicos têm apenas 1 aula repetidamente (anexo 4), não fragmenta em subtópicos unitários:
  // o nome vira parte do título da aula e reúne as aulas no módulo ou tópico pai.
  groupedModules(): { id: string; name: string; topics: { id: string; name: string; lessons: LessonDto[] }[]; totalLessons: number; completedLessons: number; progressPercentage: number }[] {
    const list = this.lessons();
    if (!list || list.length === 0) return [];

    const hasModules = list.some(l => !!l.moduleTitle);
    if (!hasModules) return [];

    const moduleMap = new Map<string, Map<string, LessonDto[]>>();

    for (const l of list) {
      const modName = l.moduleTitle || 'Outras Aulas';
      const topName = l.topicTitle || 'Aulas';

      if (!moduleMap.has(modName)) {
        moduleMap.set(modName, new Map());
      }
      const topMap = moduleMap.get(modName)!;
      if (!topMap.has(topName)) {
        topMap.set(topName, []);
      }
      topMap.get(topName)!.push(l);
    }

    const result: { id: string; name: string; topics: { id: string; name: string; lessons: LessonDto[] }[]; totalLessons: number; completedLessons: number; progressPercentage: number }[] = [];
    let modIdx = 0;
    for (const [modName, topMap] of moduleMap.entries()) {
      const modId = 'mod_' + (modIdx++);

      // Regra de Usabilidade (Anexo 4, 5, 6): Nunca criar sanfona/subtópico para apenas 1 vídeo!
      // Se qualquer tópico dentro do módulo tem apenas 1 vídeo, ou se o módulo tem só 1 tópico,
      // unifica tudo no nível do módulo com título enriquecido.
      const hasAnySingleLessonTopic = Array.from(topMap.values()).some(l => l.length === 1);
      const shouldFlattenTopics = topMap.size <= 1 || hasAnySingleLessonTopic;

      const topics: { id: string; name: string; lessons: LessonDto[] }[] = [];
      if (shouldFlattenTopics) {
        // Unifica tudo em um tópico principal do módulo e enriquece o título da aula se necessário
        const allLessons: LessonDto[] = [];
        for (const [topName, lList] of topMap.entries()) {
          for (const item of lList) {
            // Se o item tem apenas o hashtag/video simples ou precisa de contexto, combina com o subtópico
            const cleanTop = topName.replace(/^[0-9.\s-=]+/, '').trim();
            const titleAlreadyHasTop = cleanTop && item.title.toLowerCase().includes(cleanTop.toLowerCase());
            const enrichedTitle = !titleAlreadyHasTop && topName && topName !== 'Aulas'
              ? `${topName} - ${item.title}`
              : item.title;
            allLessons.push({
              ...item,
              title: enrichedTitle
            });
          }
        }
        topics.push({
          id: modId + '_top_all',
          name: 'Aulas do Módulo',
          lessons: allLessons
        });
      } else {
        let topIdx = 0;
        for (const [topName, lList] of topMap.entries()) {
          const topId = modId + '_top_' + (topIdx++);
          topics.push({ id: topId, name: topName, lessons: lList });
        }
      }

      let totalLessons = 0;
      let completedLessons = 0;
      for (const t of topics) {
        totalLessons += t.lessons.length;
        for (const l of t.lessons) {
          if (l.completed) completedLessons++;
        }
      }
      const progressPercentage = totalLessons > 0 ? Math.round((completedLessons / totalLessons) * 100) : 0;

      result.push({ id: modId, name: modName, topics, totalLessons, completedLessons, progressPercentage });
    }

    return result;
  }

  // Fallback quando não há tópicos estruturados: chunk de 20 em 20
  pagedChunks(): { id: string; name: string; lessons: LessonDto[]; totalLessons: number; completedLessons: number; progressPercentage: number }[] {
    const list = this.lessons();
    if (!list || list.length === 0) return [];

    const chunks: { id: string; name: string; lessons: LessonDto[]; totalLessons: number; completedLessons: number; progressPercentage: number }[] = [];
    const chunkSize = 20;
    for (let i = 0; i < list.length; i += chunkSize) {
      const slice = list.slice(i, i + chunkSize);
      const start = i + 1;
      const end = Math.min(i + chunkSize, list.length);
      let completed = 0;
      for (const l of slice) {
        if (l.completed) completed++;
      }
      const progressPercentage = slice.length > 0 ? Math.round((completed / slice.length) * 100) : 0;

      chunks.push({
        id: `chunk_${start}_${end}`,
        name: `Aulas ${start} - ${end}`,
        lessons: slice,
        totalLessons: slice.length,
        completedLessons: completed,
        progressPercentage
      });
    }
    return chunks;
  }

  isGroupOpen(id: string): boolean {
    return this.openGroupIds().has(id);
  }

  toggleGroup(id: string): void {
    const current = new Set(this.openGroupIds());
    if (current.has(id)) {
      if (this.groupContainsCurrentLesson(id)) return;
      current.delete(id);
    } else {
      current.add(id);
    }
    this.openGroupIds.set(current);
  }

  private groupContainsCurrentLesson(id: string): boolean {
    const lessonId = this.currentLessonId();
    if (lessonId == null) return false;
    const modules = this.groupedModules();
    if (modules.length > 0) {
      return modules.some(module => module.id === id
        && module.topics.some(topic => topic.lessons.some(lesson => lesson.id === lessonId)));
    }
    return this.pagedChunks().some(chunk => chunk.id === id
      && chunk.lessons.some(lesson => lesson.id === lessonId));
  }

  isTopicOpen(id: string): boolean {
    return this.openTopicIds().has(id);
  }

  toggleTopic(id: string): void {
    const current = new Set(this.openTopicIds());
    if (current.has(id)) {
      const lessonId = this.currentLessonId();
      const containsCurrentLesson = this.groupedModules().some(module =>
        module.topics.some(topic => topic.id === id
          && topic.lessons.some(lesson => lesson.id === lessonId)));
      if (containsCurrentLesson) return;
      current.delete(id);
    } else {
      current.add(id);
    }
    this.openTopicIds.set(current);
  }

  private courseId = 0;
  private trackingSub?: Subscription;
  private pollSub?: Subscription;
  private watchdogSub?: Subscription;
  private clientSequence = 1;
  private lastSavedSeconds = 0;
  private lastObservedTime = -1;
  private stallSecondsCounter = 0;
  private readonly mediaSession = typeof navigator !== 'undefined' ? navigator.mediaSession : undefined;

  ngOnInit(): void {
    this.registerMediaSessionActions();
    this.route.paramMap.subscribe((params) => {
      const cId = Number(params.get('courseId'));
      const lId = params.get('lessonId') ? Number(params.get('lessonId')) : null;

      if (cId) {
        this.courseId = cId;
        this.loadCourse(cId, lId);
      }
    });

    // Tracking periódico a cada 5 segundos (T048)
    this.trackingSub = interval(5000).subscribe(() => {
      this.flushProgress();
    });

    // Watchdog de detecção e autorrecuperação de travamentos a cada 1s
    this.watchdogSub = interval(1000).subscribe(() => {
      this.checkPlaybackHealth();
    });
  }

  ngOnDestroy(): void {
    this.flushProgress();
    this.clearMediaSessionActions();
    this.trackingSub?.unsubscribe();
    this.pollSub?.unsubscribe();
    this.watchdogSub?.unsubscribe();
  }

  @HostListener('window:beforeunload')
  onBeforeUnload(): void {
    this.flushProgress();
  }

  loadCourse(courseId: number, targetLessonId: number | null): void {
    this.courseService.getCourse(courseId).subscribe({
      next: (courseData) => {
        this.course.set(courseData);
        this.loadLessons(courseId, targetLessonId);
      }
    });
  }

  loadLessons(courseId: number, targetLessonId: number | null): void {
    // size = 0 indica busca de todas as aulas do curso sem limitação arbitrária
    this.lessonService.listLessons(courseId, undefined, 0).subscribe({
      next: (res) => {
        this.lessons.set(res.items);

        let selectedId = targetLessonId;
        if (!selectedId) {
          if (this.course()?.continueLesson) {
            selectedId = this.course()!.continueLesson!.id;
          } else if (res.items.length > 0) {
            selectedId = res.items[0].id;
          }
        }

        // Expandir apenas o módulo e tópico atual (e compactar o restante)
        this.expandOnlyCurrentTopicAndModule(selectedId);

        if (selectedId) {
          this.loadLesson(selectedId);
        }
      }
    });
  }

  expandOnlyCurrentTopicAndModule(targetLessonId: number | null): void {
    const modules = this.groupedModules();
    const activeModuleIds = new Set<string>();
    const activeTopicIds = new Set<string>();

    if (modules.length > 0) {
      if (targetLessonId) {
        for (const mod of modules) {
          for (const top of mod.topics) {
            if (top.lessons.some(l => l.id === targetLessonId)) {
              activeModuleIds.add(mod.id);
              activeTopicIds.add(top.id);
              break;
            }
          }
        }
      }

      // Se nenhum matched, abre o primeiro módulo e o primeiro tópico
      if (activeModuleIds.size === 0 && modules.length > 0) {
        activeModuleIds.add(modules[0].id);
        if (modules[0].topics.length > 0) {
          activeTopicIds.add(modules[0].topics[0].id);
        }
      }
    } else {
      // Caso de chunks de 20 em 20
      const chunks = this.pagedChunks();
      if (targetLessonId) {
        for (const ch of chunks) {
          if (ch.lessons.some(l => l.id === targetLessonId)) {
            activeModuleIds.add(ch.id);
            break;
          }
        }
      }
      if (activeModuleIds.size === 0 && chunks.length > 0) {
        activeModuleIds.add(chunks[0].id);
      }
    }

    this.openGroupIds.set(activeModuleIds);
    this.openTopicIds.set(activeTopicIds);
  }

  private scrollActiveLessonIntoView(): void {
    requestAnimationFrame(() => requestAnimationFrame(() => {
      const list = document.querySelector<HTMLElement>('.playlist-sidebar .playlist-items');
      const active = list?.querySelector<HTMLElement>('.playlist-item.active');
      if (!list || !active) return;

      const listBounds = list.getBoundingClientRect();
      const activeBounds = active.getBoundingClientRect();
      const centeredOffset = (list.clientHeight - active.clientHeight) / 2;
      list.scrollTo({
        top: list.scrollTop + activeBounds.top - listBounds.top - centeredOffset,
        behavior: 'smooth'
      });
    }));
  }
  loadLesson(lessonId: number): void {
    this.flushProgress(); // Flush aula anterior
    this.currentLessonId.set(lessonId);
    this.scrollActiveLessonIntoView();
    this.pollSub?.unsubscribe();
    this.failureReason.set('');
    this.isBuffering.set(false);
    this.showManualRecovery.set(false);
    this.lastObservedTime = -1;
    this.stallSecondsCounter = 0;

    this.lessonService.getLesson(lessonId).subscribe({
      next: (lesson) => {
        this.currentLesson.set(lesson);
        this.updateMediaSessionMetadata(lesson.title);
        this.lastSavedSeconds = lesson.positionSeconds;

        if (lesson.mediaStatus === 'READY') {
          this.currentStreamUrl.set(this.lessonService.getStreamUrl(lessonId));
        } else if (lesson.mediaStatus === 'REMOTE' || lesson.mediaStatus === 'DOWNLOADING' || lesson.mediaStatus === 'QUEUED') {
          // Solicita explicitamente o download sob demanda. Consultar apenas o status
          // deixava aulas REMOTE presas indefinidamente nesse estado.
          this.lessonService.updateProgress(lessonId, {
            positionSeconds: lesson.positionSeconds || 0,
            clientSequence: this.clientSequence++
          }).subscribe({ error: () => {} });
          this.startMediaDownload();
        } else {
          this.currentStreamUrl.set('');
        }
      }
    });
  }

  selectLesson(lesson: LessonDto): void {
    this.router.navigate(['/courses', this.courseId, 'lessons', lesson.id]);
  }

  streamUrl(): string {
    const id = this.currentLessonId();
    return id ? this.lessonService.getStreamUrl(id) : '';
  }

  // T050: Retomar progresso salvo no loadedmetadata
  onMetadataLoaded(): void {
    const video = this.videoPlayer()?.nativeElement;
    const lesson = this.currentLesson();
    if (video) {
      const savedSpeed = localStorage.getItem('preferredPlaybackSpeed');
      if (savedSpeed) {
        const speed = parseFloat(savedSpeed);
        this.playbackSpeed.set(speed);
        video.playbackRate = speed;
      }
      if (lesson && lesson.positionSeconds > 0 && lesson.positionSeconds < video.duration) {
        video.currentTime = lesson.positionSeconds;
      }
    }
  }

  onPlayerPause(): void {
    if (this.mediaSession) this.mediaSession.playbackState = 'paused';
    this.flushProgress(); // T049: Flush em pause
  }

  onPlayerEnded(): void {
    const lesson = this.currentLesson();
    if (lesson) {
      lesson.completed = true;
      this.flushProgress();
      if (this.hasNextLesson()) {
        this.goToNextLesson();
      }
    }
  }

  private preloadTriggeredForLessonId = 0;

  onTimeUpdate(): void {
    const video = this.videoPlayer()?.nativeElement;
    const lesson = this.currentLesson();
    if (video && lesson && lesson.durationSeconds > 0) {
      if (video.currentTime >= 0.9 * lesson.durationSeconds) {
        lesson.completed = true;
      }

      // Pré-carregamento do próximo vídeo apenas nos últimos 45 segundos da aula e se não estiver travado
      const remainingSeconds = lesson.durationSeconds - video.currentTime;
      if (remainingSeconds > 0 && remainingSeconds <= 45 && !this.isBuffering() &&
          this.preloadTriggeredForLessonId !== lesson.id) {
        this.preloadTriggeredForLessonId = lesson.id;
        this.preloadNextLesson();
      }
    }
  }

  // Watchdog de detecção ativa de congelamento/travamento de vídeo
  checkPlaybackHealth(): void {
    const video = this.videoPlayer()?.nativeElement;
    if (!video) return;

    if (video.paused || video.ended || video.readyState === 0) {
      this.lastObservedTime = -1;
      this.stallSecondsCounter = 0;
      return;
    }

    const currentTime = video.currentTime;
    if (this.lastObservedTime >= 0 && Math.abs(currentTime - this.lastObservedTime) < 0.05) {
      this.stallSecondsCounter++;

      if (this.stallSecondsCounter >= 2) {
        this.isBuffering.set(true);
      }

      // Nudge no decodificador no 3º segundo travado para destravar sem recarregar
      if (this.stallSecondsCounter === 3) {
        try {
          video.currentTime = currentTime + 0.02;
          video.play().catch(() => {});
        } catch (e) {}
      }

      // Oferece botão manual no 5º segundo
      if (this.stallSecondsCounter >= 5) {
        this.showManualRecovery.set(true);
      }

      // Autorrecuperação suave e transparente no 7º segundo de travamento
      if (this.stallSecondsCounter >= 7) {
        this.forceStreamRecovery();
      }
    } else {
      this.lastObservedTime = currentTime;
      this.stallSecondsCounter = 0;
      if (this.isBuffering()) {
        this.isBuffering.set(false);
      }
      if (this.showManualRecovery()) {
        this.showManualRecovery.set(false);
      }
    }
  }

  forceStreamRecovery(): void {
    const video = this.videoPlayer()?.nativeElement;
    const lesson = this.currentLesson();
    if (!video || !lesson) return;

    const resumeSeconds = video.currentTime || lesson.positionSeconds || 0;
    const wasPlaying = !video.paused;

    const freshUrl = this.lessonService.getStreamUrl(lesson.id) + '?t=' + Date.now();
    this.currentStreamUrl.set(freshUrl);

    setTimeout(() => {
      const v = this.videoPlayer()?.nativeElement;
      if (v) {
        v.load();
        v.currentTime = resumeSeconds;
        if (wasPlaying) {
          v.play().catch(() => {});
        }
        this.isBuffering.set(false);
        this.showManualRecovery.set(false);
        this.stallSecondsCounter = 0;
        this.lastObservedTime = resumeSeconds;
      }
    }, 150);
  }

  onPlayerWaiting(): void {
    this.isBuffering.set(true);
  }

  onPlayerStalled(): void {
    this.isBuffering.set(true);
    const video = this.videoPlayer()?.nativeElement;
    if (video && !video.paused) {
      video.play().catch(() => {});
    }
  }

  onPlayerCanPlay(): void {
    this.isBuffering.set(false);
    this.showManualRecovery.set(false);
  }

  onPlayerPlaying(): void {
    if (this.mediaSession) this.mediaSession.playbackState = 'playing';
    this.isBuffering.set(false);
    this.showManualRecovery.set(false);
    this.stallSecondsCounter = 0;
  }

  onPlayerSeeking(): void {
    this.isBuffering.set(true);
  }

  onPlayerSeeked(): void {
    this.isBuffering.set(false);
  }

  onPlayerError(event: any): void {
    this.forceStreamRecovery();
  }

  preloadNextLesson(): void {
    const list = this.lessons();
    const currId = this.currentLessonId();
    const idx = list.findIndex(l => l.id === currId);
    if (idx >= 0 && idx < list.length - 1) {
      const nextLesson = list[idx + 1];
      if (nextLesson.mediaStatus === 'REMOTE') {
        this.lessonService.requestDownload(nextLesson.id).subscribe({
          next: (status) => {
            nextLesson.mediaStatus = status.status;
          },
          error: () => {}
        });
      }
    }
  }

  flushProgress(): void {
    const video = this.videoPlayer()?.nativeElement;
    const lesson = this.currentLesson();
    if (!video || !lesson) return;

    const currentSeconds = Math.floor(video.currentTime);
    if (currentSeconds === this.lastSavedSeconds) return;

    this.clientSequence++;
    this.lastSavedSeconds = currentSeconds;

    this.lessonService.updateProgress(lesson.id, {
      positionSeconds: currentSeconds,
      durationSeconds: lesson.durationSeconds,
      clientSequence: this.clientSequence
    }).subscribe({
      next: (res) => {
        lesson.completed = res.completed;
        lesson.positionSeconds = res.positionSeconds;
        // Atualiza status na playlist local
        const list = this.lessons();
        const found = list.find(l => l.id === lesson.id);
        if (found) {
          found.completed = res.completed;
        }
      }
    });
  }

  startMediaDownload(): void {
    const id = this.currentLessonId();
    if (!id) return;
    this.requestingDownload.set(true);
    this.failureReason.set('');

    this.lessonService.requestDownload(id).subscribe({
      next: (status) => {
        this.requestingDownload.set(false);
        this.currentLesson.update(curr => curr ? { ...curr, mediaStatus: status.status } : null);
        this.lessons.update(list => list.map(item => item.id === id ? { ...item, mediaStatus: status.status } : item));
        this.pollMediaStatus(id);
      },
      error: (err) => {
        this.requestingDownload.set(false);
        this.failureReason.set(err?.error?.message || 'Falha ao solicitar download');
        this.currentLesson.update(curr => curr ? { ...curr, mediaStatus: 'FAILED' } : null);
        this.lessons.update(list => list.map(item => item.id === id ? { ...item, mediaStatus: 'FAILED' } : item));
      }
    });
  }

  pollMediaStatus(lessonId: number): void {
    this.pollSub?.unsubscribe();
    this.pollSub = interval(2000).subscribe(() => {
      this.lessonService.getMediaStatus(lessonId).subscribe({
        next: (status) => {
          // Atualiza sinais de forma imutável para garantir renderização reativa no Angular
          this.currentLesson.update(curr => (curr && curr.id === lessonId) ? { ...curr, mediaStatus: status.status } : curr);
          this.lessons.update(list => list.map(x => x.id === lessonId ? { ...x, mediaStatus: status.status } : x));

          if (status.status === 'READY') {
            this.currentStreamUrl.set(this.lessonService.getStreamUrl(lessonId));
            this.pollSub?.unsubscribe();
            // Inicia reprodução do vídeo automaticamente quando ficar pronto
            setTimeout(() => {
              const video = this.videoPlayer()?.nativeElement;
              if (video) {
                video.load();
                video.play().catch(() => {});
              }
            }, 100);
          } else if (status.status === 'FAILED') {
            if (status.errorMessage) {
              this.failureReason.set(status.errorMessage);
            }
            this.pollSub?.unsubscribe();
          }
        },
        error: () => {
          this.pollSub?.unsubscribe();
        }
      });
    });
  }

  hasNextLesson(): boolean {
    const list = this.lessons();
    const currId = this.currentLessonId();
    const idx = list.findIndex(l => l.id === currId);
    return idx >= 0 && idx < list.length - 1;
  }

  goToNextLesson(): void {
    const list = this.lessons();
    const currId = this.currentLessonId();
    const idx = list.findIndex(l => l.id === currId);
    if (idx >= 0 && idx < list.length - 1) {
      this.selectLesson(list[idx + 1]);
    }
  }

  goToPreviousLesson(): void {
    const video = this.videoPlayer()?.nativeElement;
    if (video && video.currentTime > 3) {
      video.currentTime = 0;
      return;
    }

    const list = this.lessons();
    const currId = this.currentLessonId();
    const idx = list.findIndex(l => l.id === currId);
    if (idx > 0) {
      this.selectLesson(list[idx - 1]);
    } else if (video) {
      video.currentTime = 0;
    }
  }

  private registerMediaSessionActions(): void {
    if (!this.mediaSession?.setActionHandler) return;

    try {
      this.mediaSession.setActionHandler('nexttrack', () => this.goToNextLesson());
    } catch {
      // Alguns navegadores expõem MediaSession sem suportar cada ação individual.
    }
    try {
      this.mediaSession.setActionHandler('previoustrack', () => this.goToPreviousLesson());
    } catch {
      // O listener de teclado permanece disponível como alternativa.
    }
  }

  private clearMediaSessionActions(): void {
    if (!this.mediaSession?.setActionHandler) return;
    try {
      this.mediaSession.setActionHandler('nexttrack', null);
      this.mediaSession.setActionHandler('previoustrack', null);
      this.mediaSession.playbackState = 'none';
    } catch {
      // Navegadores sem suporte à limpeza mantêm a sessão sem efeito após descarte.
    }
  }

  private updateMediaSessionMetadata(title: string): void {
    if (!this.mediaSession || typeof MediaMetadata === 'undefined') return;
    this.mediaSession.metadata = new MediaMetadata({
      title,
      artist: this.course()?.title || 'Curso'
    });
  }

  formatDuration(seconds: number): string {
    if (!seconds) return '0:00';
    const m = Math.floor(seconds / 60);
    const s = seconds % 60;
    return `${m}:${s < 10 ? '0' : ''}${s}`;
  }
}
