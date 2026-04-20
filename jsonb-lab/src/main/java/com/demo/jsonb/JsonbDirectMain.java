package com.demo.jsonb;

/**
 * 直接在控制台里跑完整实验矩阵，适合手工观察每个变量变化后的结果。
 */
public class JsonbDirectMain {

    public static void main(String[] args) {
        // A-C 先给出基线与容器对照，确认问题可以在纯 JSONB 场景下脱离 Dubbo 复现。
        print(
                "A. HashSet + 共享引用 + ReferenceDetection",
                JsonbExperiment.roundTripSet(
                        JsonbExperiment.buildHashSet(true),
                        JsonbExperiment.WRITER_FEATURES,
                        JsonbExperiment.READER_FEATURES
                )
        );

        print(
                "B. HashSet + 独立副本",
                JsonbExperiment.roundTripSet(
                        JsonbExperiment.buildHashSet(false),
                        JsonbExperiment.WRITER_FEATURES,
                        JsonbExperiment.READER_FEATURES
                )
        );

        print(
                "C. LinkedHashSet + 共享引用",
                JsonbExperiment.roundTripSet(
                        JsonbExperiment.buildLinkedHashSet(true),
                        JsonbExperiment.WRITER_FEATURES,
                        JsonbExperiment.READER_FEATURES
                )
        );

        // D-F 是反向消除实验：依次移除 ReferenceDetection、移除 UseNativeObject、把外层改成 List。
        print(
                "D. HashSet + 共享引用 + 去掉 ReferenceDetection",
                JsonbExperiment.roundTripSet(
                        JsonbExperiment.buildHashSet(true),
                        JsonbExperiment.WRITER_FEATURES_NO_REFERENCE,
                        JsonbExperiment.READER_FEATURES
                )
        );

        print(
                "E. HashSet + 共享引用 + 去掉 UseNativeObject",
                JsonbExperiment.roundTripSet(
                        JsonbExperiment.buildHashSet(true),
                        JsonbExperiment.WRITER_FEATURES,
                        JsonbExperiment.READER_FEATURES_NO_NATIVE
                )
        );

        print(
                "F. List + 共享引用",
                JsonbExperiment.roundTripList(
                        JsonbExperiment.buildList(true),
                        JsonbExperiment.WRITER_FEATURES,
                        JsonbExperiment.READER_FEATURES
                )
        );
    }

    private static void print(String title, JsonbExperiment.ExperimentResult result) {
        System.out.println();
        System.out.println("=== " + title + " ===");
        System.out.println("source container  = " + result.getSourceContainerType());
        System.out.println("decoded container = " + result.getDecodedContainerType());
        System.out.println("jsonb as json     = " + result.getJsonbView());
        for (String row : result.getRows()) {
            System.out.println("  " + row);
        }
        System.out.println("summary           = full=" + result.getFullCount()
                + ", null=" + result.getNullCount());
    }
}
