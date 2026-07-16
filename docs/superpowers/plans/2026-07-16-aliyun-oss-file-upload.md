# 阿里云 OSS 文件上传模块 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现受 JWT 保护的 `POST /api/files`，校验单张图片并上传到阿里云 OSS，返回公共读稳定 URL，同时修复当前 `entity → pojo` 重构后的 MyBatis 别名配置。

**Architecture:** Controller 只接收 multipart 请求；FileStorageService 负责文件验证、对象 Key 和响应；ObjectStorageGateway 隔离阿里云 OSS V2 SDK。真实凭据只从环境变量进入 OssProperties，测试通过模拟 Gateway 和无权限虚拟配置运行。

**Tech Stack:** Java 21、Spring Boot 3.5.16、Spring Security、Jakarta Validation、阿里云 `alibabacloud-oss-v2:0.5.0`、JUnit 5、Mockito、MockMvc、Maven。

## Global Constraints

- 接口固定为 `POST /api/files`，请求为 `multipart/form-data`，参数为必填 `file` 和默认 `work` 的可选 `scene`。
- scene 仅允许 `work`、`practice`、`post`、`chat`、`assignment`、`avatar`。
- 文件内容最大 10MB；Spring 限制为单文件 10MB、单请求 11MB。
- 类型映射固定为 `.jpg/.jpeg → image/jpeg`、`.png → image/png`、`.webp → image/webp`。
- 对象 Key 固定为 `{scene}/{yyyy}/{MM}/{dd}/{uuid}.{extension}`。
- OSS 固定非敏感参数：Region `cn-shanghai`、Endpoint `oss-cn-shanghai.aliyuncs.com`、Bucket `2026summer`、公共地址 `https://2026summer.oss-cn-shanghai.aliyuncs.com/`。
- AccessKey ID/Secret 只从 `ALIYUN_OSS_ACCESS_KEY_ID`、`ALIYUN_OSS_ACCESS_KEY_SECRET` 读取，不得写入源码、YAML、测试、日志、提交或报告。
- 成功响应固定为 `{code:0,message:"ok",data:{url,name,size,contentType}}`。
- 校验错误返回 HTTP 400；未认证返回 HTTP 401；OSS/IO 失败返回 HTTP 500。
- 不实现本地回退、多文件、压缩、裁剪、签名 URL 或其他业务模块。
- 用户当前工作区包含未提交的 `entity → pojo` 重构。执行时必须把这组改动作为不提交的测试基线复制到隔离 worktree；任务提交不得代替、吞并或重写用户改动。

---

## File Structure

- Modify: `backend/pom.xml` — 增加 OSS V2 SDK依赖和版本属性。
- Modify: `backend/src/main/resources/application.yml` — 修复 pojo 别名，增加 multipart 与 OSS 环境占位符。
- Modify: `backend/src/test/resources/application-test.yml` — 修复 pojo 别名并提供无权限虚拟 OSS 配置。
- Create: `backend/src/main/java/com/onestroke/onestroke/config/OssProperties.java` — 强类型 OSS 配置。
- Create: `backend/src/main/java/com/onestroke/onestroke/config/OssClientConfig.java` — 创建并关闭 OSSClient 与 Clock。
- Create: `backend/src/main/java/com/onestroke/onestroke/storage/ObjectStorageGateway.java` — 对象存储端口。
- Create: `backend/src/main/java/com/onestroke/onestroke/storage/AliyunOssObjectStorageGateway.java` — OSS V2 适配器。
- Create: `backend/src/main/java/com/onestroke/onestroke/service/FileStorageService.java` — 文件上传业务接口。
- Create: `backend/src/main/java/com/onestroke/onestroke/service/impl/FileStorageServiceImpl.java` — 文件校验、Key、URL、异常转换。
- Create: `backend/src/main/java/com/onestroke/onestroke/controller/FileController.java` — `/api/files` multipart 入口。
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/FileUploadVo.java` — 响应数据。
- Create: `backend/src/test/java/com/onestroke/onestroke/storage/AliyunOssObjectStorageGatewayTest.java` — SDK 请求映射测试。
- Create: `backend/src/test/java/com/onestroke/onestroke/service/FileStorageServiceImplTest.java` — 业务验证测试。
- Create: `backend/src/test/java/com/onestroke/onestroke/FileUploadIntegrationTests.java` — MockMvc 与 Security 集成测试。
- Create: `backend/src/test/java/com/onestroke/onestroke/OssLiveSmokeTest.java` — 有环境变量时才执行的真实上传/访问/删除测试。
- Modify: `README.md` — 记录 OSS 环境变量和 PowerShell 启动方式。
- Modify: `docs/backend/一笔一划接口文档-V1.0.md` — 将文件上传状态更新为已实现。
- Modify: `docs/backend/postman/文件上传接口.postman_collection.json` — 移除待实现标记。
- Modify: `scripts/postman/generate_collections.py` — 将文件上传 Collection 定义切换为已实现。
- Modify: `scripts/postman/validate_collections.py` — 更新为 18 个实现映射和 24 个待实现标记。
- Modify: `scripts/postman/test_collection_contracts.py` — 覆盖文件上传已实现状态。

### Task 1: 恢复 pojo 重构后的测试基线

**Files:**
- Modify: `backend/src/main/resources/application.yml`
- Modify: `backend/src/test/resources/application-test.yml`

**Interfaces:**
- Consumes: 用户已完成但未提交的 `com.onestroke.onestroke.pojo` 包迁移。
- Produces: MyBatis 能解析 `Checkin`、`User` 等短类型别名的后端基线。

- [ ] **Step 1: 记录当前失败**

Run: `mvn test`

Expected: FAIL，根因包含 `Could not resolve type alias 'Checkin'` 和旧别名包 `com.onestroke.onestroke.entity`。

- [ ] **Step 2: 修改两个 profile 的别名包**

两个 YAML 均使用：

```yaml
mybatis:
  type-aliases-package: com.onestroke.onestroke.pojo
```

- [ ] **Step 3: 验证基线恢复**

Run: `mvn test`

Expected: PASS，现有 5 个测试 0 failures、0 errors。

- [ ] **Step 4: 提交配置修复**

```powershell
git add backend/src/main/resources/application.yml backend/src/test/resources/application-test.yml
git commit -m "fix: align MyBatis aliases with pojo package"
```

### Task 2: OSS 配置与 Gateway

**Files:**
- Modify: `backend/pom.xml`
- Modify: `backend/src/main/resources/application.yml`
- Modify: `backend/src/test/resources/application-test.yml`
- Create: `backend/src/main/java/com/onestroke/onestroke/config/OssProperties.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/config/OssClientConfig.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/storage/ObjectStorageGateway.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/storage/AliyunOssObjectStorageGateway.java`
- Test: `backend/src/test/java/com/onestroke/onestroke/storage/AliyunOssObjectStorageGatewayTest.java`

**Interfaces:**
- Produces: `void put(String objectKey, InputStream inputStream)`、`void delete(String objectKey)`；Gateway 内部固定使用配置的 Bucket。

- [ ] **Step 1: 添加依赖并写失败的 Gateway 测试**

POM 添加：

```xml
<aliyun-oss-v2.version>0.5.0</aliyun-oss-v2.version>
...
<dependency>
    <groupId>com.aliyun</groupId>
    <artifactId>alibabacloud-oss-v2</artifactId>
    <version>${aliyun-oss-v2.version}</version>
</dependency>
```

测试使用 mock `OSSClient` 和 ArgumentCaptor，断言：

```java
gateway.put("work/2026/07/16/id.png", new ByteArrayInputStream(new byte[]{1}));
verify(client).putObject(captor.capture());
assertEquals("2026summer", captor.getValue().bucket());
assertEquals("work/2026/07/16/id.png", captor.getValue().key());
```

删除测试断言 `DeleteObjectRequest` 的 bucket/key 完全一致。

- [ ] **Step 2: 运行测试确认 RED**

Run: `mvn -Dtest=AliyunOssObjectStorageGatewayTest test`

Expected: FAIL，类和接口尚不存在。

- [ ] **Step 3: 实现配置与 Gateway**

`OssProperties` 使用 `@ConfigurationProperties("app.oss")` 和 `@Validated`，包含 `accessKeyId`、`accessKeySecret`、`region`、`endpoint`、`bucket`、`publicBaseUrl`，所有字段 `@NotBlank`。

`ObjectStorageGateway` 精确接口：

```java
public interface ObjectStorageGateway {
    void put(String objectKey, InputStream inputStream);
    void delete(String objectKey);
}
```

Gateway 使用 `BinaryData.fromStream(inputStream)`、`PutObjectRequest.newBuilder()` 和 `DeleteObjectRequest.newBuilder()`。

`OssClientConfig` 使用 `StaticCredentialsProvider`、`.region(...)`、`.endpoint(...)` 创建 OSSClient，Bean 的 `destroyMethod="close"`；同时提供 `Clock.systemDefaultZone()` Bean。

- [ ] **Step 4: 添加安全配置**

生产配置：

```yaml
spring:
  servlet:
    multipart:
      max-file-size: 10MB
      max-request-size: 11MB
app:
  oss:
    access-key-id: ${ALIYUN_OSS_ACCESS_KEY_ID:}
    access-key-secret: ${ALIYUN_OSS_ACCESS_KEY_SECRET:}
    region: ${ALIYUN_OSS_REGION:cn-shanghai}
    endpoint: ${ALIYUN_OSS_ENDPOINT:oss-cn-shanghai.aliyuncs.com}
    bucket: ${ALIYUN_OSS_BUCKET:2026summer}
    public-base-url: ${ALIYUN_OSS_PUBLIC_BASE_URL:https://2026summer.oss-cn-shanghai.aliyuncs.com/}
```

测试 profile 使用 `test-access-key-id`、`test-access-key-secret` 和同样的非敏感默认项，禁止使用真实凭据。

- [ ] **Step 5: 验证并提交**

Run: `mvn -Dtest=AliyunOssObjectStorageGatewayTest test`

Expected: PASS，2 个 Gateway 测试通过。

```powershell
git add backend/pom.xml backend/src/main/resources/application.yml backend/src/test/resources/application-test.yml backend/src/main/java/com/onestroke/onestroke/config backend/src/main/java/com/onestroke/onestroke/storage backend/src/test/java/com/onestroke/onestroke/storage
git commit -m "feat: add Aliyun OSS storage gateway"
```

### Task 3: 文件验证、对象 Key 和响应

**Files:**
- Create: `backend/src/main/java/com/onestroke/onestroke/service/FileStorageService.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/service/impl/FileStorageServiceImpl.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/FileUploadVo.java`
- Test: `backend/src/test/java/com/onestroke/onestroke/service/FileStorageServiceImplTest.java`

**Interfaces:**
- Produces: `FileUploadVo upload(MultipartFile file, String scene)`。
- Depends on: ObjectStorageGateway、OssProperties、Clock。

- [ ] **Step 1: 写失败的成功路径测试**

固定 Clock 为 `2026-07-16T00:00:00Z`，上传 `avatar.png`，断言：

```java
FileUploadVo result = service.upload(file, "avatar");
assertEquals("avatar.png", result.name());
assertEquals(3L, result.size());
assertEquals("image/png", result.contentType());
assertTrue(result.url().startsWith(
        "https://2026summer.oss-cn-shanghai.aliyuncs.com/avatar/2026/07/16/"));
verify(gateway).put(matches(
        "avatar/2026/07/16/[0-9a-f-]{36}\\.png"), any(InputStream.class));
```

- [ ] **Step 2: 写失败的参数化校验测试**

覆盖：空文件、10MB+1 byte、非法 scene、无扩展名、`.gif`、`image/gif`、`.png + image/jpeg`。每个断言 `BusinessException.errorCode == BAD_REQUEST`。

Gateway 抛异常时断言转换为 `BusinessException(INTERNAL_ERROR)`，响应消息不包含 AccessKey、Secret 或 SDK 原始敏感内容。

- [ ] **Step 3: 运行 RED**

Run: `mvn -Dtest=FileStorageServiceImplTest test`

Expected: FAIL，Service/VO 尚不存在。

- [ ] **Step 4: 实现最小业务逻辑**

`FileUploadVo` 使用：

```java
public record FileUploadVo(String url, String name, long size, String contentType) {}
```

Service 常量：

```java
private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
private static final Set<String> SCENES = Set.of(
        "work", "practice", "post", "chat", "assignment", "avatar");
private static final Map<String, String> TYPE_BY_EXTENSION = Map.of(
        "jpg", "image/jpeg", "jpeg", "image/jpeg",
        "png", "image/png", "webp", "image/webp");
```

scene 为 null/blank 时规范化为 `work`；扩展名转小写；Key 使用 Clock 的系统时区日期和 UUID。公共地址去除末尾多余 `/` 后拼接一个 `/` 和 Key。

Service 使用 try-with-resources 打开并关闭 MultipartFile 输入流；Gateway 不负责关闭调用者传入的流。仅包装文件读取和 Gateway 调用异常为 INTERNAL_ERROR；参数错误保持 BAD_REQUEST。

- [ ] **Step 5: 运行 GREEN 并提交**

Run: `mvn -Dtest=FileStorageServiceImplTest test`

Expected: 所有 Service 测试 PASS。

```powershell
git add backend/src/main/java/com/onestroke/onestroke/service backend/src/main/java/com/onestroke/onestroke/vo/FileUploadVo.java backend/src/test/java/com/onestroke/onestroke/service/FileStorageServiceImplTest.java
git commit -m "feat: validate and upload image files"
```

### Task 4: Controller、安全与接口集成

**Files:**
- Create: `backend/src/main/java/com/onestroke/onestroke/controller/FileController.java`
- Create: `backend/src/test/java/com/onestroke/onestroke/FileUploadIntegrationTests.java`

**Interfaces:**
- Consumes: `FileStorageService.upload(file, scene)`。
- Produces: `POST /api/files` 的 `ApiResponse<FileUploadVo>`。

- [ ] **Step 1: 写失败的 MockMvc 测试**

使用 `@SpringBootTest`、`@AutoConfigureMockMvc`、`@ActiveProfiles("test")` 和 `@MockitoBean ObjectStorageGateway`。通过注册接口获取 JWT 后：

```java
mockMvc.perform(multipart("/api/files")
        .file(new MockMultipartFile("file", "avatar.png", "image/png", new byte[]{1}))
        .param("scene", "avatar")
        .header("Authorization", "Bearer " + token))
    .andExpect(status().isOk())
    .andExpect(jsonPath("$.code").value(0))
    .andExpect(jsonPath("$.data.url").value(startsWith(
        "https://2026summer.oss-cn-shanghai.aliyuncs.com/avatar/")))
    .andExpect(jsonPath("$.data.name").value("avatar.png"));
```

再覆盖：无 Token 返回 401、缺少 file 返回 400、非法 scene 返回 400、空 file 返回 400。

- [ ] **Step 2: 运行 RED**

Run: `mvn -Dtest=FileUploadIntegrationTests test`

Expected: FAIL，`/api/files` 尚无映射或返回 404。

- [ ] **Step 3: 实现 Controller**

```java
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/files")
public class FileController {
    private final FileStorageService fileStorageService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<FileUploadVo> upload(
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "work") String scene) {
        return ApiResponse.ok(fileStorageService.upload(file, scene));
    }
}
```

GlobalExceptionHandler 明确增加 `MissingServletRequestPartException` 和 `MaxUploadSizeExceededException` 两个 400 处理类型，统一返回 `ApiResponse.fail(400, exception.getMessage())`，不改变其他异常处理。

- [ ] **Step 4: 验证并提交**

Run: `mvn -Dtest=FileUploadIntegrationTests test`

Expected: 所有上传集成测试 PASS。

```powershell
git add backend/src/main/java/com/onestroke/onestroke/controller/FileController.java backend/src/main/java/com/onestroke/onestroke/common/GlobalExceptionHandler.java backend/src/test/java/com/onestroke/onestroke/FileUploadIntegrationTests.java
git commit -m "feat: expose authenticated file upload API"
```

### Task 5: 文档、真实 OSS 冒烟与全量验证

**Files:**
- Modify: `README.md`
- Modify: `docs/backend/一笔一划接口文档-V1.0.md`
- Create: `backend/src/test/java/com/onestroke/onestroke/OssLiveSmokeTest.java`
- Verify: `docs/backend/postman/文件上传接口.postman_collection.json`

**Interfaces:**
- Consumes: 六个 OSS 环境变量和真实公共读 Bucket。
- Produces: 上传、HTTP 可访问、删除均成功的可重复冒烟证据。

- [ ] **Step 1: 添加环境文档**

README 列出六个变量名和 PowerShell 模板，只使用占位文本：

```powershell
$env:ALIYUN_OSS_ACCESS_KEY_ID = '<your-access-key-id>'
$env:ALIYUN_OSS_ACCESS_KEY_SECRET = '<your-access-key-secret>'
$env:ALIYUN_OSS_REGION = 'cn-shanghai'
$env:ALIYUN_OSS_ENDPOINT = 'oss-cn-shanghai.aliyuncs.com'
$env:ALIYUN_OSS_BUCKET = '2026summer'
$env:ALIYUN_OSS_PUBLIC_BASE_URL = 'https://2026summer.oss-cn-shanghai.aliyuncs.com/'
```

- [ ] **Step 2: 写有条件执行的真实冒烟测试**

测试先检查六个环境变量；任一缺失则使用 JUnit assumption 跳过。全部存在时：

1. 构造 OSSClient 和 Gateway；
2. 上传固定的最小 PNG 字节到 `smoke/yyyy/MM/dd/{uuid}.png`；
3. 使用 `HttpClient` GET 公共 URL 并断言 HTTP 200；
4. finally 中调用 `gateway.delete(key)` 并关闭 Client；
5. 日志只输出 key/状态，不输出凭据。

- [ ] **Step 3: 安全加载昨天 demo 的凭据并执行冒烟**

从 `F:\practice\demo\src\main\java\com\example\demo\utils\AliOssUtil.java` 在当前 PowerShell 进程中读取已有常量，将值注入环境变量后运行：

```powershell
mvn -Dtest=OssLiveSmokeTest test
```

命令和报告不得打印变量值。Expected: 上传与 GET 200 成功，finally 删除对象，1 test PASS。

- [ ] **Step 4: 全量验证**

Run:

```powershell
mvn test
python ..\scripts\postman\validate_collections.py
```

Expected: Maven 0 failures/0 errors；Postman 输出 `10 collections, 42 requests, 18 implemented controller mappings covered, and 24 planned markers`。同步完成以下状态更新：

- 接口文档第 10 节改为 `文件上传接口【已实现】`；
- 文件上传请求名称移除 `【待实现】`；
- generator 将文件上传请求设为 implemented；
- validator manifest 更新为 18 个实现映射、24 个待实现标记；
- Postman 契约测试断言文件上传已实现；
- 请求方法、路径、formdata 和响应断言保持不变。

- [ ] **Step 5: 密钥与范围审计**

Run:

```powershell
git diff --check
git diff --name-only
$leakedId = git grep -l -F -- "$env:ALIYUN_OSS_ACCESS_KEY_ID" -- . ':!docs/superpowers' 2>$null
$leakedSecret = git grep -l -F -- "$env:ALIYUN_OSS_ACCESS_KEY_SECRET" -- . ':!docs/superpowers' 2>$null
if ($leakedId -or $leakedSecret) { throw 'OSS credential leaked into tracked files' }
```

Expected: 无真实凭据匹配；无社区、聊天、作业、商城业务文件变化；用户未提交的 pojo 重构仍保持为工作区改动而未进入本任务提交。

- [ ] **Step 6: 提交文档、冒烟测试和 Postman 状态更新**

```powershell
git add README.md backend/src/test/java/com/onestroke/onestroke/OssLiveSmokeTest.java docs/backend/一笔一划接口文档-V1.0.md docs/backend/postman/文件上传接口.postman_collection.json scripts/postman/generate_collections.py scripts/postman/validate_collections.py scripts/postman/test_collection_contracts.py
git commit -m "test: verify Aliyun OSS file uploads"
```
