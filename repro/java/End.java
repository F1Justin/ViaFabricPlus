package probe.mapping.mixin;

import com.viaversion.viaversion.protocols.v1_20_3to1_20_5.Protocol1_20_3To1_20_5;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import probe.mapping.Schedule;

@Mixin(targets = "com.viaversion.viafabricplus.ViaFabricPlusImpl", remap = false)
abstract class End {
    @Shadow private CompletableFuture<Void> loadingFuture;

    @Inject(method = "onPreLoading", at = @At("HEAD"))
    private void version(CallbackInfo ci) {
        if (Schedule.enabled()) net.minecraft.SharedConstants.tryDetectVersion();
    }

    @Inject(method = "onPreLoading", at = @At("RETURN"))
    private void observe(CallbackInfo ci) {
        if (!Schedule.enabled()) return;
        try {
            loadingFuture.get(30, TimeUnit.SECONDS);
            int stone = Protocol1_20_3To1_20_5.MAPPINGS.blockId("minecraft:stone");
            if (stone != 1) throw new AssertionError("Expected a block mapping for stone");
            System.out.println("[VIA-TEST] translation ready, stone = " + stone);
            System.exit(0);
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(23);
        }
    }
}
