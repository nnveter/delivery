package org.example.delivery.android;

import android.app.Application;

import org.example.delivery.android.net.ApiProvider;

/**
 * Точка сборки зависимостей приложения.
 *
 * <p>Сетевые зависимости создаются один раз на уровне Application, поэтому все Activity
 * используют общий SessionManager, ключ Keystore и общую блокировку refresh.</p>
 */
public final class DeliveryApp extends Application {
    private ApiProvider apiProvider;

    @Override
    public void onCreate() {
        super.onCreate();
        apiProvider = new ApiProvider(this, BuildConfig.API_BASE_URL);
    }

    public ApiProvider api() {
        return apiProvider;
    }
}
