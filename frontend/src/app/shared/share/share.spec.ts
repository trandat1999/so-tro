import { invoiceSharePayload } from './invoice-share';
import { copyText, publicInvoiceUrl, shareLink } from './share';

afterEach(() => {
  delete (document as unknown as Record<string, unknown>)['execCommand'];
});

const PAYLOAD = {
  title: 'Hóa đơn tiền trọ phòng 101',
  text: 'Hóa đơn tiền trọ phòng 101 - Tháng 11/2026.',
  url: 'https://sotro.vn/xem-hoa-don/abc',
};

describe('publicInvoiceUrl', () => {
  it('joins origin and token, tolerating a trailing slash and encoding the token', () => {
    expect(publicInvoiceUrl('https://sotro.vn', 'abc')).toBe('https://sotro.vn/xem-hoa-don/abc');
    expect(publicInvoiceUrl('https://sotro.vn/', 'a b')).toBe('https://sotro.vn/xem-hoa-don/a%20b');
  });
});

describe('shareLink', () => {
  it('uses navigator.share with title, text and url when available', async () => {
    const share = vi.fn().mockResolvedValue(undefined);
    const writeText = vi.fn();

    const result = await shareLink(PAYLOAD, { share, clipboard: { writeText } as never } as never);

    expect(result).toBe('shared');
    expect(share).toHaveBeenCalledWith(PAYLOAD);
    expect(writeText).not.toHaveBeenCalled();
  });

  it('reports cancelled (not an error) when the user closes the share sheet', async () => {
    const share = vi.fn().mockRejectedValue(new DOMException('cancel', 'AbortError'));
    const writeText = vi.fn();

    const result = await shareLink(PAYLOAD, { share, clipboard: { writeText } as never } as never);

    expect(result).toBe('cancelled');
    expect(writeText).not.toHaveBeenCalled();
  });

  it('copies the link when Web Share is unavailable', async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);

    const result = await shareLink(PAYLOAD, { clipboard: { writeText } } as never);

    expect(result).toBe('copied');
    expect(writeText).toHaveBeenCalledWith(PAYLOAD.url);
  });

  it('copies the link when canShare rejects the payload', async () => {
    const share = vi.fn();
    const writeText = vi.fn().mockResolvedValue(undefined);

    const result = await shareLink(PAYLOAD, {
      share,
      canShare: () => false,
      clipboard: { writeText },
    } as never);

    expect(result).toBe('copied');
    expect(share).not.toHaveBeenCalled();
  });

  it('falls back to copying when share fails for another reason', async () => {
    const share = vi.fn().mockRejectedValue(new DOMException('no', 'NotAllowedError'));
    const writeText = vi.fn().mockResolvedValue(undefined);

    const result = await shareLink(PAYLOAD, { share, clipboard: { writeText } } as never);

    expect(result).toBe('copied');
  });

  it('reports failed when nothing can share or copy', async () => {
    const doc = { createElement: () => document.createElement('textarea'), body: document.body };
    const exec = vi.fn().mockReturnValue(false);
    Object.defineProperty(document, 'execCommand', { value: exec, configurable: true });

    const copied = await copyText('x', {} as never, doc as never);

    expect(copied).toBe(false);
  });
});

describe('copyText', () => {
  it('uses the async clipboard when present', async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    expect(await copyText('0123456789', { clipboard: { writeText } } as never)).toBe(true);
    expect(writeText).toHaveBeenCalledWith('0123456789');
  });

  it('falls back to execCommand when the clipboard API rejects', async () => {
    const writeText = vi.fn().mockRejectedValue(new Error('denied'));
    const exec = vi.fn().mockReturnValue(true);
    Object.defineProperty(document, 'execCommand', { value: exec, configurable: true });

    expect(await copyText('abc', { clipboard: { writeText } } as never)).toBe(true);
    expect(exec).toHaveBeenCalledWith('copy');
    expect(document.querySelector('textarea')).toBeNull();
  });
});

describe('invoiceSharePayload', () => {
  const info = { roomCode: '101', period: '2026-11', outstanding: 1437500, carriedOver: false };

  it('mentions the amount still to pay', () => {
    const payload = invoiceSharePayload(info, 'https://x/y');
    expect(payload.title).toBe('Hóa đơn tiền trọ phòng 101');
    expect(payload.text).toBe(
      'Hóa đơn tiền trọ phòng 101 - Tháng 11/2026. Còn phải trả: 1.437.500đ.',
    );
    expect(payload.url).toBe('https://x/y');
  });

  it('omits the amount when paid or carried over', () => {
    expect(invoiceSharePayload({ ...info, outstanding: 0 }, 'u').text).not.toContain(
      'Còn phải trả',
    );
    expect(invoiceSharePayload({ ...info, carriedOver: true }, 'u').text).not.toContain(
      'Còn phải trả',
    );
  });
});
