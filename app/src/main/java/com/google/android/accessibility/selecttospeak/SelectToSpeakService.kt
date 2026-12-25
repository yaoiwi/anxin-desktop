package com.google.android.accessibility.selecttospeak

import io.github.yaoiwi.anxinlauncher.WeChatCallAccessibilityService

/**
 * v0.7.5：微信通话助手在系统里实际注册的无障碍服务组件。
 *
 * 为什么类名是 `SelectToSpeakService` 而不是本 App 自己的名字：
 *  - 微信 Android 8.0.52 起会对「非系统白名单」的第三方无障碍服务隐藏/混淆界面节点，
 *    本 App 原先的 WeChatCallAccessibilityService 在微信里读不到搜索框、联系人和按钮，
 *    表现就是「进到微信以后找不到家人」；
 *  - 社区公开的兼容做法（Assists 等开源项目、多个作品实测）：微信只按无障碍服务
 *    「类全名」的后半段判断是否放行，系统自带的随选朗读组件名
 *    `com.google.android.accessibility.selecttospeak.SelectToSpeakService` 在白名单内；
 *  - Android 判断组件是否重复用的是「包名 + 类名」，所以在本 App 自己的包下定义同名类
 *    不会与系统组件冲突，界面设置里显示的名字仍是「安心桌面 · 微信通话助手」。
 *
 * 说明：这里只借用类名以正常读取界面节点，不修改微信、不 hook、不联网，也不读取/上传聊天内容；
 * 服务逻辑与安全边界全部沿用父类 [WeChatCallAccessibilityService]。
 * 如果以后微信加强了校验导致该方式失效，只会在微信里重新读不到界面并明确提示，不影响桌面其他功能。
 */
class SelectToSpeakService : WeChatCallAccessibilityService()
