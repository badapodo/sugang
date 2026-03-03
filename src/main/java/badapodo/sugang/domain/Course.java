package badapodo.sugang.domain;

import badapodo.sugang.exception.CapacityExcessException;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Course extends BaseEntity{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;       // 강의명
    private Integer capacity;   // 전체 정원
    private Integer currentCount;   // 현재 신청 인원 (0부터 시작)

    public void enroll() {
        if (currentCount >= capacity) {
            throw new CapacityExcessException();
        }
        this.currentCount++;
    }
}
