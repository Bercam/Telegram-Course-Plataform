import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { LessonListResponse, LessonDetailDto, MediaStatusResponse, LessonProgressResponse, LessonProgressUpdateRequest } from '../models/lesson.model';
import { ContinueLessonDto } from '../models/course.model';

@Injectable({
  providedIn: 'root'
})
export class LessonService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = 'http://127.0.0.1:8080/api/v1';

  listLessons(courseId: number, cursor?: number, size = 0): Observable<LessonListResponse> {
    let url = `${this.baseUrl}/courses/${courseId}/lessons?size=${size}`;
    if (cursor !== undefined) {
      url += `&cursor=${cursor}`;
    }
    return this.http.get<LessonListResponse>(url);
  }

  getLesson(lessonId: number): Observable<LessonDetailDto> {
    return this.http.get<LessonDetailDto>(`${this.baseUrl}/lessons/${lessonId}`);
  }

  getContinueLesson(courseId: number): Observable<ContinueLessonDto | null> {
    return this.http.get<ContinueLessonDto | null>(`${this.baseUrl}/courses/${courseId}/continue`);
  }

  getMediaStatus(lessonId: number): Observable<MediaStatusResponse> {
    return this.http.get<MediaStatusResponse>(`${this.baseUrl}/lessons/${lessonId}/media`);
  }

  requestDownload(lessonId: number): Observable<MediaStatusResponse> {
    return this.http.post<MediaStatusResponse>(`${this.baseUrl}/lessons/${lessonId}/media/download`, {});
  }

  getStreamUrl(lessonId: number): string {
    return `${this.baseUrl}/lessons/${lessonId}/stream`;
  }

  getProgress(lessonId: number): Observable<LessonProgressResponse> {
    return this.http.get<LessonProgressResponse>(`${this.baseUrl}/lessons/${lessonId}/progress`);
  }

  updateProgress(lessonId: number, request: LessonProgressUpdateRequest): Observable<LessonProgressResponse> {
    return this.http.put<LessonProgressResponse>(`${this.baseUrl}/lessons/${lessonId}/progress`, request);
  }

  toggleOffline(lessonId: number, offline = true): Observable<void> {
    return this.http.post<void>(`${this.baseUrl}/lessons/${lessonId}/media/offline?offline=${offline}`, {});
  }
}
