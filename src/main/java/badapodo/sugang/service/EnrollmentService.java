package badapodo.sugang.service;

import badapodo.sugang.domain.Course;
import badapodo.sugang.domain.Enrollment;
import badapodo.sugang.repository.CourseRepository;
import badapodo.sugang.repository.EnrollmentRepository;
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

    @Transactional
    public void enroll(Long studentId, Long courseId) {
        Course course = courseRepository.findByIdWithPessimisticLock(courseId)
                .orElseThrow(() -> new IllegalArgumentException("강의를 찾을 수 없습니다.")); //todo: 익셉션 처리

        course.enroll();
        log.info("enroll 성공 신청 후 남은 좌석: " + course.getCurrentCount());
        Enrollment enrollment = Enrollment.create(studentId, courseId);
        enrollmentRepository.save(enrollment);
    }

}
