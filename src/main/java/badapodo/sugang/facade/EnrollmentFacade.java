package badapodo.sugang.facade;

import badapodo.sugang.service.EnrollmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class EnrollmentFacade {

    private final EnrollmentService enrollmentService;

    public void enroll(Long studentId, Long courseId) {
        // 1. 락 없이 검증 수행 (DB 커넥션 점유 시간 단축 및 락 경쟁 감소)
        enrollmentService.validate(studentId, courseId);

        // 2. 분산 락 획득 후 실제 수강 신청 진행 (별도 트랜잭션)
        enrollmentService.enrollWithLock(studentId, courseId);
    }
}
