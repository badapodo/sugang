package badapodo.sugang.service;

import badapodo.sugang.domain.Course;
import badapodo.sugang.domain.Enrollment;
import badapodo.sugang.exception.AlreadyCompletedCourseException;
import badapodo.sugang.exception.DuplicateEnrollmentException;
import badapodo.sugang.exception.PrerequisiteNotMetException;
import badapodo.sugang.repository.CompletedCourseRepository;
import badapodo.sugang.repository.CourseRepository;
import badapodo.sugang.repository.EnrollmentRepository;
import badapodo.sugang.repository.PrerequisiteRepository;
import badapodo.sugang.repository.StudentRepository;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.time.LocalTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class EnrollmentService {

    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final PrerequisiteRepository prerequisiteRepository;
    private final CompletedCourseRepository completedCourseRepository;
    private final StudentRepository studentRepository;
    private final badapodo.sugang.repository.CourseTimeRepository courseTimeRepository;

    @Transactional
    public void enroll(Long studentId, Long courseId) {
        validateDuplicateEnrollment(studentId, courseId);
        validatePrerequisite(studentId, courseId);
        validateTimeConflict(studentId, courseId);

        Course course = courseRepository.findByIdWithPessimisticLock(courseId)
                .orElseThrow(() -> new IllegalArgumentException("강의를 찾을 수 없습니다.")); // todo: 익셉션 처리

//        Course course = courseRepository.findByIdWithOptimisticLock(courseId)
//                .orElseThrow(() -> new IllegalArgumentException("강의를 찾을 수 없습니다.")); // todo: 익셉션 처리
        course.enroll();
        log.info("강의 Id: " + courseId + " enroll 성공 신청 후 남은 좌석: " + course.getCurrentCount());
        Enrollment enrollment = Enrollment.create(studentId, courseId);
        enrollmentRepository.save(enrollment);
    }

    private void validateDuplicateEnrollment(Long studentId, Long courseId) {
        // 1. 현재 학기에 이미 신청한 과목인지 확인
        if (enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
            throw new DuplicateEnrollmentException();
        }

        // 2. 과거에 이미 수강 완료한 과목인지 확인
        if (completedCourseRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
            throw new AlreadyCompletedCourseException();
        }
    }

    private void validatePrerequisite(Long studentId, Long courseId) {
        Long departmentId = studentRepository.findById(studentId)
                .orElseThrow(() -> new IllegalArgumentException("학생 정보를 찾을 수 없습니다."))
                .getDepartment().getId();

        List<Long> requiredIds = prerequisiteRepository.findPreCourseIdsByCourseIdAndDepartmentId(courseId,
                departmentId);

        if (requiredIds.isEmpty()) {
            return;
        }

        Set<Long> completedIds = completedCourseRepository.findCourseIdsByStudentId(studentId);

        for (Long reqId : requiredIds) {
            if (!completedIds.contains(reqId)) {
                throw new PrerequisiteNotMetException();
            }
        }
    }

    private void validateTimeConflict(Long studentId, Long courseId) {
        List<badapodo.sugang.domain.CourseTime> newCourseTimes = courseTimeRepository.findAllByCourseId(courseId);
        if (newCourseTimes.isEmpty()) {
            return;
        }

        List<Enrollment> enrollments = enrollmentRepository.findByStudentId(studentId);
        if (enrollments.isEmpty()) {
            return;
        }

        List<Long> enrolledCourseIds = enrollments.stream()
                .map(Enrollment::getCourseId)
                .collect(Collectors.toList());

        List<badapodo.sugang.domain.CourseTime> existingCourseTimes = courseTimeRepository.findByCourseIdIn(
                enrolledCourseIds);

        for (badapodo.sugang.domain.CourseTime newTime : newCourseTimes) {
            for (badapodo.sugang.domain.CourseTime existingTime : existingCourseTimes) {
                if (newTime.getDayOfWeek() == existingTime.getDayOfWeek()) {
                    if (isTimeOverlapping(newTime.getStartTime(), newTime.getEndTime(),
                            existingTime.getStartTime(), existingTime.getEndTime())) {
                        throw new badapodo.sugang.exception.TimeConflictException();
                    }
                }
            }
        }
    }

    private boolean isTimeOverlapping(LocalTime start1, LocalTime end1, LocalTime start2, LocalTime end2) {
        return start1.isBefore(end2) && start2.isBefore(end1);
    }
}
