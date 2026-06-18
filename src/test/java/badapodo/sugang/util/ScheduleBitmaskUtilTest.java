package badapodo.sugang.util;

import badapodo.sugang.domain.CourseTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ScheduleBitmaskUtilTest {

    @Test
    @DisplayName("서로 겹치지 않는 시간대는 충돌이 발생하지 않아야 한다")
    void noConflictTest() {
        // 09:00 ~ 10:00
        CourseTime time1 = CourseTime.create(null, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0), "Room A");
        // 10:00 ~ 11:00 (정각 종료/시작은 겹치지 않음)
        CourseTime time2 = CourseTime.create(null, DayOfWeek.MONDAY, LocalTime.of(10, 0), LocalTime.of(11, 0), "Room B");

        List<Integer> indices1 = ScheduleBitmaskUtil.getBitIndices(Collections.singletonList(time1));
        List<Integer> indices2 = ScheduleBitmaskUtil.getBitIndices(Collections.singletonList(time2));

        assertThat(ScheduleBitmaskUtil.hasConflict(indices1, indices2)).isFalse();
    }

    @Test
    @DisplayName("시간이 30분이라도 겹치면 충돌이 발생해야 한다")
    void conflictTest() {
        // 09:00 ~ 10:30
        CourseTime time1 = CourseTime.create(null, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 30), "Room A");
        // 10:00 ~ 11:30
        CourseTime time2 = CourseTime.create(null, DayOfWeek.MONDAY, LocalTime.of(10, 0), LocalTime.of(11, 30), "Room B");

        List<Integer> indices1 = ScheduleBitmaskUtil.getBitIndices(Collections.singletonList(time1));
        List<Integer> indices2 = ScheduleBitmaskUtil.getBitIndices(Collections.singletonList(time2));

        assertThat(ScheduleBitmaskUtil.hasConflict(indices1, indices2)).isTrue();
    }

    @Test
    @DisplayName("다른 요일의 같은 시간대는 충돌이 발생하지 않아야 한다")
    void differentDayTest() {
        CourseTime time1 = CourseTime.create(null, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0), "Room A");
        CourseTime time2 = CourseTime.create(null, DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(10, 0), "Room B");

        List<Integer> indices1 = ScheduleBitmaskUtil.getBitIndices(Collections.singletonList(time1));
        List<Integer> indices2 = ScheduleBitmaskUtil.getBitIndices(Collections.singletonList(time2));

        assertThat(ScheduleBitmaskUtil.hasConflict(indices1, indices2)).isFalse();
    }
}
