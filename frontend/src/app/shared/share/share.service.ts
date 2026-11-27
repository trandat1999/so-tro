import { Injectable, inject } from '@angular/core';
import { NzMessageService } from 'ng-zorro-antd/message';
import { SharePayload, ShareResult, copyText, shareLink } from './share';

/** Thông báo nhẹ (toast) cho từng kết quả chia sẻ; người dùng bấm hủy thì không báo gì. */
export function shareResultMessage(
  result: ShareResult,
): { type: 'success' | 'error'; text: string } | null {
  switch (result) {
    case 'copied':
      return { type: 'success', text: 'Đã sao chép đường dẫn, hãy dán vào Zalo để gửi khách' };
    case 'failed':
      return { type: 'error', text: 'Không chia sẻ được. Vui lòng sao chép đường dẫn thủ công.' };
    default:
      return null;
  }
}

/** Chia sẻ và sao chép đường dẫn kèm thông báo tiếng Việt, dùng chung cho trang công khai và trang chủ trọ. */
@Injectable({ providedIn: 'root' })
export class ShareService {
  private readonly message = inject(NzMessageService);

  async share(payload: SharePayload): Promise<ShareResult> {
    const result = await shareLink(payload);
    const info = shareResultMessage(result);
    if (info) this.message[info.type](info.text);
    return result;
  }

  /** Chép một đoạn chữ (đường dẫn, số tài khoản, nội dung chuyển khoản) và báo kết quả. */
  async copy(text: string, successText: string): Promise<boolean> {
    const ok = await copyText(text);
    if (ok) this.message.success(successText);
    else this.message.error('Không sao chép được, vui lòng chép tay.');
    return ok;
  }
}
