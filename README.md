# CardPulse（卡脉）

一款面向多卡玩家与跨境用户的 **银行卡防睡眠 & PAYG 电话卡保号** Android 应用。采用纯正 **Google Material 3（Material You / Google Wallet & Pixel 风格）** 设计语言，坚持 **零联网权限 + 本地硬件加密** 的隐私架构。

## 核心特性

- **零联网安全架构**：`AndroidManifest.xml` 不声明 `android.permission.INTERNET`，本地采用 **SQLCipher + Android Keystore** 全库加密，敏感信息（SIM PIN/PUK、ICCID、FPS 识别码）需指纹/面容解锁查看，支持 **AES-256-GCM (`.cpbak`)** 离线加密备份与恢复。
- **四类保活规则引擎**：
  - **滚动活跃窗口**（`上次有效动作 + N 天`动态顺延，适配 giffgaff、Google Voice、港卡及内地储蓄卡防不动户）
  - **充值硬有效期**（发短信仅扣余额不延期，充值才顺延有效期，适配 Lucky Sim、SoSIM、Skinny 等）
  - **周期达标次数**（信用卡刷次免年费进度追踪）
  - **静态到期里程碑**（实体卡 `EXP` 寄卡地址核对、W-8BEN 税务表更新）
  - 附带 **逾期宽限抢救期（Grace Period）** 倒计时与 **电话卡低余额预警**。
- **内置 26 套跨境银行与 PAYG 神卡模板**：涵盖 14 套保号卡（giffgaff、Vodafone UK、Club Sim、Lucky Sim、SoSIM、3HK DIY、ValueGB、Ultra Mobile PayGo、Tello、Google Voice、Skinny、AIS 等）与 12 套跨境/内地银行模板（HSBC HK、BOCHK、ZA Bank、Mox、SCB HK、OCBC SG、Wise、iFAST、Charles Schwab 等）。
- **低阻力防呆保活闭环**：
  - **电话卡**：低余额拦截、抽屉/ESTK 写卡器切卡防呆与指纹查看 PIN/PUK、收信扣费搭子预警、零权限系统短信预填跳转 + 可选本机指定卡槽直发、一键 USSD 查余额拨号。
  - **银行卡**：自动复制 FPS 识别码并拉起目标银行 App、双卡互转联动打卡与 5 秒原子撤销。
- **多卡高阶管理**：
  - **物理载体与槽位地图** + **抽屉卡集中换卡凑单批量对齐**
  - **银行卡 ↔ 预留手机号依赖拓扑** + **弃号防呆强拦截**
  - **TCO 年度养卡成本折算与断舍离评估**
- **三重防杀后台提醒体系**：`WorkManager` + `AlarmManager` 精准提醒（通知栏快捷打卡）、**写入系统本地日历双保险**、**Jetpack Glance Material 3 桌面微件**，以及可选的本地动账/扣费通知辅助嗅探。

## 使用说明与构建

- **完整使用说明书**：[USER_GUIDE.md](USER_GUIDE.md)
- 环境要求：JDK 17+ / Android SDK 35
- 本地构建与单元测试：

```bash
./gradlew testDebugUnitTest assembleDebug
```

输出 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。

## License

[MIT](LICENSE)
