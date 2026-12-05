package de.greenman999.librariantradefinder;

import de.greenman999.librariantradefinder.config.TradeFinderConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// Where the lectern goes and where the player stands while rerolling.
public final class SearchSpot {
	private static final int ORANGE = 0xFFFFA040, CYAN = 0xFF40E0FF, CYAN_FILL = 0x3040E0FF, PURPLE = 0xFFD070FF;
	private static final double DRAW_RANGE = 32;

	public static BlockPos stand;
	private static BlockPos forLectern;
	private static int retry;

	private SearchSpot() {
	}

	public static void refresh() {
		Minecraft mc = Minecraft.getInstance();
		forLectern = TradeFinder.lecternPos;
		stand = mc.level == null || mc.player == null || TradeFinder.lecternPos == null ? null
				: compute(mc.level, TradeFinder.lecternPos, TradeFinder.villager, mc.player);
	}

	public static Vec3 standCenter() {
		return stand == null ? null : new Vec3(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
	}

	static BlockPos compute(ClientLevel level, BlockPos lectern, Villager v, LocalPlayer p) {
		BlockPos vb = v == null ? null : v.blockPosition();
		BlockPos pb = p.blockPosition();
		// already standing next to the lectern: keep that spot
		if (pb.getY() == lectern.getY() && pb.distManhattan(lectern) == 1 && !pb.equals(vb)) return pb;

		Direction away = null;
		if (vb != null) {
			int dx = lectern.getX() - vb.getX(), dz = lectern.getZ() - vb.getZ();
			if (dx != 0 || dz != 0) away = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
		}
		List<BlockPos> options = new ArrayList<>();
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos c = lectern.relative(d);
			if (c.equals(vb) || (away != null && d == away.getOpposite())) continue;
			if (standable(level, c)) options.add(c);
		}
		if (options.isEmpty()) return Vec3.atBottomCenterOf(pb).distanceTo(Vec3.atBottomCenterOf(lectern)) < 2.5 ? pb : null;
		Direction first = away;
		options.sort(Comparator.<BlockPos>comparingInt(c -> first != null && c.equals(lectern.relative(first)) ? 0 : 1)
				.thenComparingDouble(c -> c.distToCenterSqr(p.position())));
		return options.getFirst();
	}

	private static boolean standable(ClientLevel level, BlockPos c) {
		return level.getBlockState(c).getCollisionShape(level, c).isEmpty()
				&& level.getBlockState(c.above()).getCollisionShape(level, c.above()).isEmpty()
				&& !level.getBlockState(c.below()).getCollisionShape(level, c.below()).isEmpty();
	}

	static void draw(Minecraft mc) {
		BlockPos lectern = TradeFinder.lecternPos;
		if (lectern == null || mc.player == null || mc.level == null) return;
		// selection changed, or no spot found yet: look again once a second
		if ((stand == null || !lectern.equals(forLectern)) && retry++ % 20 == 0) refresh();
		if (Vec3.atCenterOf(lectern).distanceTo(mc.player.position()) > DRAW_RANGE) return;
		TradeFinderConfig cfg = LibrarianTradeFinder.getConfig();
		boolean searching = TradeFinder.state != TradeState.IDLE && TradeFinder.state != TradeState.SELECT_MANUAL;

		if (cfg.markLectern) {
			boolean placed = mc.level.getBlockState(lectern).getBlock() instanceof LecternBlock;
			Gizmos.cuboid(lectern, 0.03f, GizmoStyle.stroke(ORANGE, 2f)).setAlwaysOnTop();
			Gizmos.billboardText(placed ? "Lectern spot" : "Lectern spot - keep clear", Vec3.atCenterOf(lectern).add(0, 0.75, 0),
					TextGizmo.Style.forColorAndCentered(ORANGE).withScale(0.25f)).setAlwaysOnTop();
		}
		if (cfg.markStand && stand != null) {
			AABB plate = new AABB(stand.getX() + 0.05, stand.getY(), stand.getZ() + 0.05, stand.getX() + 0.95, stand.getY() + 0.04, stand.getZ() + 0.95);
			Gizmos.cuboid(plate, GizmoStyle.strokeAndFill(CYAN, 2f, CYAN_FILL)).setAlwaysOnTop();
			boolean onIt = mc.player.blockPosition().equals(stand);
			if (!onIt || !searching) Gizmos.billboardText("Stand here", Vec3.atBottomCenterOf(stand).add(0, 0.35, 0),
					TextGizmo.Style.forColorAndCentered(CYAN).withScale(0.25f)).setAlwaysOnTop();
		}
		Villager v = TradeFinder.villager;
		if (cfg.markVillager && v != null && !v.isRemoved()) {
			Gizmos.cuboid(v.getBoundingBox().inflate(0.04), GizmoStyle.stroke(PURPLE, 2f)).setAlwaysOnTop();
			String text = searching ? "Rerolling - attempt " + TradeFinder.tries : "Trade finder target";
			Gizmos.billboardText(text, v.position().add(0, v.getBbHeight() + 0.25, 0),
					TextGizmo.Style.forColorAndCentered(PURPLE).withScale(0.25f)).setAlwaysOnTop();
		}
	}
}
