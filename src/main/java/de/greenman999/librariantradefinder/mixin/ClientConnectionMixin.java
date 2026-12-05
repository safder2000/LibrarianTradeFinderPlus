package de.greenman999.librariantradefinder.mixin;

import de.greenman999.librariantradefinder.LibrarianTradeFinder;
import de.greenman999.librariantradefinder.TradeFinder;
import de.greenman999.librariantradefinder.TradeState;
import de.greenman999.librariantradefinder.config.TradeFinderConfig;
import io.netty.channel.ChannelHandlerContext;
import net.fabricmc.api.Environment;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.Holder;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.atomic.AtomicBoolean;

@Environment(net.fabricmc.api.EnvType.CLIENT)
@Mixin(Connection.class)
public class ClientConnectionMixin {

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void onChannelRead0(ChannelHandlerContext channelHandlerContext, Packet<?> packet, CallbackInfo ci) {
        if(packet instanceof ClientboundOpenScreenPacket openScreenS2CPacket) {
            if(openScreenS2CPacket.getType() == MenuType.MERCHANT && !(TradeFinder.state.equals(TradeState.IDLE))) {
                Minecraft.getInstance().execute(() -> {
                    ClientPacketListener networkHandler = Minecraft.getInstance().getConnection();
                    if(networkHandler != null) {
                        networkHandler.send(new ServerboundContainerClosePacket(openScreenS2CPacket.getContainerId()));
                    }
                });
                ci.cancel();
            }
        }else if(packet instanceof ClientboundMerchantOffersPacket setTradeOffersS2CPacket && TradeFinder.state.equals(TradeState.WAITING_FOR_PACKET)) {
            AtomicBoolean found = new AtomicBoolean(false);
            for(MerchantOffer tradeOffer : setTradeOffersS2CPacket.getOffers()) {
                if(!tradeOffer.getResult().getItem().equals(Items.ENCHANTED_BOOK)) continue;
                EnchantmentHelper.getEnchantmentsForCrafting(tradeOffer.getResult()).entrySet().forEach((enchantmentEntry) -> {
                    Enchantment enchantment = enchantmentEntry.getKey().value();
                    int level = enchantmentEntry.getIntValue();
                    int maxBookPrice;
                    int minLevel;
                    if (TradeFinder.searchAll) {
                        TradeFinderConfig.EnchantmentOption enchantmentOption = LibrarianTradeFinder.getConfig().enchantments.get(enchantment);
                        if (enchantmentOption == null || !enchantmentOption.isEnabled()) return;
                        maxBookPrice = enchantmentOption.getMaxPrice();
                        minLevel = enchantmentOption.getLevel();
                    }
                    else {
                        if (!Enchantment.getFullname(Holder.direct(enchantment), enchantment.getMaxLevel()).equals(
                                Enchantment.getFullname(Holder.direct(TradeFinder.enchantment), enchantment.getMaxLevel()))) return;
                        maxBookPrice = TradeFinder.maxBookPrice;
                        minLevel = TradeFinder.minLevel;
                    }
                    if(tradeOffer.getBaseCostA().getCount() <= maxBookPrice && level >= minLevel) {
                        foundEnchantment(found, tradeOffer, enchantment, level);
                    }
                });
            }
            if(!found.get()) {
                TradeFinder.state = TradeState.BREAK;
                TradeFinder.tries++;
                if (LibrarianTradeFinder.getConfig().showSkipped) logSkipped(setTradeOffersS2CPacket, TradeFinder.tries);
            }
        }
    }

    @Unique
    private static void logSkipped(ClientboundMerchantOffersPacket packet, int attempt) {
        MutableComponent line = Component.literal("#" + attempt + " skipped: ").withStyle(ChatFormatting.DARK_GRAY);
        boolean any = false;
        for (MerchantOffer offer : packet.getOffers()) {
            if (!offer.getResult().getItem().equals(Items.ENCHANTED_BOOK)) continue;
            for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(offer.getResult()).entrySet()) {
                Enchantment enchantment = entry.getKey().value();
                int level = entry.getIntValue();
                int price = offer.getBaseCostA().getCount();
                if (any) line.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY));
                any = true;
                line.append(Enchantment.getFullname(entry.getKey(), level).copy().withStyle(ChatFormatting.GRAY));
                line.append(Component.literal(" for " + price).withStyle(ChatFormatting.GRAY));
                String why = null;
                if (TradeFinder.searchAll) {
                    TradeFinderConfig.EnchantmentOption opt = LibrarianTradeFinder.getConfig().enchantments.get(enchantment);
                    if (opt != null && opt.isEnabled()) {
                        if (level < opt.getLevel()) why = "wanted " + opt.getLevel() + "+";
                        else if (price > opt.getMaxPrice()) why = "your max " + opt.getMaxPrice();
                    }
                } else if (TradeFinder.enchantment != null && TradeFinder.enchantment == enchantment) {
                    if (level < TradeFinder.minLevel) why = "wanted " + TradeFinder.minLevel + "+";
                    else if (price > TradeFinder.maxBookPrice) why = "your max " + TradeFinder.maxBookPrice;
                }
                if (why != null) line.append(Component.literal(" (close: " + why + ")").withStyle(ChatFormatting.YELLOW));
            }
        }
        if (!any) line.append(Component.literal("no enchanted book offered").withStyle(ChatFormatting.GRAY));
        Minecraft.getInstance().execute(() -> {
            if (Minecraft.getInstance().gui != null) Minecraft.getInstance().gui.getChat().addClientSystemMessage(line);
        });
    }

    @Unique
    private void foundEnchantment(AtomicBoolean found, MerchantOffer tradeOffer, Enchantment enchantment, int level) {
        int attempts = TradeFinder.tries; // Save the attempts BEFORE calling stop()
        TradeFinder.stop();
        found.set(true);

        Minecraft.getInstance().execute(() -> {
            if (Minecraft.getInstance().player != null) {
                Minecraft.getInstance().player.sendSystemMessage(
                        Component.translatable(
                                "librarian-trade-finder.found",
                                Enchantment.getFullname(Holder.direct(enchantment), level),
                                tradeOffer.getBaseCostA().getCount(),
                                Component.literal(String.valueOf(attempts))
                                        .withStyle(style -> style.withColor(0xcc1141))
                        ).withStyle(ChatFormatting.GREEN)
                );
            }
        });
    }
}
