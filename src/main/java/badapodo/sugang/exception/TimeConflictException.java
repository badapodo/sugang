package badapodo.sugang.exception;

public class TimeConflictException extends RuntimeException {
    public TimeConflictException() {
        super("수강하려는 강의의 시간이 기존 수강 내역과 겹칩니다.");
    }

    public TimeConflictException(String message) {
        super(message);
    }
}
