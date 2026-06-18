package badapodo.sugang.service;

import badapodo.sugang.domain.Course;
import badapodo.sugang.domain.CourseTime;
import badapodo.sugang.repository.CourseRepository;
import badapodo.sugang.repository.CourseTimeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class SchedulePreWarmTest {

    @Container
    private static final GenericContainer<?> REDIS_CONTAINER = new GenericContainer<>("redis:7-alpine")
            .withExposedPorts(6379);

    static {
        REDIS_CONTAINER.start();
        System.setProperty("spring.data.redis.host", REDIS_CONTAINER.getHost());
        System.setProperty("spring.data.redis.port", REDIS_CONTAINER.getMappedPort(6379).toString());
    }

    @Autowired
    private ScheduleCacheService scheduleCacheService;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private CourseTimeRepository courseTimeRepository;

    @Autowired
    private RedissonClient redissonClient;

    @Test
    @DisplayName("프리워밍 수행 시 모든 강의의 비트마스크가 Redis에 캐싱되어야 한다")
    void preWarmTest() {
        // Given
        Course course = courseRepository.save(Course.builder().title("Prewarm Course").capacity(30).build());
        courseTimeRepository.save(CourseTime.create(course, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0), "Room A"));

        // When
        scheduleCacheService.preWarmCourseCache();

        // Then
        RBucket<List<Integer>> bucket = redissonClient.getBucket("course:schedule:" + course.getId());
        List<Integer> cachedIndices = bucket.get();
        
        assertThat(cachedIndices).isNotEmpty();
        assertThat(cachedIndices).contains(18, 19); // MONDAY 09:00, 09:30 slots
    }
}
