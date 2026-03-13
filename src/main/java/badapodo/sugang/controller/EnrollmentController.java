package badapodo.sugang.controller;

import badapodo.sugang.controller.request.EnrollmentRequest;
import badapodo.sugang.security.CustomUserDetails;
import badapodo.sugang.service.EnrollmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/enrollments")
@RequiredArgsConstructor
public class EnrollmentController {

    private final EnrollmentService enrollmentService;

    @PostMapping
    public ResponseEntity<Void> enroll(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody EnrollmentRequest request) {

        Long studentId = userDetails.getMemberId();
        enrollmentService.enroll(studentId, request.getCourseId());

        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
