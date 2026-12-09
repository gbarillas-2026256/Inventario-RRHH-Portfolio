package org.gbarillas.inventariorrhh.util;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javafx.application.Platform;

/**
 * Utilidad para ejecutar operaciones pesadas (I/O, llamadas a MySQL, exportaciones POI)
 * en hilos secundarios (Virtual Threads de Java 21) para NUNCA bloquear el
 * hilo de interfaz gráfica (JavaFX Application Thread).
 */
public final class AsyncExecutor {

    private static final ExecutorService EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();

    private AsyncExecutor() {
    }

    public static <T> void execute(Callable<T> task, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        EXECUTOR.submit(() -> {
            try {
                T result = task.call();
                Platform.runLater(() -> {
                    if (onSuccess != null) {
                        onSuccess.accept(result);
                    }
                });
            } catch (Throwable ex) {
                Platform.runLater(() -> {
                    if (onError != null) {
                        onError.accept(ex);
                    } else {
                        Errores.mostrar("Error", "Ejecución en segundo plano", ex);
                    }
                });
            }
        });
    }

    public static void run(Runnable task, Runnable onComplete, Consumer<Throwable> onError) {
        EXECUTOR.submit(() -> {
            try {
                task.run();
                Platform.runLater(() -> {
                    if (onComplete != null) {
                        onComplete.run();
                    }
                });
            } catch (Throwable ex) {
                Platform.runLater(() -> {
                    if (onError != null) {
                        onError.accept(ex);
                    } else {
                        Errores.mostrar("Error", "Ejecución en segundo plano", ex);
                    }
                });
            }
        });
    }
}
