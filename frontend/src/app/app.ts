import { Component, signal, viewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterOutlet } from '@angular/router';
import { HeaderComponent } from './features/header/header.component';
import { TelegramModalComponent } from './features/telegram-modal/telegram-modal.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, RouterOutlet, HeaderComponent, TelegramModalComponent],
  templateUrl: './app.html',
  styleUrl: './app.scss'
})
export class App {
  readonly showTelegramModal = signal(false);
  readonly header = viewChild(HeaderComponent);

  onCourseAdded(): void {
    this.header()?.refreshConnection();
  }
}
