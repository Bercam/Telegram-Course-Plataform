export type MediaStatus = 'REMOTE' | 'QUEUED' | 'DOWNLOADING' | 'READY' | 'FAILED' | 'RESTRICTED';

export interface LessonDto {
  id: number;
  title: string;
  durationSeconds: number;
  position: number;
  mediaStatus: MediaStatus;
  completed: boolean;
  progressPercentage: number;
  moduleTitle?: string;
  topicTitle?: string;
  hashtag?: string;
}

export interface LessonDetailDto {
  id: number;
  courseId: number;
  telegramMessageId: number;
  title: string;
  description?: string;
  position: number;
  durationSeconds: number;
  mediaStatus: MediaStatus;
  completed: boolean;
  progressPercentage: number;
  positionSeconds: number;
  moduleTitle?: string;
  topicTitle?: string;
  hashtag?: string;
}

export interface LessonListResponse {
  items: LessonDto[];
  nextCursor?: string | null;
}

export interface MediaStatusResponse {
  lessonId: number;
  status: MediaStatus;
  streamUrl?: string | null;
  mimeType?: string;
  sizeBytes?: number;
  durationSeconds?: number;
  errorMessage?: string | null;
}

export interface LessonProgressResponse {
  lessonId: number;
  positionSeconds: number;
  completed: boolean;
  progressPercentage: number;
  updatedAt: string;
  revision: number;
}

export interface LessonProgressUpdateRequest {
  positionSeconds: number;
  durationSeconds?: number;
  clientSequence?: number;
}
