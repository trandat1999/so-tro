import { Injectable, computed, signal } from '@angular/core';

/** Sự kiện `beforeinstallprompt` của Chrome/Android (chưa có trong kiểu chuẩn của TypeScript). */
export interface BeforeInstallPromptEvent extends Event {
  prompt(): Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
}

const DISMISSED_KEY = 'sotro.installPromptDismissedAt';
/** Người dùng bấm "Để sau" thì không hỏi lại trong 30 ngày. */
export const DISMISS_DAYS = 30;
const DAY_MS = 24 * 60 * 60 * 1000;

/**
 * Gợi ý "Cài đặt ứng dụng" (Thêm vào màn hình chính) trên Android. Trình duyệt chỉ bắn
 * `beforeinstallprompt` một lần và có thể rất sớm, nên service phải được tạo ngay khi app khởi động.
 */
@Injectable({ providedIn: 'root' })
export class InstallPromptService {
  private readonly deferred = signal<BeforeInstallPromptEvent | null>(null);
  private readonly dismissed = signal(isRecentlyDismissed());

  /** Hiện banner khi trình duyệt cho phép cài và người dùng chưa từ chối gần đây. */
  readonly canInstall = computed(() => this.deferred() !== null && !this.dismissed());

  constructor() {
    if (typeof window === 'undefined') return;
    window.addEventListener('beforeinstallprompt', (event) => {
      // Chặn thanh gợi ý mặc định của trình duyệt, ta tự hiện banner của mình.
      event.preventDefault();
      this.deferred.set(event as BeforeInstallPromptEvent);
    });
    window.addEventListener('appinstalled', () => this.deferred.set(null));
  }

  /** Mở hộp thoại cài đặt của hệ điều hành. */
  async install(): Promise<void> {
    const event = this.deferred();
    if (!event) return;
    // Sự kiện chỉ dùng được một lần, dù người dùng đồng ý hay không.
    this.deferred.set(null);
    await event.prompt();
    await event.userChoice;
  }

  /** "Để sau": ẩn banner và nhớ lựa chọn trong 30 ngày. */
  dismiss(): void {
    this.dismissed.set(true);
    try {
      localStorage.setItem(DISMISSED_KEY, String(Date.now()));
    } catch {
      // Không lưu được (chế độ riêng tư): banner chỉ ẩn trong phiên này.
    }
  }
}

function isRecentlyDismissed(now: number = Date.now()): boolean {
  try {
    const saved = Number(localStorage.getItem(DISMISSED_KEY));
    return Number.isFinite(saved) && saved > 0 && now - saved < DISMISS_DAYS * DAY_MS;
  } catch {
    return false;
  }
}
