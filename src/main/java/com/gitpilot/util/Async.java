package com.gitpilot.util;

import javafx.application.Platform;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Execucao de operacoes Git fora da thread de interface.
 * Todos os comandos sao bloqueantes; por isso rodam em pool dedicado.
 */
public final class Async {

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, new ThreadFactory() {
        private final AtomicInteger counter = new AtomicInteger(1);

        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "gitpilot-worker-" + counter.getAndIncrement());
            t.setDaemon(true);
            return t;
        }
    });

    private Async() {
    }

    public static void run(Runnable task) {
        POOL.submit(task);
    }

    public static <T> void call(Callable<T> task, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        POOL.submit(() -> {
            try {
                T value = task.call();
                if (onSuccess != null) {
                    ui(() -> onSuccess.accept(value));
                }
            } catch (Throwable t) {
                if (onError != null) {
                    ui(() -> onError.accept(t));
                }
            }
        });
    }

    public static void ui(Runnable runnable) {
        if (Platform.isFxApplicationThread()) {
            runnable.run();
        } else {
            Platform.runLater(runnable);
        }
    }

    public static void shutdown() {
        POOL.shutdownNow();
    }
}
