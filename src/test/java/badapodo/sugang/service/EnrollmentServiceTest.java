package badapodo.sugang.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import badapodo.sugang.config.RedisTestContainerConfig;
import badapodo.sugang.domain.CompletedCourse;
import badapodo.sugang.domain.Course;
import badapodo.sugang.domain.Prerequisite;
import badapodo.sugang.exception.CapacityExcessException;
import badapodo.sugang.exception.PrerequisiteNotMetException;
import badapodo.sugang.domain.Department;
import badapodo.sugang.domain.Student;
import badapodo.sugang.repository.CompletedCourseRepository;
import badapodo.sugang.repository.CourseRepository;
import badapodo.sugang.repository.CourseTimeRepository;
import badapodo.sugang.repository.DepartmentRepository;
import badapodo.sugang.repository.EnrollmentRepository;
import badapodo.sugang.repository.PrerequisiteRepository;
import badapodo.sugang.repository.StudentRepository;
import badapodo.sugang.repository.MemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SpringBootTest
@ActiveProfiles("test")
class EnrollmentServiceTest extends RedisTestContainerConfig {

    @Autowired
    private badapodo.sugang.facade.EnrollmentFacade enrollmentFacade;

    @Autowired
    private EnrollmentService enrollmentService;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private PrerequisiteRepository prerequisiteRepository;

    @Autowired
    private CompletedCourseRepository completedCourseRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private CourseTimeRepository courseTimeRepository;

    @Autowired
    private RedissonClient redissonClient;

    @AfterEach
    void tearDown() {
        enrollmentRepository.deleteAllInBatch();
        courseTimeRepository.deleteAllInBatch();
        prerequisiteRepository.deleteAllInBatch();
        studentRepository.deleteAllInBatch();
        memberRepository.deleteAllInBatch();
        courseRepository.deleteAllInBatch();
        departmentRepository.deleteAllInBatch();
        redissonClient.getKeys().flushall();
    }

    @Test
    @DisplayName("학생을 강의에 등록한다.")
    void enrollCourse() {
        // given
        Department department = departmentRepository.save(new Department("test_dept"));
        badapodo.sugang.domain.Member member = memberRepository.save(
                badapodo.sugang.domain.Member.builder()
                        .email("test_enroll@test.com").password("pass").name("tester")
                        .role(badapodo.sugang.domain.Role.ROLE_USER).build());
        Student student = studentRepository.save(Student.create(member, department));

        Course course = Course.builder()
                .title("test")
                .capacity(1)
                .build();
        Course saved = courseRepository.save(course);

        // when
        enrollmentFacade.enroll(student.getId(), saved.getId());

        // then
        Course updatedCourse = courseRepository.findById(saved.getId()).orElseThrow();
        assertThat(updatedCourse.getCurrentCount()).isEqualTo(1);
        assertThat(enrollmentRepository.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("강의의 정원이 다 차면 수강 신청이 실패한다.")
    void enrollFullCapacity() {
        // given
        Department department = departmentRepository.save(new Department("test_dept"));
        badapodo.sugang.domain.Member member1 = memberRepository.save(
                badapodo.sugang.domain.Member.builder()
                        .email("student1@test.com").password("pass").name("Student1")
                        .role(badapodo.sugang.domain.Role.ROLE_USER).build());
        Student student1 = studentRepository.save(Student.create(member1, department));

        badapodo.sugang.domain.Member member2 = memberRepository.save(
                badapodo.sugang.domain.Member.builder()
                        .email("student2@test.com").password("pass").name("Student2")
                        .role(badapodo.sugang.domain.Role.ROLE_USER).build());
        Student student2 = studentRepository.save(Student.create(member2, department));

        Course course = Course.builder()
                .title("test")
                .capacity(1)
                .build();
        Course saved = courseRepository.save(course);

        // 첫 번째 학생 수강신청 성공
        enrollmentFacade.enroll(student1.getId(), saved.getId());

        // when & then (두 번째 학생부터 실패)
        assertThatThrownBy(() -> enrollmentFacade.enroll(student2.getId(), saved.getId()))
                .isInstanceOf(CapacityExcessException.class);
    }

    @Test
    @DisplayName("선수 과목을 이수하지 않으면 수강 신청이 실패한다.")
    void enrollFailByPrerequisite() {
        // given
        Department csDepartment = new Department("컴퓨터공학과");
        departmentRepository.save(csDepartment);

        badapodo.sugang.domain.Member member = badapodo.sugang.domain.Member.builder()
                .email("test@test.com")
                .password("encoded-pass")
                .name("tester")
                .role(badapodo.sugang.domain.Role.ROLE_USER)
                .build();
        memberRepository.save(member);

        // Student static factory method signature check -> create(Member member,
        // Department department)
        Student student = studentRepository.save(Student.create(member, csDepartment));

        Course preCourse = courseRepository.save(Course.builder().title("pre").capacity(10).build());
        Course course = courseRepository.save(Course.builder().title("target").capacity(10).build());

        prerequisiteRepository.save(Prerequisite.create(course, preCourse, csDepartment));

        // when & then
        assertThatThrownBy(() -> enrollmentFacade.enroll(student.getId(), course.getId()))
                .isInstanceOf(PrerequisiteNotMetException.class);
    }

    @Test
    @DisplayName("선수 과목을 이수했으면 수강 신청에 성공한다.")
    void enrollSuccessWithPrerequisite() {
        // given
        Department csDepartment = new Department("컴퓨터공학과");
        departmentRepository.save(csDepartment);

        badapodo.sugang.domain.Member member = badapodo.sugang.domain.Member.builder()
                .email("test2@test.com")
                .password("encoded-pass")
                .name("tester2")
                .role(badapodo.sugang.domain.Role.ROLE_USER)
                .build();
        memberRepository.save(member);

        Student student = studentRepository.save(Student.create(member, csDepartment));

        Course preCourse = courseRepository.save(Course.builder().title("pre").capacity(10).build());
        Course course = courseRepository.save(Course.builder().title("target").capacity(10).build());

        prerequisiteRepository.save(Prerequisite.create(course, preCourse, csDepartment));

        // 선수과목 이미 이수함 (CompletedCourse 직접 적재)
        completedCourseRepository.save(CompletedCourse.create(student.getId(), preCourse.getId()));

        // when (새로운 강의 수강신청)
        enrollmentFacade.enroll(student.getId(), course.getId());

        // then (수강신청 성공하여 등록내역 1건 생성됨, 선수과목은 별도 테이블에 있으므로)
        assertThat(enrollmentRepository.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("다른 학과의 선수과목 규칙은 본인에게 적용되지 않아 수강 신청에 성공한다.")
    void enrollSuccessBypassPrerequisiteForOtherDepartment() {
        // given
        Department mathDepartment = new Department("수학과");
        departmentRepository.save(mathDepartment);

        Department csDepartment = new Department("컴퓨터공학과");
        departmentRepository.save(csDepartment);

        // 수학과 소속 학생
        badapodo.sugang.domain.Member member = badapodo.sugang.domain.Member.builder()
                .email("test3@test.com")
                .password("encoded-pass")
                .name("tester3")
                .role(badapodo.sugang.domain.Role.ROLE_USER)
                .build();
        memberRepository.save(member);
        Student student = studentRepository.save(Student.create(member, mathDepartment));

        Course preCourse = courseRepository.save(Course.builder().title("pre").capacity(10).build());
        Course course = courseRepository.save(Course.builder().title("target").capacity(10).build());

        // 컴퓨터공학과의 대상이 되는 선수과목 규칙 (수학과 학생은 무관함)
        prerequisiteRepository.save(Prerequisite.create(course, preCourse, csDepartment));

        // when (수학과 학생이 선수과목 없이 바로 target 수강신청)
        enrollmentFacade.enroll(student.getId(), course.getId());

        // then
        assertThat(enrollmentRepository.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("여러 명이 동시에 수강신청을 할 때 요청은 누락되지 않는다.")
    void enrollConcurrentRequests() throws InterruptedException {
        // given
        int capacity = 100;
        int threadCount = 100;

        Department department = departmentRepository.save(new Department("test_dept"));

        Course course = Course.builder()
                .title("test-concurrent")
                .capacity(capacity)
                .build();
        Course saved = courseRepository.save(course);
        Long courseId = saved.getId();

        ExecutorService executorService = Executors.newFixedThreadPool(64);
        CountDownLatch latch = new CountDownLatch(threadCount);

        // 미리 학생 데이터 생성
        java.util.List<Long> studentIds = new java.util.ArrayList<>();
        for (int i = 0; i < threadCount; i++) {
            badapodo.sugang.domain.Member member = memberRepository.save(
                    badapodo.sugang.domain.Member.builder()
                            .email("concurrent" + i + "@test.com").password("pass").name("Student" + i)
                            .role(badapodo.sugang.domain.Role.ROLE_USER).build());
            Student student = studentRepository.save(Student.create(member, department));
            studentIds.add(student.getId());
        }

        // when
        for (int i = 0; i < threadCount; i++) {
            final long studentId = studentIds.get(i);
            executorService.submit(() -> {
                try {
                    enrollmentFacade.enroll(studentId, courseId);
                } catch (Exception e) {
                    // errorCount.getAndIncrement();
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

    @Test
    @DisplayName("수강하려는 강의의 시간이 기존 수강 내역과 겹치면 수강 신청이 실패한다.")
    void enrollFailByTimeConflict() {
        // given
        Department department = departmentRepository.save(new Department("test_dept"));
        badapodo.sugang.domain.Member member = memberRepository.save(
                badapodo.sugang.domain.Member.builder()
                        .email("time_conflict@test.com").password("pass").name("tester")
                        .role(badapodo.sugang.domain.Role.ROLE_USER).build());
        Student student = studentRepository.save(Student.create(member, department));

        Course course1 = courseRepository.save(Course.builder().title("course1").capacity(10).build());
        Course course2 = courseRepository.save(Course.builder().title("course2").capacity(10).build());

        badapodo.sugang.domain.CourseTime time1 = badapodo.sugang.domain.CourseTime.create(course1, java.time.DayOfWeek.MONDAY, java.time.LocalTime.of(9, 0), java.time.LocalTime.of(10, 30), null);

        // Overlapping time on the same day
        badapodo.sugang.domain.CourseTime time2 = badapodo.sugang.domain.CourseTime.create(course2, java.time.DayOfWeek.MONDAY, java.time.LocalTime.of(10, 0), java.time.LocalTime.of(11, 30), null);

        courseTimeRepository.saveAll(java.util.List.of(time1, time2));

        // First enrollment should succeed
        enrollmentFacade.enroll(student.getId(), course1.getId());

        // when & then
        assertThatThrownBy(() -> enrollmentFacade.enroll(student.getId(), course2.getId()))
                .isInstanceOf(badapodo.sugang.exception.TimeConflictException.class);
    }
}