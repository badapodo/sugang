package badapodo.sugang.exception;

import static org.springframework.http.HttpStatus.CONFLICT;

public class TimeConflictException extends ApplicationException {

    private static final String MESSAGE = "현재 학기에 이미 신청한 과목입니다.";

    public TimeConflictException() {
        super(MESSAGE);
    }

    @Override
    public int getStatusCode() {
        return CONFLICT.value();
    }
}
