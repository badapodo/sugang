package badapodo.sugang.util;

import badapodo.sugang.domain.CourseTime;
import java.util.List;

/**
 * 30분 단위 비트마스킹 유틸리티
 * 일주일(7일) * 하루(24시간) * 2(30분 단위) = 336비트
 */
public class ScheduleBitmaskUtil {

    public static final int SLOTS_PER_HOUR = 2;
    public static final int SLOTS_PER_DAY = 24 * SLOTS_PER_HOUR; // 48
    public static final int TOTAL_BITS = 7 * SLOTS_PER_DAY; // 336
    public static final int BYTE_ARRAY_SIZE = (TOTAL_BITS + 7) / 8; // 42

    public static List<Integer> getBitIndices(List<CourseTime> courseTimes) {
        java.util.List<Integer> indices = new java.util.ArrayList<>();
        for (CourseTime time : courseTimes) {
            indices.addAll(getBitIndicesForTime(time));
        }
        return indices;
    }

    public static List<Integer> getBitIndicesForTime(CourseTime time) {
        java.util.List<Integer> indices = new java.util.ArrayList<>();
        int dayOffset = (time.getDayOfWeek().getValue() - 1) * SLOTS_PER_DAY;
        
        int startSlot = time.getStartTime().getHour() * SLOTS_PER_HOUR + (time.getStartTime().getMinute() / 30);
        int endSlot = time.getEndTime().getHour() * SLOTS_PER_HOUR + (time.getEndTime().getMinute() / 30);
        
        if (time.getEndTime().getMinute() % 30 == 0 && endSlot > startSlot) {
            // 정각 혹은 30분에 딱 끝나는 경우 해당 슬롯 제외
        } else if (time.getEndTime().getMinute() % 30 != 0) {
            endSlot++; 
        }

        for (int i = startSlot; i < endSlot; i++) {
            int bitIndex = dayOffset + i;
            if (bitIndex < TOTAL_BITS) {
                indices.add(bitIndex);
            }
        }
        return indices;
    }

    /**
     * 두 인덱스 리스트 간에 충돌이 있는지 확인
     */
    public static boolean hasConflict(List<Integer> indices1, List<Integer> indices2) {
        java.util.Set<Integer> set = new java.util.HashSet<>(indices1);
        for (Integer idx : indices2) {
            if (set.contains(idx)) return true;
        }
        return false;
    }
}
