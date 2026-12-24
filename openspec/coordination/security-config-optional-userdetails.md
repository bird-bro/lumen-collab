# security-config-optional-userdetails — SecurityConfig 的 UserDetailsService 可选注入

> **Status: DONE（2026-12-04 实施完毕，冒烟由 birdbro IDEA 确认）** — 启动方式 = `/opsx:propose`
> 以本文档为输入；实施 = change `security-config-optional-userdetails`。

## Problem

OPS 拷贝件 `framework/config/SecurityConfig.java:32` **构造器注入** `UserDetailsService`
（`AuthenticationManagerBuilder` 用它构建登录认证提供器）。`scanBasePackages="org.birdbro"`
把这份配置拉进**每个**服务——任何没有登录能力的服务也被迫提供一个 bean：

- `us/security/UsUserDetailsService` 与 `patient/security/PatientUserDetailsService` 就是这道
  填空题的占位符：`loadUserByUsername` 恒抛 `UsernameNotFoundException`（javadoc 明言
  "framework SecurityConfig constructor placeholder, never a credential source"），
  运行时**不可达**——JWT 路径由 `JwtAuthenticationTokenFilter` 直接从 token claims 构建
  Authentication，从不走 username/password 提供器。
- `lumen-system` 不受影响：`system/manage/service/impl/UserDetailsServiceImpl` 是登录链的
  真实业务组件（AuthController → 装载 → 校验 → 签发 JWT），注入的是真身。

两个占位类 = 死代码 + "我不是凭证源"的显式拒绝语义，唯一存在理由是过构造器。

## The Fix（可选注入）

`ObjectProvider`（Spring 零或一惯用法），SecurityConfig 内按需构建：

```java
private final ObjectProvider<UserDetailsService> userDetailsService;   // 替换 :32 的硬注入

// AuthenticationManagerBuilder 装配处：
UserDetailsService uds = userDetailsService.getIfAvailable();
if (uds != null) {
    auth.userDetailsService(uds);    // system：真实登录提供器
}                                    // us/patient：跳过——JWT 过滤链不使用该提供器
```

## Scope（预计 ≤ 4 文件 + 冒烟）

1. `framework/config/SecurityConfig.java`：构造参数 → `ObjectProvider`；装配处条件化。
2. 删除 `us/security/UsUserDetailsService.java`、`patient/security/PatientUserDetailsService.java`。
3. 冒烟：system / us / patient 三服务上下文启动（system 登录流既有测试全绿；us/patient
   token 守卫链无登录路径，占位类删除后行为零变化——本审计已核：无服务隐式依赖
   AuthenticationManager 走用户名/密码，除 system 登录外）。
4. reactor 全量绿。

## Why a Ruling（成本与纪律）

- `SecurityConfig` 是 **OPS 拷贝件**——本修改**直接改 OPS 行**，违背 framework/common 的
  ADDITIVE-FIRST 纪律（上游同步将产生手工合并冲突）。必须在 coordination adaptation list
  记录偏离；上游更新 SecurityConfig 时人工合并。
- 收益：删 2 个死占位类；"占位符语义"消失；naming.md 的「domain-neutral auth shell
  where applicable」措辞随退役自然收敛（us/patient 根只剩 app 类）。
- 优先级：值得但不紧迫（占位符运行时无害）。

## Verified facts（2026-12-03 审计，可直接引用）

- `SecurityConfig.java:32` 构造器注入；`:60-67` authenticationManagerBean 暴露。
- `JwtAuthenticationTokenFilter` 直接从 claims 构建 Authentication（占位类 javadoc +
  framework security 包核证）。
- system `UserDetailsServiceImpl` 返回 `UserLogin`（manage 用户域业务组件）。
- us/patient 无登录端点；平台唯一 JWT 签发方 = lumen-system。

## Acceptance

- [x] 两占位类删除，全仓 grep `implements UserDetailsService` 仅剩 system 真身
- [x] 三服务启动冒烟绿（context loads — IDEA 编译启动正常，2026-12-04）
- [x] system 登录流测试绿；reactor 全量绿（受影响模块 system/us/patient + framework/common/core/feign exit 0；radiology/endo/integration 零改动零测试）
- [x] adaptation list 记录该 OPS 偏离（init-project-skeleton.md Adaptation (14)）；本文档状态 → DONE
