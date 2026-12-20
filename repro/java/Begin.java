package probe.mapping.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import probe.mapping.Schedule;

@Mixin(targets = "com.viaversion.viaversion.ViaManagerImpl", remap = false)
abstract class Begin {
    @Inject(method = "onServerLoaded()V", at = @At("HEAD"))
    private void begin(CallbackInfo ci) {
        Schedule.onServerLoaded();
    }
}
