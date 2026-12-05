package de.greenman999.librariantradefinder;

import de.greenman999.librariantradefinder.util.HudUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class LecternPickup {
	private static final int PICKUP_DELAY = 14, WALK_TIMEOUT = 200, FIND_TIMEOUT = 40;

	private static int before = -1;
	private static int ticks;
	private static int returnTicks;
	private static Vec3 stand;
	private static boolean walked;
	private static boolean pressing;

	static void reset() {
		release();
		before = -1;
		ticks = 0;
		returnTicks = 0;
		stand = null;
		walked = false;
	}

	static void beforeBreak(LocalPlayer p) {
		if (before < 0) before = countLecterns(p);
	}

	static TradeState start(LocalPlayer p) {
		ticks = 0;
		returnTicks = 0;
		Vec3 spot = SearchSpot.standCenter();
		stand = spot != null ? spot : p.position();
		walked = false;
		if (before < 0) before = countLecterns(p);
		return TradeState.PICKUP;
	}

	// Walk onto the stand spot before the first reroll, if it is close by.
	static boolean walkToSpot(LocalPlayer p) {
		Vec3 spot = SearchSpot.standCenter();
		if (spot == null || horizontalDist(p, spot) < 0.3 || horizontalDist(p, spot) > 4 || Math.abs(p.getY() - spot.y) > 0.6) return false;
		reset();
		stand = spot;
		walked = true;
		return true;
	}

	private static double horizontalDist(LocalPlayer p, Vec3 v) {
		double dx = v.x - p.getX(), dz = v.z - p.getZ();
		return Math.sqrt(dx * dx + dz * dz);
	}

	static TradeState tick(Minecraft mc, LocalPlayer p, BlockPos lecternPos) {
		if (TradeFinder.state == TradeState.RETURN) return walkBack(p);

		ticks++;
		int count = countLecterns(p);
		if (count > before) return pickedUp(p);

		ItemEntity drop = null;
		double best = Double.MAX_VALUE;
		if (mc.level != null) {
			for (ItemEntity e : mc.level.getEntitiesOfClass(ItemEntity.class, new AABB(lecternPos).inflate(8), e -> e.getItem().is(Items.LECTERN))) {
				double d = e.distanceToSqr(p);
				if (d < best) {
					best = d;
					drop = e;
				}
			}
		}
		if (drop == null) {
			if (ticks < FIND_TIMEOUT) return TradeState.PICKUP;
			release();
			before = -1;
			if (count > 0) return walked || !atStand(p) ? TradeState.RETURN : TradeState.PLACE;
			HudUtils.chatMessage(HudUtils.text("Stopped: the dropped lectern is gone and you have no other one.", ChatFormatting.RED));
			return TradeState.IDLE;
		}
		if (ticks < PICKUP_DELAY) return TradeState.PICKUP; // dropped items have a 10 tick pickup delay
		if (ticks > PICKUP_DELAY + WALK_TIMEOUT) {
			release();
			HudUtils.chatMessage(HudUtils.text("Stopped: couldn't reach the dropped lectern.", ChatFormatting.RED));
			return TradeState.IDLE;
		}
		walkTowards(p, drop.position());
		walked = true;
		return TradeState.PICKUP;
	}

	private static TradeState pickedUp(LocalPlayer p) {
		release();
		before = -1;
		return walked || !atStand(p) ? TradeState.RETURN : TradeState.PLACE;
	}

	private static boolean atStand(LocalPlayer p) {
		return stand == null || horizontalDist(p, stand) < 0.25;
	}

	private static TradeState walkBack(LocalPlayer p) {
		returnTicks++;
		if (stand == null) stand = p.position();
		if (atStand(p)) {
			release();
			p.setDeltaMovement(0, p.getDeltaMovement().y, 0);
			walked = false;
			Minecraft mc = Minecraft.getInstance();
			boolean placed = mc.level != null && TradeFinder.lecternPos != null
					&& mc.level.getBlockState(TradeFinder.lecternPos).getBlock() instanceof net.minecraft.world.level.block.LecternBlock;
			return placed ? TradeState.CHECK : TradeState.PLACE;
		}
		if (returnTicks > WALK_TIMEOUT) {
			release();
			HudUtils.chatMessage(HudUtils.text("Stopped: couldn't reach the stand spot (the cyan square). Clear the way or stand there yourself.", ChatFormatting.RED));
			return TradeState.IDLE;
		}
		walkTowards(p, stand);
		return TradeState.RETURN;
	}

	private static void walkTowards(LocalPlayer p, Vec3 target) {
		double dx = target.x - p.getX(), dz = target.z - p.getZ();
		float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
		p.setYRot(yaw);
		p.setYHeadRot(yaw);
		Minecraft mc = Minecraft.getInstance();
		mc.options.keyUp.setDown(true);
		mc.options.keyShift.setDown(true);
		pressing = true;
	}

	private static void release() {
		if (!pressing) return;
		Minecraft mc = Minecraft.getInstance();
		mc.options.keyUp.setDown(false);
		mc.options.keyShift.setDown(false);
		pressing = false;
	}

	static int countLecterns(LocalPlayer p) {
		Inventory inv = p.getInventory();
		int n = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (inv.getItem(i).is(Items.LECTERN)) n += inv.getItem(i).getCount();
		}
		return n;
	}
}
