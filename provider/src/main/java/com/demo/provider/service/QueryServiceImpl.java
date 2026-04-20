package com.demo.provider.service;

import com.demo.api.QueryService;
import com.demo.api.StatusQuery;
import org.apache.dubbo.config.annotation.DubboService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * provider 侧不做真实业务，只负责把反序列化后的对象图“看清楚”。
 * 这样既能在日志里看到字段是否变 null，也能把观测结果回传给 consumer。
 */
@DubboService
public class QueryServiceImpl implements QueryService {

    private static final Logger LOGGER = LoggerFactory.getLogger(QueryServiceImpl.class);

    @Override
    public Map<String, Map<String, Object>> batGetStatus(Set<StatusQuery> querySet) {
        int size = querySet == null ? 0 : querySet.size();
        LOGGER.info("[PROVIDER] 收到 {} 个 StatusQuery", size);

        Map<String, Map<String, Object>> result = new LinkedHashMap<>();
        // 这里用 identityHashCode 统计“同一个 Set 实例”是否被多个元素共享，不能用 equals/hashCode。
        Map<Integer, Integer> codeSetIdentities = new LinkedHashMap<>();

        int index = 0;
        int fullCount = 0;
        int nullCount = 0;

        if (querySet != null) {
            for (StatusQuery query : querySet) {
                Set<String> codes = query.getStatusCodeSet();
                int codeSize = codes == null ? -1 : codes.size();
                if (codeSize > 0) {
                    fullCount++;
                    codeSetIdentities.merge(System.identityHashCode(codes), 1, Integer::sum);
                } else {
                    nullCount++;
                }

                LOGGER.info(
                        "  [{}] sn={} codeSet@{} size={}",
                        index++,
                        query.getSn(),
                        codes == null ? "null" : Integer.toHexString(System.identityHashCode(codes)),
                        codeSize
                );

                // 返回值只承载观测信息，方便 consumer 在日志之外再做一次程序化比对。
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("statusCodeSize", codeSize);
                row.put("statusCodeNull", codes == null);
                result.put(query.getSn(), row);
            }
        }

        LOGGER.info(
                "[PROVIDER] 结果统计: 完整={}, 空/null={}, 不同 Set 实例数={}",
                fullCount,
                nullCount,
                codeSetIdentities.size()
        );

        return result;
    }
}
