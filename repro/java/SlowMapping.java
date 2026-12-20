package probe.mapping.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import probe.mapping.Schedule;

@Mixin(targets = "com.viaversion.viaversion.api.data.MappingDataBase", remap = false)
abstract class SlowMapping {
    @Inject(method = "load()V", at = @At("HEAD"))
    private void foreground(CallbackInfo ci) {
        if (getClass().getName().endsWith(".v1_20_3to1_20_5.data.MappingData1_20_5")) Schedule.beforeLoad();
    }
}
