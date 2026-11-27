import { Room } from './room.models';

export interface FloorGroup {
  floor: number;
  rooms: Room[];
}

/** Nhóm phòng theo tầng (tầng thấp trước), trong mỗi tầng xếp theo mã phòng (101 trước 102, 2 trước 10). */
export function groupRoomsByFloor(rooms: Room[]): FloorGroup[] {
  const byFloor = new Map<number, Room[]>();
  for (const room of rooms) {
    byFloor.set(room.floor, [...(byFloor.get(room.floor) ?? []), room]);
  }
  return [...byFloor.entries()]
    .sort(([a], [b]) => a - b)
    .map(([floor, floorRooms]) => ({
      floor,
      rooms: floorRooms.sort((a, b) => a.code.localeCompare(b.code, 'vi', { numeric: true })),
    }));
}
