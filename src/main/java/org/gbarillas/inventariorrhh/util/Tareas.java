package org.gbarillas.inventariorrhh.util;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import javafx.concurrent.Task;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;

/**
 * Ejecutor de tareas en segundo plano sobre {@link javafx.concurrent.Task} y Virtual Threads,
 * con bloqueo seguro del contenedor raíz mientras la operación está en curso.
 */
public final class Tareas {

    private static final String BUSY_COUNT_KEY = "inventario.rrhh.busyCount";
    private static final ExecutorService EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();

    @FunctionalInterface
    public interface CheckedRunnable {
        void run() throws Exception;
    }

    private Tareas() {
    }

    /**
     * Ejecuta una tarea exclusiva: si el nodo ya está bloqueado por otra acción del usuario,
     * ignora el disparo repetido (previene doble clic).
     */
    public static <T> void ejecutarExclusivo(
            Node bloqueable,
            String contexto,
            Callable<T> trabajo,
            Consumer<T> alExito,
            Consumer<Throwable> alError
    ) {
        if (bloqueable != null && bloqueable.isDisabled()) {
            return;
        }
        ejecutarInterno(bloqueable, contexto, trabajo, alExito, alError);
    }

    public static void ejecutarExclusivo(
            Node bloqueable,
            String contexto,
            CheckedRunnable trabajo,
            Runnable alCompletar,
            Consumer<Throwable> alError
    ) {
        ejecutarExclusivo(
                bloqueable,
                contexto,
                () -> {
                    trabajo.run();
                    return null;
                },
                ignored -> {
                    if (alCompletar != null) {
                        alCompletar.run();
                    }
                },
                alError
        );
    }

    /**
     * Ejecuta una tarea compartida (ideal para cargas paralelas en {@code initialize()}):
     * mantiene el nodo deshabilitado hasta que todas las cargas en curso terminen.
     */
    public static <T> void ejecutarCompartido(
            Node bloqueable,
            String contexto,
            Callable<T> trabajo,
            Consumer<T> alExito,
            Consumer<Throwable> alError
    ) {
        ejecutarInterno(bloqueable, contexto, trabajo, alExito, alError);
    }

    /**
     * Ejecuta una tarea en segundo plano sin deshabilitar la UI, descartando resultados obsoletos
     * cuando el usuario cambia rápidamente los parámetros (controlado por {@code secuencia}).
     */
    public static <T> void ejecutarUltimo(
            AtomicInteger secuencia,
            String contexto,
            Callable<T> trabajo,
            Consumer<T> alExito,
            Consumer<Throwable> alError
    ) {
        int ticket = secuencia.incrementAndGet();
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return trabajo.call();
            }
        };
        task.setOnSucceeded(e -> {
            if (ticket == secuencia.get() && alExito != null) {
                alExito.accept(task.getValue());
            }
        });
        task.setOnFailed(e -> {
            Throwable ex = task.getException();
            if (ticket == secuencia.get()) {
                manejarError(contexto, ex, alError);
            } else if (ex != null) {
                Errores.registrar(contexto + " (descartado)", ex);
            }
        });
        EXECUTOR.submit(task);
    }

    private static <T> void ejecutarInterno(
            Node bloqueable,
            String contexto,
            Callable<T> trabajo,
            Consumer<T> alExito,
            Consumer<Throwable> alError
    ) {
        incrementarOcupado(bloqueable);
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return trabajo.call();
            }
        };
        task.setOnSucceeded(e -> {
            decrementarOcupado(bloqueable);
            if (alExito != null) {
                alExito.accept(task.getValue());
            }
        });
        task.setOnFailed(e -> {
            decrementarOcupado(bloqueable);
            manejarError(contexto, task.getException(), alError);
        });
        task.setOnCancelled(e -> decrementarOcupado(bloqueable));
        EXECUTOR.submit(task);
    }

    private static void manejarError(String contexto, Throwable ex, Consumer<Throwable> alError) {
        Throwable errorReal = ex != null ? ex : new IllegalStateException("La tarea falló sin excepción.");
        if (alError != null) {
            alError.accept(errorReal);
        } else {
            Errores.mostrar("Error", contexto, errorReal);
        }
    }

    private static void incrementarOcupado(Node node) {
        if (node == null) {
            return;
        }
        Integer actual = (Integer) node.getProperties().getOrDefault(BUSY_COUNT_KEY, 0);
        int nuevo = actual + 1;
        node.getProperties().put(BUSY_COUNT_KEY, nuevo);
        if (nuevo == 1) {
            node.setDisable(true);
            Scene scene = node.getScene();
            if (scene != null) {
                scene.setCursor(Cursor.WAIT);
            }
        }
    }

    private static void decrementarOcupado(Node node) {
        if (node == null) {
            return;
        }
        Integer actual = (Integer) node.getProperties().getOrDefault(BUSY_COUNT_KEY, 0);
        int nuevo = Math.max(0, actual - 1);
        node.getProperties().put(BUSY_COUNT_KEY, nuevo);
        if (nuevo == 0) {
            node.setDisable(false);
            Scene scene = node.getScene();
            if (scene != null) {
                scene.setCursor(Cursor.DEFAULT);
            }
        }
    }
}
