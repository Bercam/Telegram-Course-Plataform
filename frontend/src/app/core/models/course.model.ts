export interface ContinueLessonDto {
  id: number;
  title: string;
  positionSeconds: number;
}

export interface CourseDto {
  id: number;
  title: string;
  description?: string;
  coverUrl?: string | null;
  lessonCount: number;
  completedLessons: number;
  progressPercentage: number;
  syncStatus: 'PENDING' | 'SYNCING' | 'COMPLETED' | 'FAILED' | 'PAUSED';
  continueLesson?: ContinueLessonDto | null;
}

export interface AddCourseRequest {
  telegramChatId: number;
}

export interface SyncStatusDto {
  status: 'PENDING' | 'SYNCING' | 'COMPLETED' | 'FAILED' | 'PAUSED';
  messagesScanned: number;
  lessonsImported: number;
  lastSyncedAt?: string | null;
  error?: string | null;
}

export interface CourseExportDto {
  jobId: string;
  status: 'RUNNING' | 'COMPLETED' | 'FAILED';
  structure: 'NUMBERED' | 'TOPIC_FOLDERS';
  completedLessons: number;
  totalLessons: number;
  errorMessage?: string | null;
  downloadUrl?: string | null;
}