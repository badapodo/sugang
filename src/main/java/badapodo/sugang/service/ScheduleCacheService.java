package badapodo.sugang.service;

import badapodo.sugang.domain.CourseTime;
import badapodo.sugang.repository.CourseTimeRepository;
import badapodo.sugang.repository.EnrollmentRepository;
import badapodo.sugang.util.ScheduleBitmaskUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBatch;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ScheduleCacheService {

    private final RedissonClient redissonClient;
    private final CourseTimeRepository courseTimeRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final RedisLuaScriptService redisLuaScriptService;

    private static final String COURSE_KEY_PREFIX = "course:schedule:";
    private static final String STUDENT_KEY_PREFIX = "student:schedule:";

    /**
     * 전체 강의 시간표 프리워밍
     */
    public void preWarmCourseCache() {
        log.info("Starting Course Schedule Cache Pre-warming...");
        List<badapodo.sugang.domain.CourseTime> allTimes = courseTimeRepository.findAll();
        Map<Long, List<badapodo.sugang.domain.CourseTime>> groupedTimes = allTimes.stream()
                .collect(Collectors.groupingBy(ct -> ct.getCourse().getId()));

        RBatch batch = redissonClient.createBatch();
        groupedTimes.forEach((courseId, times) -> {
            List<Integer> bitIndices = ScheduleBitmaskUtil.getBitIndices(times);
            batch.getBucket(COURSE_KEY_PREFIX + courseId).setAsync(bitIndices);
        });
        batch.execute();
        log.info("Successfully pre-warmed cache for {} courses.", groupedTimes.size());
    }

    /**
     * 강의 비트마스크(인덱스 리스트) 조회 (캐시-어사이드)
     */
    public List<Integer> getCourseBitIndices(Long courseId) {
        // 강의 시간 정보는 정적이므로 캐싱 효율이 좋음
        RBucket<List<Integer>> bucket = redissonClient.getBucket(COURSE_KEY_PREFIX + courseId);
        List<Integer> cached = bucket.get();
        if (cached != null) {
            return cached;
        }

        List<CourseTime> times = courseTimeRepository.findAllByCourseId(courseId);
        List<Integer> bitIndices = ScheduleBitmaskUtil.getBitIndices(times);
        bucket.set(bitIndices);
        return bitIndices;
    }

    /**
     * 학생 시간표 충돌 검사 및 점유
     */
    public boolean checkAndOccupy(Long studentId, List<Integer> bitIndices) {
        ensureStudentCacheInitialized(studentId);
        return redisLuaScriptService.checkAndStoreBitmask(studentId, bitIndices);
    }

    public void rollback(Long studentId, List<Integer> bitIndices) {
        redisLuaScriptService.rollbackBitmask(studentId, bitIndices);
    }

    private void ensureStudentCacheInitialized(Long studentId) {
        String key = STUDENT_KEY_PREFIX + studentId;
        RBucket<Object> statusBucket = redissonClient.getBucket(key + ":init");
        if (!statusBucket.isExists()) {
            // DB에서 현재 수강 신청 목록 가져와서 비트마스크 초기화
            List<Long> enrolledCourseIds = enrollmentRepository.findByStudentId(studentId)
                    .stream()
                    .map(e -> e.getCourseId())
                    .collect(Collectors.toList());
            
            org.redisson.api.RBitSet bitSet = redissonClient.getBitSet(key);
            for (Long cId : enrolledCourseIds) {
                List<Integer> indices = getCourseBitIndices(cId);
                for (Integer idx : indices) {
                    bitSet.set(idx, true);
                }
            }
            statusBucket.set(true); // 초기화 완료 표시
        }
    }
}
