package de.greenman999.librariantradefinder.mixin;

import de.greenman999.librariantradefinder.jobsight.JobSight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	@Inject(method = "handleMerchantOffers", at = @At("HEAD"))
	private void tradefinder$jobsight$offers(ClientboundMerchantOffersPacket p, CallbackInfo ci) {
		if (Minecraft.getInstance().isSameThread()) JobSight.onTradeScreen(p.getVillagerLevel(), p.getVillagerXp());
	}
}
