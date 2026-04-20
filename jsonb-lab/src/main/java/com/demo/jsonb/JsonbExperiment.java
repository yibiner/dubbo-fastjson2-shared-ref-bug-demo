package com.demo.jsonb;

import com.alibaba.fastjson2.JSONB;
import com.alibaba.fastjson2.JSONReader;
import com.alibaba.fastjson2.JSONWriter;
import com.alibaba.fastjson2.TypeReference;
import com.demo.api.StatusQuery;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 纯 JSONB 实验核心，不依赖 Dubbo。
 * 这里把 writer / reader features 尽量对齐到 Dubbo 3.2.0 的 fastjson2 编解码路径，
 * 用来验证问题到底发生在 JSONB 本身，还是发生在 Dubbo 外层。
 */
public final class JsonbExperiment {

    // 对齐 Dubbo 3.2.0 FastJson2ObjectOutput 的 writer features。
    public static final JSONWriter.Feature[] WRITER_FEATURES = {
            JSONWriter.Feature.WriteClassName,
            JSONWriter.Feature.FieldBased,
            JSONWriter.Feature.ErrorOnNoneSerializable,
            JSONWriter.Feature.ReferenceDetection,
            JSONWriter.Feature.WriteNulls,
            JSONWriter.Feature.NotWriteDefaultValue,
            JSONWriter.Feature.NotWriteHashMapArrayListClassName,
            JSONWriter.Feature.WriteNameAsSymbol
    };

    // 用于验证“去掉 ReferenceDetection 后 bug 会不会消失”。
    public static final JSONWriter.Feature[] WRITER_FEATURES_NO_REFERENCE = {
            JSONWriter.Feature.WriteClassName,
            JSONWriter.Feature.FieldBased,
            JSONWriter.Feature.ErrorOnNoneSerializable,
            JSONWriter.Feature.WriteNulls,
            JSONWriter.Feature.NotWriteDefaultValue,
            JSONWriter.Feature.NotWriteHashMapArrayListClassName,
            JSONWriter.Feature.WriteNameAsSymbol
    };

    // 对齐 Dubbo 3.2.0 FastJson2ObjectInput 的 reader features。
    public static final JSONReader.Feature[] READER_FEATURES = {
            JSONReader.Feature.UseDefaultConstructorAsPossible,
            JSONReader.Feature.ErrorOnNoneSerializable,
            JSONReader.Feature.IgnoreAutoTypeNotMatch,
            JSONReader.Feature.UseNativeObject,
            JSONReader.Feature.FieldBased
    };

    // 用于验证“去掉 UseNativeObject 不是根治方案”。
    public static final JSONReader.Feature[] READER_FEATURES_NO_NATIVE = {
            JSONReader.Feature.UseDefaultConstructorAsPossible,
            JSONReader.Feature.ErrorOnNoneSerializable,
            JSONReader.Feature.IgnoreAutoTypeNotMatch,
            JSONReader.Feature.FieldBased
    };

    // 这里显式传完整泛型 Type，避免把“Dubbo 泛型擦除”误当成唯一根因。
    private static final Type SET_TYPE = new TypeReference<Set<StatusQuery>>() {
    }.getType();

    private static final Type LIST_TYPE = new TypeReference<List<StatusQuery>>() {
    }.getType();

    private static final String[] SNS = {"SN-0001", "SN-0002", "SN-0003", "SN-0004"};

    private JsonbExperiment() {
    }

    public static Set<StatusQuery> buildHashSet(boolean shareCodeSet) {
        return buildSet(new HashSet<StatusQuery>(), shareCodeSet);
    }

    public static Set<StatusQuery> buildLinkedHashSet(boolean shareCodeSet) {
        return buildSet(new LinkedHashSet<StatusQuery>(), shareCodeSet);
    }

    public static List<StatusQuery> buildList(boolean shareCodeSet) {
        Set<String> sharedCodeSet = new LinkedHashSet<String>(baseCodes());
        List<StatusQuery> queryList = new ArrayList<StatusQuery>();
        for (String sn : SNS) {
            queryList.add(new StatusQuery(
                    sn,
                    shareCodeSet ? sharedCodeSet : new LinkedHashSet<String>(sharedCodeSet)
            ));
        }
        return queryList;
    }

    public static ExperimentResult roundTripSet(
            Set<StatusQuery> querySet,
            JSONWriter.Feature[] writerFeatures,
            JSONReader.Feature[] readerFeatures
    ) {
        return roundTrip(querySet, SET_TYPE, writerFeatures, readerFeatures);
    }

    public static ExperimentResult roundTripList(
            List<StatusQuery> queryList,
            JSONWriter.Feature[] writerFeatures,
            JSONReader.Feature[] readerFeatures
    ) {
        return roundTrip(queryList, LIST_TYPE, writerFeatures, readerFeatures);
    }

    // 统一做一次 JSONB 编码再解码，并统计还原后每个 StatusQuery 的字段完整性。
    private static ExperimentResult roundTrip(
            Object source,
            Type targetType,
            JSONWriter.Feature[] writerFeatures,
            JSONReader.Feature[] readerFeatures
    ) {
        byte[] bytes = JSONB.toBytes(source, writerFeatures);
        Object decoded = JSONB.parseObject(bytes, targetType, readerFeatures);

        List<StatusQuery> rows = toRows(decoded);
        List<String> snapshots = new ArrayList<String>();
        int fullCount = 0;
        int nullCount = 0;

        for (StatusQuery row : rows) {
            Set<String> codes = row.getStatusCodeSet();
            int size = codes == null ? -1 : codes.size();
            if (size > 0) {
                fullCount++;
            } else {
                nullCount++;
            }
            snapshots.add(row.getSn() + " -> size=" + size + ", value=" + codes);
        }

        return new ExperimentResult(
                source.getClass().getSimpleName(),
                decoded.getClass().getSimpleName(),
                JSONB.toJSONString(bytes),
                snapshots,
                fullCount,
                nullCount
        );
    }

    @SuppressWarnings("unchecked")
    private static List<StatusQuery> toRows(Object decoded) {
        // 实验同时支持 Set 和 List，先拍平成列表，便于统一做统计和打印。
        if (decoded instanceof Set) {
            return new ArrayList<StatusQuery>((Set<StatusQuery>) decoded);
        }
        if (decoded instanceof List) {
            return (List<StatusQuery>) decoded;
        }
        throw new IllegalArgumentException("Unsupported decoded container: " + decoded.getClass());
    }

    private static Set<StatusQuery> buildSet(Set<StatusQuery> target, boolean shareCodeSet) {
        Set<String> sharedCodeSet = new LinkedHashSet<String>(baseCodes());
        for (String sn : SNS) {
            target.add(new StatusQuery(
                    sn,
                    // true 时所有元素共享同一个子 Set；false 时每个元素单独拷贝一份。
                    shareCodeSet ? sharedCodeSet : new LinkedHashSet<String>(sharedCodeSet)
            ));
        }
        return target;
    }

    private static List<String> baseCodes() {
        return Arrays.asList(
                "code_1", "code_2", "code_3", "code_4", "code_5",
                "code_6", "code_7", "code_8", "code_9"
        );
    }

    /**
     * 把一次实验的输入容器类型、解码后容器类型、JSONB 可视化结果和统计摘要打包起来，
     * 让 main 方法和测试代码都能直接复用。
     */
    public static final class ExperimentResult {

        private final String sourceContainerType;
        private final String decodedContainerType;
        private final String jsonbView;
        private final List<String> rows;
        private final int fullCount;
        private final int nullCount;

        public ExperimentResult(
                String sourceContainerType,
                String decodedContainerType,
                String jsonbView,
                List<String> rows,
                int fullCount,
                int nullCount
        ) {
            this.sourceContainerType = sourceContainerType;
            this.decodedContainerType = decodedContainerType;
            this.jsonbView = jsonbView;
            this.rows = rows;
            this.fullCount = fullCount;
            this.nullCount = nullCount;
        }

        public String getSourceContainerType() {
            return sourceContainerType;
        }

        public String getDecodedContainerType() {
            return decodedContainerType;
        }

        public String getJsonbView() {
            return jsonbView;
        }

        public List<String> getRows() {
            return rows;
        }

        public int getFullCount() {
            return fullCount;
        }

        public int getNullCount() {
            return nullCount;
        }
    }
}
