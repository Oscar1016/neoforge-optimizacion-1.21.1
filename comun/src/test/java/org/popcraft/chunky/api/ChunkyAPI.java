package org.popcraft.chunky.api;

import java.util.function.Consumer;

public interface ChunkyAPI {
    boolean isRunning(String world);

    boolean startTask(String world, String shape, double centerX, double centerZ, double radiusX, double radiusZ, String pattern);

    boolean pauseTask(String world);

    boolean continueTask(String world);

    boolean cancelTask(String world);

    void onGenerationProgress(Consumer<?> listener);

    void onGenerationComplete(Consumer<?> listener);
}
