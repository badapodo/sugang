package badapodo.sugang.repository;

import badapodo.sugang.domain.CourseTime;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CourseTimeRepository extends JpaRepository<CourseTime, Long> {
    List<CourseTime> findByCourseId(Long courseId);
    List<CourseTime> findByCourseIdIn(List<Long> courseIds);
}
