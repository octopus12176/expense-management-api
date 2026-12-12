package com.example.expense.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * アプリケーション全体の設定クラス。
 * <p>
 * 日時に依存する処理（タイムスタンプ取得など）をテスト可能にするため、
 * Clockをbean として提供する
 * </p>
 */
@Configuration
public class AppConfig {

    /**
     * システムのデフォルトタイムゾーンを使用したClockbeanを提供。
     * <p>
     * テスト時はMockClockまたはFixedClockに置き換えることで、
     * 日時に依存する処理の動作検証が可能
     * </p>
     *
     * @return システムデフォルトタイムゾーンのClock
     */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
