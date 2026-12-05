package de.greenman999.librariantradefinder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;

final class InvTools {
	private static final int OFFHAND_SLOT = 45, OFFHAND_BUTTON = 40, SAFE_DURABILITY = 5;

	enum Axe { OK, NONE, ALL_WORN }

	private InvTools() {
	}

	// inventory index -> slot id in the player's inventory menu
	private static int menuSlot(int index) {
		return index < 9 ? InventoryMenu.USE_ROW_SLOT_START + index : index;
	}

	private static boolean ready(Minecraft mc, LocalPlayer p) {
		if (mc.gameMode == null) return false;
		if (p.containerMenu != p.inventoryMenu) p.closeContainer();
		return p.containerMenu == p.inventoryMenu && p.containerMenu.getCarried().isEmpty();
	}

	private static void click(Minecraft mc, LocalPlayer p, int slot, int button, ContainerInput input) {
		mc.gameMode.handleContainerInput(p.inventoryMenu.containerId, slot, button, input, p);
	}

	// Gather every lectern in the inventory into the offhand.
	static void lecternsToOffhand(Minecraft mc, LocalPlayer p) {
		if (!ready(mc, p)) return;
		Inventory inv = p.getInventory();
		for (int i = 0; i < 36; i++) {
			if (!inv.getItem(i).is(Items.LECTERN)) continue;
			ItemStack off = p.getOffhandItem();
			if (!off.is(Items.LECTERN)) {
				click(mc, p, menuSlot(i), OFFHAND_BUTTON, ContainerInput.SWAP);
			} else if (off.getCount() < off.getMaxStackSize()) {
				click(mc, p, menuSlot(i), 0, ContainerInput.PICKUP);
				click(mc, p, OFFHAND_SLOT, 0, ContainerInput.PICKUP);
				if (!p.containerMenu.getCarried().isEmpty()) click(mc, p, menuSlot(i), 0, ContainerInput.PICKUP);
			} else {
				return;
			}
		}
	}

	static boolean usableAxe(ItemStack s, boolean preventBreaking) {
		if (!(s.getItem() instanceof AxeItem)) return false;
		if (!preventBreaking || !s.isDamageableItem()) return true;
		return s.getMaxDamage() - s.getDamageValue() > SAFE_DURABILITY;
	}

	private static double score(ItemStack s) {
		double speed = s.getDestroySpeed(Blocks.LECTERN.defaultBlockState());
		int eff = 0;
		for (var e : s.getEnchantments().entrySet()) {
			if (e.getKey().is(Enchantments.EFFICIENCY)) eff = e.getIntValue();
		}
		if (eff > 0) speed += eff * eff + 1;
		return speed * 10000 + (s.getMaxDamage() - s.getDamageValue());
	}

	// Make sure the selected hotbar slot holds a usable axe, pulling the best one from the inventory if needed.
	static Axe ensureAxe(Minecraft mc, LocalPlayer p, boolean preventBreaking, boolean pickBest) {
		Inventory inv = p.getInventory();
		int sel = inv.getSelectedSlot();
		if (!pickBest && usableAxe(inv.getItem(sel), preventBreaking)) return Axe.OK;
		int best = -1;
		boolean anyAxe = false;
		double bestScore = -1;
		for (int i = 0; i < 36; i++) {
			ItemStack s = inv.getItem(i);
			if (s.getItem() instanceof AxeItem) anyAxe = true;
			if (!usableAxe(s, preventBreaking)) continue;
			double sc = score(s);
			if (sc > bestScore) {
				bestScore = sc;
				best = i;
			}
		}
		if (best < 0) return anyAxe ? Axe.ALL_WORN : Axe.NONE;
		if (best == sel) return Axe.OK;
		if (pickBest && usableAxe(inv.getItem(sel), preventBreaking) && score(inv.getItem(sel)) >= bestScore - 10000) return Axe.OK;
		if (best < 9) {
			inv.setSelectedSlot(best);
			p.connection.send(new ServerboundSetCarriedItemPacket(best));
		} else {
			if (!ready(mc, p)) return Axe.OK;
			click(mc, p, menuSlot(best), sel, ContainerInput.SWAP);
		}
		return Axe.OK;
	}
}
