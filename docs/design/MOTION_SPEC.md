# 快捷设置磁贴（QuickTiles）风格 A · 2.5D 版动效规格

> 对应设计基准：`docs/design/design.haoke-ui.json`  
> 实现载体：`com.flxholle.quicktiles.ui.QuickTilesMotion`  
> 全部动画均仅驱动合成层属性（`scaleX`/`scaleY`、`translationY`、`alpha`、`translationX`），严禁每帧修改 `blurRadius` 或布局尺寸，并严格遵循 `ValueAnimator.areAnimatorsEnabled()`（系统开启“减少/关闭动态效果”时直接落到终态，不阻塞业务提交）。

| 动效 ID | 对象 ID | 目的 | 触发与前置状态 | 起止状态 | 变化属性 / 锚点 | 时长与曲线 | 中断 / 反向与业务提交 | 减少动态效果替代 |
|---|---|---|---|---|---|---|---|---|
| `M-01` | `tile_*` 2.5D 键帽胶囊 | 实体按压触感反馈 | `ACTION_DOWN` | `scale=1.0, ty=0dp` → `scale=0.97, ty=1.5dp` | `scaleX/Y`, `translationY`（中心锚点） | `90ms`, `DecelerateInterpolator` | 取消旧动画；`ACTION_UP`/`CANCEL` 立即反向回弹 | 直接切状态色 |
| `M-02` | `tile_*` 2.5D 键帽释放 | 确认点击回弹 | `ACTION_UP`/`CANCEL` | `scale=0.97, ty=1.5dp` → `scale=1.0, ty=0dp` | `scaleX/Y`, `translationY` | `140ms`, `OvershootInterpolator(1.0f)` | 业务开关状态切换立即提交，不等待动画结束 | 直接还原 |
| `M-03` | `tile_*` 启用/停用切换 | 强调状态翻转 | 切换磁贴开关成功 | 图标微缩 `0.86 → 1.0` + 背景切换钴蓝/陶瓷白 | `scaleX/Y` | `160ms`, `FastOutSlowInInterpolator` | 连续快点先 `cancel()` 再执行最新状态 | 直接更新背景与图标 |
| `M-04` | `chip_*` 分类胶囊 | 表明当前过滤分组 | 点击顶部分类胶囊 | `scale=0.94 → 1.0` + 深曜石/陶瓷渐变切换 | `scaleX/Y`, `background` | `130ms`, `DecelerateInterpolator` | 快速切类立即刷新列表并回顶，不丢数据 | 直接切换选中态 |
| `M-05` | `snack_bg` 底部快捷添加横幅 | 提醒一键添加至控制中心 | 启用磁贴（`showAddTileBanner`） | `ty=40dp, alpha=0` → `ty=0dp, alpha=1` | `translationY`, `alpha` | `220ms` 进 / `160ms` 出, `FastOutSlowInInterpolator` | 重复启用仅更新文案并重置可见态；关闭立即隐藏 | 直接显隐 |
| `M-06` | `dlg_card` / `sheet_bg` 弹窗与弹层 | 空间层级浮现 | 点击齿轮、备份、关于或计数器 | `scale=0.96, alpha=0` → `scale=1.0, alpha=1`（系统 `windowAnimations` / 属性） | `scaleX/Y`, `alpha` | `180ms`, `FastOutSlowInInterpolator` | 返回键/外部点击立即关闭，不误触保存 | 直接显隐 |
| `M-07` | `qs_highlight` 长按定位高亮 | 提示从控制中心长按直达的磁贴 | `QS_TILE_PREFERENCES` 进入 | `alpha=1 → 0.55 → 1` × 2 次脉动 | `alpha`（不改背景语义） | `640ms` 总时长 | 销毁或切换筛选时取消回调 | 仅滚到目标项 |
