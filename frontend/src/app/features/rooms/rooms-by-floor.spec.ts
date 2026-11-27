import { Room } from './room.models';
import { groupRoomsByFloor } from './rooms-by-floor';

function room(id: number, code: string, floor: number): Room {
  return {
    id,
    propertyId: 1,
    code,
    floor,
    area: null,
    basePrice: null,
    status: 'EMPTY',
    note: null,
  };
}

describe('groupRoomsByFloor', () => {
  it('groups by floor ascending and sorts room codes naturally', () => {
    const groups = groupRoomsByFloor([
      room(1, '201', 2),
      room(2, '10', 1),
      room(3, '2', 1),
      room(4, '101', 1),
    ]);

    expect(groups.map((g) => g.floor)).toEqual([1, 2]);
    expect(groups[0].rooms.map((r) => r.code)).toEqual(['2', '10', '101']);
    expect(groups[1].rooms.map((r) => r.code)).toEqual(['201']);
  });

  it('returns no groups when there are no rooms', () => {
    expect(groupRoomsByFloor([])).toEqual([]);
  });
});
