package badapodo.sugang.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import badapodo.sugang.domain.Course;
import badapodo.sugang.exception.CapacityExcessException;
import badapodo.sugang.repository.CourseRepository;
import badapodo.sugang.repository.EnrollmentRepository;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SpringBootTest
class EnrollmentServiceTest {

    @Autowired
    private EnrollmentService enrollmentService;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private CourseRepository courseRepository;

    @AfterEach
    void tearDown() {
        enrollmentRepository.deleteAllInBatch();
        courseRepository.deleteAllInBatch();
    }

    @Test
    @DisplayName("학생을 강의에 등록한다.")
    void enrollCourse() {
        // given
        Course course = Course.builder()
                .title("test")
                .capacity(1)
                .build();
        Course saved = courseRepository.save(course);

        // when
        enrollmentService.enroll(1L, saved.getId());

        // then
        Course updatedCourse = courseRepository.findById(saved.getId()).orElseThrow();
        assertThat(updatedCourse.getCurrentCount()).isEqualTo(1);
        assertThat(enrollmentRepository.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("강의의 정원이 다 차면 수강 신청이 실패한다.")
    void enrollFullCapacity() {
        // given
        Course course = Course.builder()
                .title("test")
                .capacity(1)
                .build();
        Course saved = courseRepository.save(course);

        // 첫 번째 학생 수강신청 성공
        enrollmentService.enroll(1L, saved.getId());

        // when & then (두 번째 학생부터 실패)
        assertThatThrownBy(() -> enrollmentService.enroll(2L, saved.getId()))
                .isInstanceOf(CapacityExcessException.class);
    }

    @Test
    @DisplayName("여러 명이 동시에 수강신청을 할 때 요청은 누락되지 않는다.")
    void enrollConcurrentRequests() throws InterruptedException {
        // given
        int capacity = 100;
        int threadCount = 100;

        Course course = Course.builder()
                .title("test-concurrent")
                .capacity(capacity)
                .build();
        Course saved = courseRepository.save(course);
        Long courseId = saved.getId();

        ExecutorService executorService = Executors.newFixedThreadPool(64);
        CountDownLatch latch = new CountDownLatch(threadCount);

        // when
        for (int i = 0; i < threadCount; i++) {
            final long studentId = i;
            executorService.submit(() -> {
                try {
                    enrollmentService.enroll(studentId, courseId);
                } catch (Exception e) {
                    //errorCount.getAndIncrement();
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        executorService.shutdown();

        // then
        Course updatedCourse = courseRepository.findById(courseId).orElseThrow();
        assertThat(updatedCourse.getCurrentCount()).isEqualTo(capacity);
        assertThat(enrollmentRepository.findAll()).hasSize(capacity);
    }
}