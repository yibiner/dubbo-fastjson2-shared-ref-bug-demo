package com.demo.jsonb;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JsonbExperimentTest {

    // 基线用例：外层 HashSet + 共享引用 + ReferenceDetection，应该稳定复现“1 满 + 3 null”。
    @Test
    void sharedHashSetWithReferenceDetectionShouldReproduceBug() {
        JsonbExperiment.ExperimentResult result = JsonbExperiment.roundTripSet(
                JsonbExperiment.buildHashSet(true),
                JsonbExperiment.WRITER_FEATURES,
                JsonbExperiment.READER_FEATURES
        );

        assertEquals("HashSet", result.getDecodedContainerType());
        assertEquals(1, result.getFullCount());
        assertEquals(3, result.getNullCount());
    }

    // 只去掉 writer 的 ReferenceDetection，验证 bug 会随之消失。
    @Test
    void sharedHashSetWithoutReferenceDetectionShouldStayHealthy() {
        JsonbExperiment.ExperimentResult result = JsonbExperiment.roundTripSet(
                JsonbExperiment.buildHashSet(true),
                JsonbExperiment.WRITER_FEATURES_NO_REFERENCE,
                JsonbExperiment.READER_FEATURES
        );

        assertEquals(4, result.getFullCount());
        assertEquals(0, result.getNullCount());
    }

    // 把外层换成 LinkedHashSet 也依然失败，用来说明“问题不只是 HashSet 一个实现类”。
    @Test
    void sharedLinkedHashSetStillFailsAfterRoundTrip() {
        JsonbExperiment.ExperimentResult result = JsonbExperiment.roundTripSet(
                JsonbExperiment.buildLinkedHashSet(true),
                JsonbExperiment.WRITER_FEATURES,
                JsonbExperiment.READER_FEATURES
        );

        assertEquals("HashSet", result.getDecodedContainerType());
        assertEquals(1, result.getFullCount());
        assertEquals(3, result.getNullCount());
    }

    // 去掉 reader 的 UseNativeObject 后仍然失败，说明它不是触发 bug 的必要条件。
    @Test
    void sharedHashSetWithoutUseNativeObjectStillFails() {
        JsonbExperiment.ExperimentResult result = JsonbExperiment.roundTripSet(
                JsonbExperiment.buildHashSet(true),
                JsonbExperiment.WRITER_FEATURES,
                JsonbExperiment.READER_FEATURES_NO_NATIVE
        );

        assertEquals(1, result.getFullCount());
        assertEquals(3, result.getNullCount());
    }

    // 把外层容器改成 List 后恢复正常，用来证明“外层是 Set”是关键条件之一。
    @Test
    void sharedListShouldStayHealthy() {
        JsonbExperiment.ExperimentResult result = JsonbExperiment.roundTripList(
                JsonbExperiment.buildList(true),
                JsonbExperiment.WRITER_FEATURES,
                JsonbExperiment.READER_FEATURES
        );

        assertEquals(4, result.getFullCount());
        assertEquals(0, result.getNullCount());
    }
}
