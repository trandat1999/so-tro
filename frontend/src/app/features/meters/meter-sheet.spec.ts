import { MeterSheet, MeterSheetItem } from './meter.models';
import {
  MeterCell,
  buildBulkPayload,
  buildFocusOrder,
  buildRows,
  cellConsumption,
  formatReading,
  isPending,
  mapServerErrors,
  nextCellKey,
  parseReading,
  toInputText,
  validateCell,
} from './meter-sheet';

function item(overrides: Partial<MeterSheetItem> = {}): MeterSheetItem {
  return {
    serviceId: 10,
    serviceName: 'Điện',
    serviceType: 'ELECTRIC',
    unit: 'kWh',
    previousValue: 100,
    previousAutoFilled: true,
    currentValue: null,
    replaced: false,
    oldMeterFinalValue: null,
    newMeterStartValue: null,
    consumption: null,
    saved: false,
    ...overrides,
  };
}

function sheetOf(
  ...rooms: { id: number; code: string; floor: number; items: MeterSheetItem[] }[]
): MeterSheet {
  return {
    period: '2026-11',
    rows: rooms.map((room) => ({
      roomId: room.id,
      roomCode: room.code,
      floor: room.floor,
      roomStatus: 'OCCUPIED',
      items: room.items,
    })),
  };
}

function cellOf(overrides: Partial<MeterSheetItem> = {}, edit: Partial<MeterCell> = {}): MeterCell {
  const [row] = buildRows(sheetOf({ id: 1, code: '101', floor: 1, items: [item(overrides)] }));
  return { ...row.cells[0], ...edit };
}

describe('meter value parsing', () => {
  it('accepts comma and dot decimals with at most two fraction digits', () => {
    expect(parseReading('12,5')).toBe(12.5);
    expect(parseReading('12.75')).toBe(12.75);
    expect(parseReading(' 1234 ')).toBe(1234);
    expect(parseReading('')).toBeNull();
  });

  it('rejects malformed numbers', () => {
    expect(parseReading('1,234,5')).toBeNaN();
    expect(parseReading('12,345')).toBeNaN();
    expect(parseReading('-5')).toBeNaN();
    expect(parseReading('abc')).toBeNaN();
  });

  it('shows numbers the Vietnamese way', () => {
    expect(toInputText(12.5)).toBe('12,5');
    expect(toInputText(null)).toBe('');
    expect(formatReading(1234.5)).toBe('1.234,5');
    expect(formatReading('100')).toBe('100');
    expect(formatReading(null)).toBe('');
  });
});

describe('buildRows', () => {
  it('sorts rooms by floor then natural room code and keeps previous values read-only when known', () => {
    const rows = buildRows(
      sheetOf(
        { id: 3, code: '10', floor: 2, items: [item()] },
        { id: 1, code: '2', floor: 2, items: [item()] },
        {
          id: 2,
          code: '101',
          floor: 1,
          items: [item({ previousValue: null, previousAutoFilled: false })],
        },
      ),
    );
    expect(rows.map((row) => row.roomCode)).toEqual(['101', '2', '10']);
    expect(rows[0].cells[0].previousEditable).toBe(true);
    expect(rows[1].cells[0].previousEditable).toBe(false);
    expect(rows[1].cells[0].previous).toBe('100');
  });

  it('restores values that were already saved for the period', () => {
    const cell = cellOf({
      previousAutoFilled: false,
      currentValue: 130.5,
      saved: true,
      replaced: true,
      oldMeterFinalValue: 120,
      newMeterStartValue: 0,
    });
    expect(cell.current).toBe('130,5');
    expect(cell.replaced).toBe(true);
    expect(cell.oldFinal).toBe('120');
    expect(cell.newStart).toBe('0');
    expect(isPending(cell)).toBe(false);
  });
});

describe('validateCell', () => {
  it('ignores rows left empty', () => {
    expect(validateCell(cellOf())).toEqual({});
  });

  it('flags a decreasing reading as a hard error unless the meter was replaced', () => {
    const errors = validateCell(cellOf({}, { current: '90' }));
    expect(errors.current).toContain('nhỏ hơn số cũ');
    expect(validateCell(cellOf({}, { current: '100' }))).toEqual({});
    expect(validateCell(cellOf({}, { current: '130' }))).toEqual({});
  });

  it('requires the initial reading when the room has no previous period', () => {
    const cell = cellOf({ previousValue: null, previousAutoFilled: false }, { current: '5' });
    expect(validateCell(cell).previous).toBeDefined();
    expect(validateCell({ ...cell, previous: '0' })).toEqual({});
  });

  it('requires both replacement readings and checks them against previous and current', () => {
    const base = cellOf({}, { current: '30', replaced: true });
    const missing = validateCell(base);
    expect(missing.oldFinal).toBeDefined();
    expect(missing.newStart).toBeDefined();

    const oldBelowPrevious = validateCell({ ...base, oldFinal: '90', newStart: '0' });
    expect(oldBelowPrevious.oldFinal).toContain('đồng hồ cũ');

    const newAboveCurrent = validateCell({ ...base, oldFinal: '150', newStart: '40' });
    expect(newAboveCurrent.newStart).toContain('đồng hồ mới');

    expect(validateCell({ ...base, oldFinal: '150', newStart: '0' })).toEqual({});
  });

  it('rejects malformed text and blocks a replaced meter without a current value', () => {
    expect(validateCell(cellOf({}, { current: '1,2,3' })).current).toContain('không hợp lệ');
    expect(validateCell(cellOf({}, { replaced: true })).current).toBeDefined();
  });
});

describe('cellConsumption', () => {
  it('computes usage for a normal reading', () => {
    expect(cellConsumption(cellOf({}, { current: '125,5' }))).toBe(25.5);
  });

  it('adds the old and new meter segments when replaced', () => {
    const cell = cellOf({}, { current: '30', replaced: true, oldFinal: '150', newStart: '0' });
    expect(cellConsumption(cell)).toBe(80);
  });

  it('is null when the row is empty or invalid', () => {
    expect(cellConsumption(cellOf())).toBeNull();
    expect(cellConsumption(cellOf({}, { current: '90' }))).toBeNull();
  });
});

describe('buildBulkPayload', () => {
  const rows = buildRows(
    sheetOf(
      {
        id: 1,
        code: '101',
        floor: 1,
        items: [
          item({ serviceId: 10 }),
          item({
            serviceId: 20,
            serviceName: 'Nước',
            serviceType: 'WATER',
            unit: 'm³',
            previousValue: 5,
          }),
        ],
      },
      {
        id: 2,
        code: '102',
        floor: 1,
        items: [
          item({ serviceId: 10, previousValue: null, previousAutoFilled: false }),
          item({ serviceId: 20, serviceName: 'Nước', serviceType: 'WATER', previousValue: 7 }),
        ],
      },
    ),
  );

  function withEdits(edits: Record<string, Partial<MeterCell>>) {
    return rows.map((row) => ({
      ...row,
      cells: row.cells.map((cell) => ({ ...cell, ...edits[cell.key] })),
    }));
  }

  it('sends only edited cells, in order, and never the auto-filled previous value', () => {
    const { request, keys } = buildBulkPayload(
      7,
      '2026-11',
      withEdits({ '1:10': { current: '130' }, '2:20': { current: '9,5' } }),
      false,
    );
    expect(keys).toEqual(['1:10', '2:20']);
    expect(request).toEqual({
      propertyId: 7,
      period: '2026-11',
      confirmWarnings: false,
      items: [
        { roomId: 1, serviceId: 10, currentValue: 130 },
        { roomId: 2, serviceId: 20, currentValue: 9.5 },
      ],
    });
  });

  it('sends the typed initial reading when the room has no previous period', () => {
    const { request } = buildBulkPayload(
      7,
      '2026-11',
      withEdits({ '2:10': { previous: '0', current: '12' } }),
      true,
    );
    expect(request.confirmWarnings).toBe(true);
    expect(request.items).toEqual([
      { roomId: 2, serviceId: 10, currentValue: 12, previousValue: 0 },
    ]);
  });

  it('sends the replacement readings only when "thay đồng hồ" is ticked', () => {
    const { request } = buildBulkPayload(
      7,
      '2026-11',
      withEdits({ '1:10': { current: '30', replaced: true, oldFinal: '150', newStart: '0' } }),
      false,
    );
    expect(request.items).toEqual([
      {
        roomId: 1,
        serviceId: 10,
        currentValue: 30,
        meterReplaced: true,
        oldMeterFinalValue: 150,
        newMeterStartValue: 0,
      },
    ]);

    const untouched = buildBulkPayload(
      7,
      '2026-11',
      withEdits({ '1:10': { current: '130', replaced: false, oldFinal: '150', newStart: '0' } }),
      false,
    );
    expect(untouched.request.items).toEqual([{ roomId: 1, serviceId: 10, currentValue: 130 }]);
  });

  it('skips rows left empty and cells that were saved and not changed', () => {
    expect(buildBulkPayload(7, '2026-11', rows, false).request.items).toEqual([]);
    const savedRows = buildRows(
      sheetOf({ id: 1, code: '101', floor: 1, items: [item({ currentValue: 120, saved: true })] }),
    );
    expect(buildBulkPayload(7, '2026-11', savedRows, false).request.items).toEqual([]);
  });
});

describe('mapServerErrors', () => {
  it('maps items[i].field errors to the matching cell and input', () => {
    const mapped = mapServerErrors(
      ['1:10', '2:20'],
      [
        { field: 'items[1].currentValue', message: 'Chỉ số mới nhỏ hơn chỉ số cũ' },
        { field: 'items[0].oldMeterFinalValue', message: 'Chỉ số cuối đồng hồ cũ sai' },
        { field: 'items[0].roomId', message: 'Phòng không thuộc cơ sở này' },
      ],
    );
    expect(mapped.byCell).toEqual({
      '2:20': { current: 'Chỉ số mới nhỏ hơn chỉ số cũ' },
      '1:10': { oldFinal: 'Chỉ số cuối đồng hồ cũ sai', cell: 'Phòng không thuộc cơ sở này' },
    });
    expect(mapped.general).toEqual([]);
  });

  it('keeps unmatched errors as general messages', () => {
    const mapped = mapServerErrors(
      ['1:10'],
      [
        { field: 'period', message: 'Kỳ phải có dạng YYYY-MM' },
        { field: 'items[5].currentValue', message: 'Không có ô này' },
      ],
    );
    expect(mapped.byCell).toEqual({});
    expect(mapped.general).toEqual(['Kỳ phải có dạng YYYY-MM', 'Không có ô này']);
  });
});

describe('keyboard navigation', () => {
  const rows = buildRows(
    sheetOf(
      { id: 1, code: '101', floor: 1, items: [item({ serviceId: 10 }), item({ serviceId: 20 })] },
      { id: 2, code: '102', floor: 1, items: [item({ serviceId: 10 }), item({ serviceId: 20 })] },
    ),
  );

  it('walks every room for one service before moving to the next service', () => {
    expect(buildFocusOrder(rows)).toEqual(['1:10', '2:10', '1:20', '2:20']);
  });

  it('returns the next cell and null after the last one', () => {
    const order = buildFocusOrder(rows);
    expect(nextCellKey(order, '1:10')).toBe('2:10');
    expect(nextCellKey(order, '2:10')).toBe('1:20');
    expect(nextCellKey(order, '2:20')).toBeNull();
    expect(nextCellKey(order, 'unknown')).toBeNull();
  });
});
