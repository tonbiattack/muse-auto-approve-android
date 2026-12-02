package com.tonbiattack.museautoapprove.monitor

/**
 * 監視（ページの走査と自動承認）が実際に動いているかどうかの状態。
 *
 * Android では画面消灯中やバックグラウンドで WebView のタイマーが止まるため、
 * 「自動承認が有効」でも監視が止まっていることがある。設定が有効かどうかとは別に、
 * いま監視できているかを画面に出すためにこの状態を持つ。
 */
enum class MonitoringState {
    /** 画面が前面にあり、消灯もしていない。走査が動いている。 */
    FOREGROUND,

    /** アプリがバックグラウンドにある。WebView のタイマーは止まる。 */
    BACKGROUND,

    /** 画面が消灯している。前面にあってもタイマーは止まる。 */
    SCREEN_OFF,

    /** 緊急停止中。設定に関係なく何もしない。 */
    EMERGENCY,
    ;

    val isMonitoring: Boolean
        get() = this == FOREGROUND

    companion object {
        /**
         * 画面の状態から監視状態を決める。緊急停止が最優先で、その次に前面かどうか、
         * 最後に消灯かどうかを見る（前面でも消灯していれば走査は止まる）。
         */
        fun of(foreground: Boolean, screenOn: Boolean, emergencyStopped: Boolean): MonitoringState = when {
            emergencyStopped -> EMERGENCY
            !foreground -> BACKGROUND
            !screenOn -> SCREEN_OFF
            else -> FOREGROUND
        }
    }
}
