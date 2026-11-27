import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { PropertyApi } from './property.api';
import { Property } from './property.models';

const SELECTED_KEY = 'sotro.currentPropertyId';

/**
 * Danh sách cơ sở của chủ trọ và cơ sở đang chọn (nhớ lại ở lần mở sau).
 * Các màn hình Phòng, Cài đặt... đều làm việc trên cơ sở đang chọn này.
 */
@Injectable({ providedIn: 'root' })
export class CurrentPropertyStore {
  private readonly api = inject(PropertyApi);

  readonly properties = signal<Property[]>([]);
  readonly loaded = signal(false);
  private readonly selectedId = signal<number | null>(readSavedId());

  /** Cơ sở đang chọn; mặc định là cơ sở đầu tiên nếu lựa chọn đã lưu không còn tồn tại. */
  readonly current = computed<Property | null>(() => {
    const list = this.properties();
    return list.find((property) => property.id === this.selectedId()) ?? list[0] ?? null;
  });
  readonly currentId = computed(() => this.current()?.id ?? null);

  constructor() {
    // Đăng xuất thì xóa sạch dữ liệu của chủ trọ trước, tránh lộ sang tài khoản đăng nhập sau.
    const auth = inject(AuthService);
    effect(() => {
      if (!auth.isAuthenticated()) this.reset();
    });
  }

  async load(): Promise<void> {
    const page = await firstValueFrom(this.api.list());
    this.properties.set(page.content);
    this.loaded.set(true);
  }

  select(id: number): void {
    this.selectedId.set(id);
    localStorage.setItem(SELECTED_KEY, String(id));
  }

  private reset(): void {
    this.properties.set([]);
    this.loaded.set(false);
    this.selectedId.set(null);
    localStorage.removeItem(SELECTED_KEY);
  }
}

function readSavedId(): number | null {
  const saved = Number(localStorage.getItem(SELECTED_KEY));
  return Number.isInteger(saved) && saved > 0 ? saved : null;
}
