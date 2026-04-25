package badapodo.sugang.service;

import lombok.RequiredArgsConstructor;
import org.redisson.api.RScript;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.ByteArrayCodec;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RedisLuaScriptService {

    private final RedissonClient redissonClient;

    /**
     * 학생 시간표와 강의 시간표를 비교하여 원자적으로 업데이트
     * @return 1 (성공), 0 (충돌)
     */
    public boolean checkAndStoreBitmask(Long studentId, java.util.List<Integer> bitIndices) {
        String key = "student:schedule:" + studentId;
        
        String script = 
            "local studentKey = KEYS[1] " +
            "for i, bitIndex in ipairs(ARGV) do " +
            "  if redis.call('GETBIT', studentKey, bitIndex) == 1 then " +
            "    return 0 " +
            "  end " +
            "end " +
            "for i, bitIndex in ipairs(ARGV) do " +
            "  redis.call('SETBIT', studentKey, bitIndex, 1) " +
            "end " +
            "return 1";

        Long result = redissonClient.getScript(org.redisson.client.codec.StringCodec.INSTANCE).eval(
            RScript.Mode.READ_WRITE,
            script,
            RScript.ReturnType.INTEGER,
            Collections.singletonList((Object) key),
            bitIndices.stream().map(Object::toString).toArray()
        );

        return result != null && result == 1;
    }

    /**
     * DB 실패 시 Redis 비트마스크 복구 (Rollback)
     * AND NOT 연산을 통해 해당 강의 비트 제거
     */
    public void rollbackBitmask(Long studentId, java.util.List<Integer> bitIndices) {
        String key = "student:schedule:" + studentId;

        String script = 
            "local studentKey = KEYS[1] " +
            "for i, bitIndex in ipairs(ARGV) do " +
            "  redis.call('SETBIT', studentKey, bitIndex, 0) " +
            "end " +
            "return 1";

        redissonClient.getScript(org.redisson.client.codec.StringCodec.INSTANCE).eval(
            RScript.Mode.READ_WRITE,
            script,
            RScript.ReturnType.INTEGER,
            Collections.singletonList((Object) key),
            bitIndices.stream().map(Object::toString).toArray()
        );
    }
}
