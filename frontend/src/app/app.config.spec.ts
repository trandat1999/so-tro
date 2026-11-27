import { formatDate } from '@angular/common';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { NzI18nService } from 'ng-zorro-antd/i18n';
import { appConfig } from './app.config';

describe('appConfig (giao diện tiếng Việt)', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: appConfig.providers });
  });

  it('dùng locale tiếng Việt cho Angular', () => {
    expect(TestBed.inject(LOCALE_ID)).toBe('vi');
    const friday = new Date(2026, 10, 27);
    expect(formatDate(friday, 'EEEE', 'vi').toLowerCase()).toBe('thứ sáu');
  });

  it('dùng ngôn ngữ tiếng Việt cho ng-zorro-antd', () => {
    const i18n = TestBed.inject(NzI18nService);
    expect(i18n.getLocale().locale).toBe('vi');
    expect(i18n.getLocale().Pagination?.items_per_page).toBe('/ trang');
  });

  it('dùng locale date-fns tiếng Việt cho các ô chọn ngày', () => {
    const i18n = TestBed.inject(NzI18nService);
    expect(i18n.getDateLocale().code).toBe('vi');
  });
});
