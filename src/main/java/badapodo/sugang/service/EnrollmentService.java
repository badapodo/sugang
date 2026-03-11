package badapodo.sugang.service;

import badapodo.sugang.domain.Course;
import badapodo.sugang.domain.Enrollment;
import badapodo.sugang.domain.Prerequisite;
import badapodo.sugang.exception.PrerequisiteNotMetException;
import badapodo.sugang.repository.CompletedCourseRepository;
import badapodo.sugang.repository.CourseRepository;
import badapodo.sugang.repository.EnrollmentRepository;
import badapodo.sugang.repository.PrerequisiteRepository;
import badapodo.sugang.repository.StudentRepository;
import java.util.List;
import java.util.Set;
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

    @Transactional
    public void enroll(Long studentId, Long courseId) {
        validatePrerequisite(studentId, courseId);

        Course course = courseRepository.findByIdWithPessimisticLock(courseId)
                .orElseThrow(() -> new IllegalArgumentException("강의를 찾을 수 없습니다.")); // todo: 익셉션 처리

        course.enroll();
        log.info("enroll 성공 신청 후 남은 좌석: " + course.getCurrentCount());
        Enrollment enrollment = Enrollment.create(studentId, courseId);
        enrollmentRepository.save(enrollment);
    }

    private void validatePrerequisite(Long studentId, Long courseId) {
        Long departmentId = studentRepository.findById(studentId)
                .orElseThrow(() -> new IllegalArgumentException("학생 정보를 찾을 수 없습니다."))
                .getDepartment().getId();

        List<Long> requiredIds = prerequisiteRepository.findPreCourseIdsByCourseIdAndDepartmentId(courseId,
                departmentId);

        if (requiredIds.isEmpty())
            return;

        Set<Long> completedIds = completedCourseRepository.findCourseIdsByStudentId(studentId);

        for (Long reqId : requiredIds) {
            if (!completedIds.contains(reqId)) {
                throw new PrerequisiteNotMetException();
            }
        }
    }

}
