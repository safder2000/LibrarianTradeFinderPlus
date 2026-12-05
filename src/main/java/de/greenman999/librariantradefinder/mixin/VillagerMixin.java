package de.greenman999.librariantradefinder.mixin;

import de.greenman999.librariantradefinder.jobsight.JobSight;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// event 14 = green particles, sent when a villager takes a job block (also bed/bell)
@Mixin(Villager.class)
public abstract class VillagerMixin {
	@Inject(method = "handleEntityEvent", at = @At("HEAD"))
	private void tradefinder$jobsight$event(byte id, CallbackInfo ci) {
		if (id == 14 && Minecraft.getInstance().isSameThread()) JobSight.onGreenParticles((Villager) (Object) this);
	}
}
