package org.popcraft.chunky;

import org.popcraft.chunky.api.ChunkyAPI;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class ChunkyProvider {
    private static volatile StubChunky instance;

    private ChunkyProvider() {
    }

    public static Object get() {
        return instance;
    }

    public static void setInstance(StubChunky next) {
        instance = next;
    }

    public static void reset() {
        instance = null;
    }

    public static final class StubChunky {
        private final StubChunkyApi api = new StubChunkyApi();

        public StubChunkyApi getApi() {
            return api;
        }
    }

    public record ProgressEvent(String world, float progress, long chunks, boolean complete) {
    }

    public record CompleteEvent(String world) {
    }

    public record CompleteEventWithReason(String world, Reason reason) {
    }

    public enum Reason {
        COMPLETED,
        PAUSED,
        CANCELLED
    }

    public static final class StubChunkyApi implements ChunkyAPI {
        public final Set<String> runningWorlds = ConcurrentHashMap.newKeySet();
        public final Map<String, Boolean> pausedWorlds = new ConcurrentHashMap<>();
        public final List<Consumer<Object>> progressListeners = new ArrayList<>();
        public final List<Consumer<Object>> completeListeners = new ArrayList<>();
        public int pauseCalls = 0;
        public int continueCalls = 0;
        public volatile boolean rejectContinueWithException = false;
        public volatile boolean emitAsyncPausedEventOnPause = true;

        @Override
        public boolean isRunning(String world) {
            return runningWorlds.contains(world);
        }

        @Override
        public boolean startTask(String world, String shape, double centerX, double centerZ, double radiusX, double radiusZ, String pattern) {
            pausedWorlds.remove(world);
            runningWorlds.add(world);
            return true;
        }

        @Override
        public boolean pauseTask(String world) {
            pauseCalls++;
            if (!runningWorlds.remove(world)) {
                return false;
            }
            pausedWorlds.put(world, Boolean.TRUE);
            if (emitAsyncPausedEventOnPause) {
                emitComplete(new CompleteEventWithReason(world, Reason.PAUSED));
            }
            return true;
        }

        @Override
        public boolean continueTask(String world) {
            continueCalls++;
            if (rejectContinueWithException) {
                throw new IllegalStateException("Simulated Chunky continue failure");
            }
            if (pausedWorlds.remove(world) == null) {
                return false;
            }
            runningWorlds.add(world);
            return true;
        }

        @Override
        public boolean cancelTask(String world) {
            boolean wasActive = runningWorlds.remove(world) || (pausedWorlds.remove(world) != null);
            if (wasActive) {
                emitComplete(new CompleteEventWithReason(world, Reason.CANCELLED));
            }
            return wasActive;
        }

        @Override
        @SuppressWarnings("unchecked")
        public void onGenerationProgress(Consumer<?> listener) {
            progressListeners.add((Consumer<Object>) listener);
        }

        @Override
        @SuppressWarnings("unchecked")
        public void onGenerationComplete(Consumer<?> listener) {
            completeListeners.add((Consumer<Object>) listener);
        }

        public void emitProgress(String world, float progress, long chunks, boolean complete) {
            ProgressEvent event = new ProgressEvent(world, progress, chunks, complete);
            for (Consumer<Object> listener : progressListeners) {
                listener.accept(event);
            }
        }

        public void emitComplete(Object event) {
            for (Consumer<Object> listener : completeListeners) {
                listener.accept(event);
            }
        }
    }
}
