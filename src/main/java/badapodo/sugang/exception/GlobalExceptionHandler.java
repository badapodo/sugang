package badapodo.sugang.exception;

import badapodo.sugang.response.ErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ApplicationException.class)
    public ErrorResponse applicationException(HttpServletResponse response, ApplicationException e) {

        response.setStatus(e.getStatusCode());

        return ErrorResponse. builder()
                .code(String.valueOf(e.getStatusCode()))
                .message(e.getMessage())
                .build();
    }
}
