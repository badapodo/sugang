package badapodo.sugang.service;

import badapodo.sugang.aop.DistributedLock;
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
    private final ScheduleCacheService scheduleCacheService;

    public void validate(Long studentId, Long courseId) {
        validateDuplicateEnrollment(studentId, courseId);
        validatePrerequisite(studentId, courseId);
        
        // Redis 비트인덱스를 통한 시간 선점 및 검증
        java.util.List<Integer> bitIndices = scheduleCacheService.getCourseBitIndices(courseId);
        boolean isOccupied = scheduleCacheService.checkAndOccupy(studentId, bitIndices);
        
        if (!isOccupied) {
            throw new badapodo.sugang.exception.TimeConflictException();
        }
    }


    @DistributedLock(key = "#courseId")
    public void enrollWithLock(Long studentId, Long courseId) {
        try {
            Course course = courseRepository.findById(courseId)
                    .orElseThrow(() -> new IllegalArgumentException("강의를 찾을 수 없습니다."));

            course.enroll();
            log.info("강의 Id: " + courseId + " enroll 성공 신청 후 남은 좌석: " + course.getCurrentCount());
            Enrollment enrollment = Enrollment.create(studentId, courseId);
            enrollmentRepository.save(enrollment);
        } catch (Exception e) {
            // DB 저장 실패 시 Redis 비트마스크 복구
            log.error("수강 신청 DB 저장 실패로 인한 Redis 비트마스크 롤백 수행. 학생: {}, 강의: {}", studentId, courseId);
            java.util.List<Integer> bitIndices = scheduleCacheService.getCourseBitIndices(courseId);
            scheduleCacheService.rollback(studentId, bitIndices);
            throw e;
        }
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

    // Removed manual validateTimeConflict in favor of bitmasking
}
