package com.demo.consumer.runner;

import com.demo.api.QueryService;
import com.demo.api.StatusQuery;
import org.apache.dubbo.config.annotation.DubboReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * 应用启动后自动发起两轮 RPC：
 * 第一轮让 4 个元素共享同一个子 Set 以复现问题，第二轮给每个元素单独拷贝一份作为对照组。
 */
@Component
public class ConsumerRunner implements CommandLineRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConsumerRunner.class);

    private static final String[] SNS = {"SN-0001", "SN-0002", "SN-0003", "SN-0004"};

    @DubboReference
    private QueryService queryService;

    @Override
    public void run(String... args) throws Exception {
        runCase("场景 1：4 个 StatusQuery 共享同一个 Set<String>（触发 bug）", true);
        Thread.sleep(500L);
        runCase("场景 2：每个 StatusQuery 持有独立副本（不触发 bug）", false);
    }

    private void runCase(String title, boolean shareCodeSet) {
        LOGGER.info("");
        LOGGER.info("=== {} ===", title);

        Set<String> codeSet = new LinkedHashSet<>(Arrays.asList(
                "code_1", "code_2", "code_3", "code_4", "code_5",
                "code_6", "code_7", "code_8", "code_9"
        ));

        // 外层容器故意使用 HashSet，配合共享引用更稳定地对齐文章里的复现条件。
        Set<StatusQuery> querySet = Arrays.stream(SNS)
                .map(sn -> new StatusQuery(
                        sn,
                        // true 时 4 个元素指向同一个 Set 实例；false 时每个元素各持有一份副本。
                        shareCodeSet ? codeSet : new LinkedHashSet<>(codeSet)
                ))
                .collect(HashSet::new, Set::add, Set::addAll);

        LOGGER.info("[CONSUMER] 发送前 querySet@{}", Integer.toHexString(System.identityHashCode(querySet)));
        for (StatusQuery query : querySet) {
            Set<String> codes = query.getStatusCodeSet();
            LOGGER.info(
                    "  sn={} codeSet@{} size={}",
                    query.getSn(),
                    Integer.toHexString(System.identityHashCode(codes)),
                    codes.size()
            );
        }

        try {
            Map<String, Map<String, Object>> response = queryService.batGetStatus(querySet);
            LOGGER.info("[CONSUMER] RPC 返回: {}", response);
        } catch (Throwable throwable) {
            LOGGER.error("[CONSUMER] RPC 异常", throwable);
        }
    }
}
