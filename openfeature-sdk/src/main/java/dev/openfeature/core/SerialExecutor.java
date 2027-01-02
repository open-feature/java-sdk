package dev.openfeature.core;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import lombok.extern.slf4j.Slf4j;

/**
 * Runs tasks one after the other, in the order they were given, on the threads of another executor.
 */
@Slf4j
final class SerialExecutor implements Executor {
    private final Executor executor;
    private final Queue<Runnable> tasks = new ArrayDeque<>();
    private boolean running;

    SerialExecutor(Executor executor) {
        this.executor = executor;
    }

    @Override
    public void execute(Runnable task) {
        synchronized (tasks) {
            tasks.add(task);
            if (running) {
                return;
            }
            running = true;
            try {
                executor.execute(this::runTasks);
            } catch (RejectedExecutionException e) {
                running = false;
                tasks.clear();
                throw e;
            }
        }
    }

    private void runTasks() {
        for (Runnable task = next(); task != null; task = next()) {
            try {
                task.run();
            } catch (Exception | Error e) {
                log.error("Exception in an event task", e);
            }
        }
    }

    private Runnable next() {
        synchronized (tasks) {
            Runnable task = tasks.poll();
            running = task != null;
            return task;
        }
    }
}
