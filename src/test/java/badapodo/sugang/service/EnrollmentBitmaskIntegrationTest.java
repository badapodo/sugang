package badapodo.sugang.service;

import badapodo.sugang.config.RedisTestContainerConfig;
import badapodo.sugang.domain.Course;
import badapodo.sugang.domain.CourseTime;
import badapodo.sugang.domain.Department;
import badapodo.sugang.domain.Member;
import badapodo.sugang.domain.Role;
import badapodo.sugang.domain.Student;
import badapodo.sugang.exception.TimeConflictException;
import badapodo.sugang.repository.CourseRepository;
import badapodo.sugang.repository.CourseTimeRepository;
import badapodo.sugang.repository.DepartmentRepository;
import badapodo.sugang.repository.EnrollmentRepository;
import badapodo.sugang.repository.MemberRepository;
import badapodo.sugang.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.context.ActiveProfiles;

import java.time.DayOfWeek;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
@ActiveProfiles("test")
class EnrollmentBitmaskIntegrationTest extends RedisTestContainerConfig {

    @Autowired
    private EnrollmentService enrollmentService;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private CourseTimeRepository courseTimeRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private MemberRepository memberRepository;

    @SpyBean
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private RedissonClient redissonClient;

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        enrollmentRepository.deleteAllInBatch();
        studentRepository.deleteAllInBatch();
        memberRepository.deleteAllInBatch();
        courseTimeRepository.deleteAllInBatch();
        courseRepository.deleteAllInBatch();
        departmentRepository.deleteAllInBatch();
        redissonClient.getKeys().flushall();
    }

    private Long studentId;
    private Long courseIdA;
    private Long courseIdB;
    private Long courseIdC;

    @BeforeEach
    void setUp() {
        Department dept = departmentRepository.save(new Department("IT"));
        Member member = memberRepository.save(Member.builder()
                .email("test" + System.currentTimeMillis() + "@test.com").password("1234").name("Tester").role(Role.ROLE_USER).build());
        Student student = studentRepository.save(Student.create(member, dept));
        studentId = student.getId();

        // Course A: Mon 09:00 ~ 10:00
        Course courseA = courseRepository.save(Course.builder().title("Course A").capacity(10).build());
        courseIdA = courseA.getId();
        courseTimeRepository.save(CourseTime.create(courseA, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0), "A1"));

        // Course B: Mon 09:30 ~ 10:30 (Conflicts with A)
        Course courseB = courseRepository.save(Course.builder().title("Course B").capacity(10).build());
        courseIdB = courseB.getId();
        courseTimeRepository.save(CourseTime.create(courseB, DayOfWeek.MONDAY, LocalTime.of(9, 30), LocalTime.of(10, 30), "B1"));

        // Course C: Mon 10:00 ~ 11:00 (No conflict with A - Edge Case)
        Course courseC = courseRepository.save(Course.builder().title("Course C").capacity(10).build());
        courseIdC = courseC.getId();
        courseTimeRepository.save(CourseTime.create(courseC, DayOfWeek.MONDAY, LocalTime.of(10, 0), LocalTime.of(11, 0), "C1"));
    }

    @Test
    @DisplayName("시간표가 겹치는 강의 신청 시 TimeConflictException이 발생해야 한다")
    void timeConflictTest() {
        // [Given] Course A 신청 완료
        enrollmentService.validate(studentId, courseIdA);
        enrollmentService.enrollWithLock(studentId, courseIdA);

        // [When & Then] Course B (09:30-10:30) 신청 시도 -> conflict!
        assertThatThrownBy(() -> enrollmentService.validate(studentId, courseIdB))
                .isInstanceOf(TimeConflictException.class);
    }

    @Test
    @DisplayName("단일 시간 경계 (10:00 종료 - 10:00 시작)는 충돌이 발생하지 않아야 한다")
    void edgeCaseTest() {
        // [Given] Course A 신청 완료
        enrollmentService.validate(studentId, courseIdA);
        enrollmentService.enrollWithLock(studentId, courseIdA);

        // [When & Then] Course C (10:00-11:00) 신청 시도 -> Success!
        enrollmentService.validate(studentId, courseIdC);
        enrollmentService.enrollWithLock(studentId, courseIdC);
        
        assertThat(enrollmentRepository.findByStudentId(studentId)).hasSize(2);
    }

    @Test
    @DisplayName("DB 저장 실패 시 Redis 비트마스크가 롤백되어야 한다")
    void rollbackTest() {
        // [Given] Course A 검증 통과 (Redis는 점유됨)
        enrollmentService.validate(studentId, courseIdA);
        
        // DB 저장 시 에러 발생 시뮬레이션
        doThrow(new RuntimeException("DB Error")).when(enrollmentRepository).save(any());

        // [When] 신청 시도 (실패)
        assertThatThrownBy(() -> enrollmentService.enrollWithLock(studentId, courseIdA))
                .isInstanceOf(RuntimeException.class);

        // [Then] Redis가 롤백되었으므로 다시 validate가 성공해야 함
        // (만약 롤백 안 됐으면 validate에서 이미 점유되었다고 나올 것)
        enrollmentService.validate(studentId, courseIdA);
    }
}
