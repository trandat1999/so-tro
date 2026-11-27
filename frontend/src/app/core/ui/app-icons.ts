import { IconDefinition } from '@ant-design/icons-angular';
import {
  AppstoreOutline,
  DeleteOutline,
  EditOutline,
  EyeInvisibleOutline,
  EyeOutline,
  LogoutOutline,
  PlusOutline,
  SettingOutline,
} from '@ant-design/icons-angular/icons';

/**
 * Chỉ đăng ký các icon đang dùng để bundle nhỏ (ng-zorro không tự nạp toàn bộ icon).
 * Dùng thêm icon nào thì import từ '@ant-design/icons-angular/icons' và thêm vào đây.
 */
export const APP_ICONS: IconDefinition[] = [
  AppstoreOutline,
  DeleteOutline,
  EditOutline,
  EyeInvisibleOutline,
  EyeOutline,
  LogoutOutline,
  PlusOutline,
  SettingOutline,
];
