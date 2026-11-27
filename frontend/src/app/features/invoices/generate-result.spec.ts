import { HttpErrorResponse } from '@angular/common/http';
import { extractMissingMeters, summarizeGenerate } from './generate-result';

const EMPTY = {
  created: 0,
  updated: 0,
  skippedPaid: [],
  skippedLaterPeriod: [],
  meterWarnings: [],
};

describe('summarizeGenerate', () => {
  it('reports created and updated counts', () => {
    const summary = summarizeGenerate({ ...EMPTY, created: 3, updated: 2 }, '2026-11');
    expect(summary.headline).toEqual([
      'Đã tạo mới 3 hóa đơn.',
      'Đã cập nhật 2 hóa đơn theo số liệu mới nhất.',
    ]);
    expect(summary.sections).toEqual([]);
  });

  it('lists meter warnings, paid skips and later-period skips as separate sections', () => {
    const summary = summarizeGenerate(
      {
        created: 1,
        updated: 0,
        meterWarnings: ['Phòng 103 chưa có chỉ số điện'],
        skippedPaid: ['Phòng 101: đã có thanh toán nên không tính lại hóa đơn'],
        skippedLaterPeriod: ['Phòng 102: đã có hóa đơn kỳ sau nên không lập lại kỳ 2026-10'],
      },
      '2026-11',
    );
    expect(summary.sections.map((s) => [s.tone, s.items])).toEqual([
      ['warning', ['Phòng 103 chưa có chỉ số điện']],
      ['info', ['Phòng 101: đã có thanh toán nên không tính lại hóa đơn']],
      ['info', ['Phòng 102: đã có hóa đơn kỳ sau nên không lập lại kỳ 2026-10']],
    ]);
  });

  it('explains when nothing was done', () => {
    expect(summarizeGenerate(EMPTY, '2026-11').headline).toEqual([
      'Không có hợp đồng nào cần lập hóa đơn trong tháng 11/2026.',
    ]);
    expect(
      summarizeGenerate({ ...EMPTY, skippedPaid: ['Phòng 1: đã thu'] }, '2026-11').headline,
    ).toEqual(['Không có hóa đơn nào được tạo mới hoặc cập nhật.']);
  });
});

describe('extractMissingMeters', () => {
  function error(body: unknown, status = 409): HttpErrorResponse {
    return new HttpErrorResponse({ status, error: body });
  }

  it('turns the 409 field errors into a list of rooms', () => {
    const missing = extractMissingMeters(
      error({
        code: 'MISSING_METER_READINGS',
        message: 'Có 2 phòng chưa có chỉ số điện nước kỳ 2026-11.',
        fieldErrors: [
          { field: 'rooms[0]', message: 'Phòng 103 chưa có chỉ số điện, nước' },
          { field: 'rooms[1]', message: 'Phòng 104 chưa có chỉ số điện' },
        ],
      }),
    );
    expect(missing?.rooms).toEqual([
      'Phòng 103 chưa có chỉ số điện, nước',
      'Phòng 104 chưa có chỉ số điện',
    ]);
    expect(missing?.message).toContain('2 phòng');
  });

  it('returns null for other errors', () => {
    expect(
      extractMissingMeters(error({ code: 'PERIOD_IN_FUTURE', message: 'x', fieldErrors: [] }, 400)),
    ).toBeNull();
    expect(extractMissingMeters(new Error('boom'))).toBeNull();
  });
});
