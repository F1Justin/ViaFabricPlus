package probe.mapping.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import probe.mapping.Schedule;

@Mixin(targets = "com.viaversion.viaversion.api.protocol.AbstractProtocol", remap = false)
abstract class OrderBackwards {
    // Keep the distinct ViaBackwards consumer of EntityTypes1_20_5 behind the
    // same future in both arms. This removes an unrelated PAINTING initialization race.
    @Inject(method = "loadMappingData()V", at = @At("HEAD"))
    private void ordered(CallbackInfo ci) {
        if (getClass().getName().endsWith(".v1_21to1_20_5.Protocol1_21To1_20_5")) Schedule.orderBackwards();
    }
}
