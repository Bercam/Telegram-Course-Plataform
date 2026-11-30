import { Routes } from '@angular/router';
import { CourseListComponent } from './features/course-list/course-list.component';
import { CoursePlayerComponent } from './features/course-player/course-player.component';
import { TelegramConnectComponent } from './features/telegram-connect/telegram-connect.component';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'courses' },
  { path: 'courses', component: CourseListComponent },
  { path: 'courses/:courseId', component: CoursePlayerComponent },
  { path: 'courses/:courseId/lessons/:lessonId', component: CoursePlayerComponent },
  { path: 'connect', component: TelegramConnectComponent },
  { path: '**', redirectTo: 'courses' }
];
