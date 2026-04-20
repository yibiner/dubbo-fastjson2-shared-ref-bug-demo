# Dubbo + fastjson2 shared-ref bug demo

这个工程是文章《线上 4 个 RPC 参数丢了 3 个字段，到底谁干的》的配套 Java 示例。

它做两件事：

- 用最小的 Dubbo 双进程 demo 复现 `Set<StatusQuery>` 场景下的“1 满 + 3 null”
- 用纯 `JSONB.toBytes` / `JSONB.parseObject` 实验，把根因收敛到 3 个必要条件

## 对应现象

满足下面 3 个条件时，provider 侧会稳定看到经典现象：

1. 外层容器是 `Set<T>`
2. 多个元素共享同一个子对象引用
3. writer 开启 `ReferenceDetection`

在这个工程里，对应的共享字段是 `StatusQuery.statusCodeSet`。

为了让 Dubbo demo 更稳定地跑出和文章一致的现象，consumer 的外层容器固定用了 `HashSet`。`jsonb-lab` 里则保留了 `HashSet` / `LinkedHashSet` / `List` 三组对照。

## 模块说明

- `api`：公共接口与 DTO
- `provider`：Dubbo provider，负责打印收到的参数内容
- `consumer`：Dubbo consumer，分别发送“共享引用”和“独立拷贝”两组请求
- `jsonb-lab`：脱离 Dubbo 的纯 JSONB 实验与自动化测试

## 环境要求

- JDK 8+
- Maven 3.9+，或者直接使用仓库自带的 `./mvnw`

## 快速开始

### 1. 先跑自动化验证

```bash
./mvnw test
```

### 2. 跑纯 JSONB 实验

```bash
./mvnw -pl jsonb-lab exec:java -Dexec.mainClass=com.demo.jsonb.JsonbDirectMain
```

这一步不需要启动 Dubbo，直接能看到：

- `HashSet + 共享引用 + ReferenceDetection` 会复现
- 去掉 `ReferenceDetection` 后恢复正常
- 改成 `List<StatusQuery>` 后恢复正常
- 去掉 `UseNativeObject` 不是根治方案

### 3. 跑 Dubbo 双进程复现

终端 1：

```bash
./mvnw -pl provider spring-boot:run
```

终端 2：

```bash
./mvnw -pl consumer spring-boot:run
```

默认配置下，consumer 在 `consumer/src/main/resources/application.yml` 里通过 Dubbo 的 `reference` 配置直连 provider，并且 URL 上带：

```yaml
dubbo:
  reference:
    com.demo.api.QueryService:
      url: dubbo://127.0.0.1:20880?prefer.serialization=fastjson2,hessian2
```

你会看到两组调用：

- 场景 1：4 个 `StatusQuery` 共享同一个 `statusCodeSet`，provider 端出现“1 满 + 3 null”
- 场景 2：每个 `StatusQuery` 都 `new LinkedHashSet<>(codeSet)`，provider 端恢复成“4 满 + 0 null”

## 切换对照实验

consumer 默认配置如下：

```yaml
dubbo:
  reference:
    com.demo.api.QueryService:
      url: dubbo://127.0.0.1:20880?prefer.serialization=fastjson2,hessian2
```

你可以改成下面几种方式做对照：

- `dubbo://127.0.0.1:20880?serialization=fastjson2`
- `dubbo://127.0.0.1:20880?prefer.serialization=fastjson2`
- `dubbo://127.0.0.1:20880?prefer.serialization=hessian2,fastjson2`
- `dubbo://127.0.0.1:20880`

预期结果和文章一致：

- 只要 wire 最终落到 `fastjson2`，bug 就会复现
- 首位协议是 `hessian2`，bug 就不会复现

