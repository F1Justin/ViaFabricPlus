package probe.mapping;

import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.protocols.v1_20_3to1_20_5.Protocol1_20_3To1_20_5;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public final class Schedule {
    private static final CountDownLatch LOADED = new CountDownLatch(1);
    private static final int DELAY = Integer.getInteger("mappingProbe.delay", 0);

    private Schedule() {}

    public static boolean enabled() {
        return Boolean.getBoolean("mappingProbe.enabled");
    }

    public static void onServerLoaded() {
        if (!enabled()) return;
        System.out.println("[VIA-TEST] onServerLoaded");
        LOADED.countDown();
    }

    public static void beforeLoad() {
        if (!enabled() || DELAY == 0) return;
        try {
            System.out.println("[VIA-TEST] waiting for onServerLoaded");
            if (!LOADED.await(10, TimeUnit.SECONDS)) {
                throw new AssertionError("Mapping task could not overlap startup");
            }
            Thread.sleep(DELAY);
            System.out.println("[VIA-TEST] loading block mappings");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    public static void orderBackwards() {
        if (!enabled() || DELAY == 0) return;
        Via.getManager().getProtocolManager().completeMappingDataLoading(Protocol1_20_3To1_20_5.class);
    }
}
