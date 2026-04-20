package com.demo.api;

import java.util.Map;
import java.util.Set;

/**
 * 这个接口模拟文章里的 RPC 边界。
 * consumer 传入一组查询对象，provider 只回传观测结果，方便判断字段是否在反序列化阶段丢失。
 */
public interface QueryService {

    /**
     * 返回值不是业务重点，只是把 provider 端观测到的字段状态回传给 consumer，
     * 这样既能看日志，也能在代码里直接断言“1 满 + 3 null”。
     */
    Map<String, Map<String, Object>> batGetStatus(Set<StatusQuery> querySet);
}
