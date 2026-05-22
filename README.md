# Dubbo + fastjson2 shared-ref bug demo

这个工程是一个 Java 示例：

- 用最小的 Dubbo 双进程 demo 复现 `Set<StatusQuery>` 场景下的 "1 满 + 3 null"
- 用纯 `JSONB.toBytes` / `JSONB.parseObject` 实验，把根因收敛到 3 个必要条件
- 提供自动化测试和对照实验矩阵，方便验证修复方案

## 问题概述

满足下面 3 个条件时，fastjson2 JSONB 序列化会静默丢字段：

1. 外层容器是 `Set<T>`（非 `List` 的集合）
2. 多个元素共享同一个子对象引用
3. writer 开启 `ReferenceDetection`

在这个工程里，共享的子对象是 `StatusQuery.statusCodeSet`。现象是 consumer 发出 4 个完整的 `StatusQuery`，provider 收到 1 个完整 + 3 个 `statusCodeSet=null`。

**根因不在 Dubbo，不在业务代码，在 fastjson2 的 writer。**

writer 开了 `ReferenceDetection` 后，第一次遇到共享对象时登记路径。但外层是 `HashSet` 时，writer 没有稳定的数组下标可用，登记出的是 `$.statusCodeSet` 这种路径。reader 反序列化时拿到 root（一个 `HashSet`），对 `$.statusCodeSet` 做 `path.eval(root)`，但 `HashSet` 根本没有 `statusCodeSet` 这个属性，于是 resolve 失败，字段变成 null。

修复落在 `ObjectWriterImplCollection#writeJSONB`：对外层是非 `List` 的集合，写元素期间临时关闭 `ReferenceDetection`，改走内联写值。

详见 [fastjson2 PR #7641](https://github.com/alibaba/fastjson2/pull/7641)。

## 模块说明

```
dubbo-fastjson2-shared-ref-bug-demo/
├── api/          公共接口与 DTO（QueryService、StatusQuery）
├── provider/     Dubbo provider，打印收到的参数，验证字段完整性
├── consumer/     Dubbo consumer，分别发送 "共享引用" 和 "独立副本" 两组请求
├── jsonb-lab/    脱离 Dubbo 的纯 JSONB 实验与自动化测试
└── pom.xml       Spring Boot 2.7.18 + Dubbo 3.2.0 + fastjson2 2.0.40
```

## 环境要求

- JDK 8+
- Maven 3.9+，或直接使用仓库自带的 `./mvnw`

## 快速开始

### 1. 先跑自动化测试

```bash
./mvnw test
```

6 个测试用例覆盖了核心实验矩阵：

| 测试 | 验证点 |
|------|--------|
| `sharedHashSetWithReferenceDetectionShouldReproduceBug` | baseline：共享引用 + ReferenceDetection，应复现 1 满 + 3 null |
| `sharedHashSetWithoutReferenceDetectionShouldStayHealthy` | 去掉 ReferenceDetection 后恢复正常 |
| `sharedLinkedHashSetStillFailsAfterRoundTrip` | LinkedHashSet 同样失败 |
| `sharedHashSetWithoutUseNativeObjectStillFails` | UseNativeObject 不是根开关 |
| `sharedListShouldStayHealthy` | 外层改成 List 后正常 |
| `simpleTest1` / `simpleTest2` | 共享 vs 独立副本的快速对照 |

### 2. 跑纯 JSONB 实验（不需要启动 Dubbo）

```bash
./mvnw -pl jsonb-lab exec:java -Dexec.mainClass=com.demo.jsonb.JsonbDirectMain
```

输出 6 组实验（A-F），直接看到：

```
A. HashSet + 共享引用 + ReferenceDetection  → full=1, null=3  ← 复现
B. HashSet + 独立副本                        → full=4, null=0
C. LinkedHashSet + 共享引用                  → full=1, null=3  ← 同样失败
D. HashSet + 共享引用 + 去掉 ReferenceDetection → full=4, null=0
E. HashSet + 共享引用 + 去掉 UseNativeObject    → full=1, null=3  ← 不是根开关
F. List + 共享引用                           → full=4, null=0
```

### 3. 跑 Dubbo 双进程复现

终端 1（先启动 provider）：

```bash
./mvnw -pl provider spring-boot:run
```

终端 2（启动 consumer，自动发起两轮 RPC）：

```bash
./mvnw -pl consumer spring-boot:run
```

consumer 直连 provider，URL 上带 `prefer.serialization=fastjson2,hessian2`，模拟线上 Nacos 注册中心的 metadata merge 路径。

你会看到两组调用：

- 场景 1：4 个 `StatusQuery` 共享同一个 `statusCodeSet`，provider 端出现 "1 满 + 3 null"
- 场景 2：每个 `StatusQuery` 各持独立副本，provider 端 "4 满 + 0 null"

## 切换对照实验

consumer 配置在 `consumer/src/main/resources/application.yml`：

```yaml
dubbo:
  reference:
    com.demo.api.QueryService:
      url: dubbo://127.0.0.1:20880?prefer.serialization=fastjson2,hessian2
```

可以改成以下几种做对照：

| URL query | wire 最终落点 | 是否复现 |
|-----------|--------------|---------|
| 无 | hessian2 | 否 |
| `serialization=fastjson2` | fastjson2 | 是 |
| `prefer.serialization=fastjson2` | fastjson2 | 是 |
| `prefer.serialization=fastjson2,hessian2` | fastjson2 | 是 |
| `prefer.serialization=hessian2,fastjson2` | hessian2 | 否 |

## 排查路径总结

```
线上现象（1 满 + 3 null，无异常）
  → provider 入口已坏（Arthas 确认）
  → invoker URL 选中 fastjson2（CodecSupport + UrlUtils）
  → Nacos metadata 里的 prefer.serialization=fastjson2,hessian2 是源头
  → Dubbo 只是调度员：选序列化实现 + 透传 features
  → 去掉 Dubbo，纯 JSONB 仍复现
  → 根因在 fastjson2 writer：非 List 集合下写出了无法 resolve 的 $ref 路径
  → 修复：ObjectWriterImplCollection#writeJSONB，非 List 集合写元素期间临时关 ReferenceDetection
```

## DTO 细节说明

`StatusQuery` 没有用 Lombok `@Data`，而是手写了 `equals` / `hashCode`，保留全字段参与计算。这是为了贴近原始线上 DTO 使用 `@Data` 的行为。实验已证明 Lombok `@Data` 不是根开关——手动 `equals`/`hashCode` 同样复现。

## 参考资料

- fastjson2 PR：[#7641 - Fix shared reference resolution for non-List collection elements](https://github.com/alibaba/fastjson2/pull/7641)
- Dubbo 3.2.0 源码：[FastJson2ObjectOutput](https://github.com/apache/dubbo/blob/dubbo-3.2.0/dubbo-serialization/dubbo-serialization-fastjson2/src/main/java/org/apache/dubbo/common/serialize/fastjson2/FastJson2ObjectOutput.java)
