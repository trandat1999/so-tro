import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { InstallPromptService } from './core/pwa/install-prompt.service';

@Component({
  imports: [RouterOutlet],
  selector: 'app-root',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './app.html',
})
export class App {
  constructor() {
    // Tạo sớm để bắt được eforeinstallprompt, sự kiện này chỉ bắn một lần và có thể rất sớm.
    inject(InstallPromptService);
  }
}
