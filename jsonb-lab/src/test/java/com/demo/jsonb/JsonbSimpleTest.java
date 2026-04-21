package com.demo.jsonb;

import com.alibaba.fastjson2.JSONB;
import com.alibaba.fastjson2.JSONReader;
import com.alibaba.fastjson2.JSONWriter;
import com.alibaba.fastjson2.TypeReference;
import com.demo.api.StatusQuery;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Type;
import java.util.*;
import java.util.stream.Collectors;

public class JsonbSimpleTest {
    // Dubbo 3.2.0 FastJson2ObjectOutput 的真实 writer features
    // https://github.com/apache/dubbo/blob/dubbo-3.2.0/dubbo-serialization/dubbo-serialization-fastjson2/src/main/java/org/apache/dubbo/common/serialize/fastjson2/FastJson2ObjectInput.java
    private static final JSONWriter.Feature[] WRITER_FEATURES = {
            JSONWriter.Feature.WriteClassName,
            JSONWriter.Feature.FieldBased,
            JSONWriter.Feature.ErrorOnNoneSerializable,
            JSONWriter.Feature.ReferenceDetection,
            JSONWriter.Feature.WriteNulls,
            JSONWriter.Feature.NotWriteDefaultValue,
            JSONWriter.Feature.NotWriteHashMapArrayListClassName,
            JSONWriter.Feature.WriteNameAsSymbol
    };

    // Dubbo 3.2.0 FastJson2ObjectInput 的真实 reader features
    private static final JSONReader.Feature[] READER_FEATURES = {
            JSONReader.Feature.UseDefaultConstructorAsPossible,
            JSONReader.Feature.ErrorOnNoneSerializable,
            JSONReader.Feature.IgnoreAutoTypeNotMatch,
            JSONReader.Feature.UseNativeObject,
            JSONReader.Feature.FieldBased
    };

    // 关键:这里传完整泛型 Type,不是裸 Class
    private static final Type TARGET_TYPE =
            new TypeReference<Set<StatusQuery>>() {
            }.getType();

    @Test
    public void simpleTest1() {
        String[] SNS = {"SN-0001", "SN-0002", "SN-0003", "SN-0004"};
        Set<String> codeSet = new HashSet<>(Arrays.asList(
                "code_1", "code_2", "code_3", "code_4", "code_5",
                "code_6", "code_7", "code_8", "code_9"
        ));

        Set<StatusQuery> querySet = Arrays.stream(SNS)
                .map(sn -> new StatusQuery(sn, codeSet))
                .collect(HashSet::new, Set::add, Set::addAll);

        runTest("共享 HashSet", querySet);
    }

    @Test
    public void simpleTest2() {
        String[] SNS = {"SN-0001", "SN-0002", "SN-0003", "SN-0004"};
        Set<String> codeSet = new HashSet<>(Arrays.asList(
                "code_1", "code_2", "code_3", "code_4", "code_5",
                "code_6", "code_7", "code_8", "code_9"
        ));

        Set<StatusQuery> querySet = Arrays.stream(SNS)
                .map(sn -> new StatusQuery(sn, new HashSet<>(codeSet)))
                .collect(HashSet::new, Set::add, Set::addAll);

        runTest("新建 HashSet", querySet);
    }

    private static void runTest(String title, Set<StatusQuery> querySet) {
        byte[] bytes = JSONB.toBytes(querySet, WRITER_FEATURES);
        Set<StatusQuery> back = JSONB.parseObject(bytes, TARGET_TYPE, READER_FEATURES);

        long nullCount = back.stream()
                .filter(q -> q.getStatusCodeSet() == null)
                .count();

        System.out.println("\n=== " + title + " ===");
        System.out.println("wire bytes = " + bytes.length);
        System.out.println("[before]");
        printQueries(querySet);
        System.out.println();

        System.out.println("[JSONB as json]");
        System.out.println(JSONB.toJSONString(bytes));

        System.out.println();
        System.out.println("[after]");
        printQueries(back);
        System.out.println("statusCodeSet null count = " + nullCount + "/" + back.size());
    }

    private static void printQueries(Set<StatusQuery> querySet) {
        querySet.stream()
                .sorted(Comparator.comparing(StatusQuery::getSn))
                .forEach(q -> System.out.printf(
                        "sn=%s, statusCodeSet=%s%n",
                        q.getSn(),
                        formatCodeSet(q.getStatusCodeSet())
                ));
    }

    private static String formatCodeSet(Set<String> statusCodeSet) {
        if (statusCodeSet == null) {
            return "null";
        }

        return "size=" + statusCodeSet.size()
                + ", values=" + statusCodeSet.stream()
                .sorted()
                .collect(Collectors.joining(", ", "[", "]"));
    }
}