import { HttpErrorResponse } from '@angular/common/http';
import { apiErrorFromBlobError, fileNameFromContentDisposition, saveBlob } from './download';

describe('fileNameFromContentDisposition', () => {
  const FALLBACK = 'khach-thue.csv';

  it('reads a quoted filename', () => {
    expect(
      fileNameFromContentDisposition('attachment; filename="khach-thue-2026-11-27.csv"', FALLBACK),
    ).toBe('khach-thue-2026-11-27.csv');
  });

  it('reads an unquoted filename', () => {
    expect(fileNameFromContentDisposition('attachment; filename=tam-tru.csv', FALLBACK)).toBe(
      'tam-tru.csv',
    );
  });

  it('prefers the UTF-8 encoded filename*', () => {
    expect(
      fileNameFromContentDisposition(
        `attachment; filename="khach-thue.csv"; filename*=UTF-8''kh%C3%A1ch-thu%C3%AA.csv`,
        FALLBACK,
      ),
    ).toBe('khách-thuê.csv');
  });

  it('falls back when the header is missing or has no usable name', () => {
    expect(fileNameFromContentDisposition(null, FALLBACK)).toBe(FALLBACK);
    expect(fileNameFromContentDisposition('attachment', FALLBACK)).toBe(FALLBACK);
    expect(fileNameFromContentDisposition('attachment; filename=""', FALLBACK)).toBe(FALLBACK);
  });

  it('drops directory parts from the name', () => {
    expect(fileNameFromContentDisposition('attachment; filename="../../x.csv"', FALLBACK)).toBe(
      'x.csv',
    );
  });
});

describe('saveBlob', () => {
  it('clicks a temporary download link with the file name and revokes the URL', async () => {
    const blob = new Blob(['a;b'], { type: 'text/csv' });
    const urls = { createObjectURL: vi.fn().mockReturnValue('blob:x'), revokeObjectURL: vi.fn() };
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (
      this: HTMLAnchorElement,
    ) {
      expect(this.download).toBe('khach.csv');
      expect(this.href).toBe('blob:x');
    });

    saveBlob(blob, 'khach.csv', document, urls);

    expect(urls.createObjectURL).toHaveBeenCalledWith(blob);
    expect(click).toHaveBeenCalledTimes(1);
    expect(document.querySelector('a[download]')).toBeNull();
    await vi.waitFor(() => expect(urls.revokeObjectURL).toHaveBeenCalledWith('blob:x'));
    click.mockRestore();
  });
});

describe('apiErrorFromBlobError', () => {
  it('reads the Vietnamese message out of a blob error body', async () => {
    const body = new Blob([
      JSON.stringify({
        code: 'PROPERTY_NOT_FOUND',
        message: 'Không tìm thấy cơ sở',
        fieldErrors: [],
      }),
    ]);
    const error = new HttpErrorResponse({ error: body, status: 404, statusText: 'Not Found' });

    const apiError = await apiErrorFromBlobError(error);

    expect(apiError.code).toBe('PROPERTY_NOT_FOUND');
    expect(apiError.message).toBe('Không tìm thấy cơ sở');
  });

  it('falls back to a generic message when the blob is not JSON', async () => {
    const error = new HttpErrorResponse({
      error: new Blob(['oops']),
      status: 500,
      statusText: 'x',
    });
    const apiError = await apiErrorFromBlobError(error);
    expect(apiError.message).toContain('Hệ thống đang gặp sự cố');
  });
});
