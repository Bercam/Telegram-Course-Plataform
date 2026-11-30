import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { CourseDto, AddCourseRequest, SyncStatusDto, CourseExportDto } from '../models/course.model';
import { ChatListResponse } from '../models/telegram.model';

@Injectable({
  providedIn: 'root'
})
export class CourseService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = 'http://127.0.0.1:8080/api/v1/courses';

  listCourses(): Observable<ChatListResponse<CourseDto>> {
    return this.http.get<ChatListResponse<CourseDto>>(this.baseUrl);
  }

  addCourse(request: AddCourseRequest): Observable<CourseDto> {
    return this.http.post<CourseDto>(this.baseUrl, request);
  }

  getCourse(courseId: number): Observable<CourseDto> {
    return this.http.get<CourseDto>(`${this.baseUrl}/${courseId}`);
  }

  deleteCourse(courseId: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${courseId}`);
  }

  triggerSync(courseId: number): Observable<SyncStatusDto> {
    return this.http.post<SyncStatusDto>(`${this.baseUrl}/${courseId}/sync`, {});
  }

  startCourseExport(courseId: number, structure: 'NUMBERED' | 'TOPIC_FOLDERS'): Observable<CourseExportDto> {
    return this.http.post<CourseExportDto>(`${this.baseUrl}/${courseId}/exports`, { structure });
  }

  getCourseExport(jobId: string): Observable<CourseExportDto> {
    return this.http.get<CourseExportDto>(`${this.baseUrl}/exports/${jobId}`);
  }

  getCourseExportDownloadUrl(jobId: string): string {
    return `${this.baseUrl}/exports/${jobId}/download`;
  }
  getSyncStatus(courseId: number): Observable<SyncStatusDto> {
    return this.http.get<SyncStatusDto>(`${this.baseUrl}/${courseId}/sync-status`);
  }
}
