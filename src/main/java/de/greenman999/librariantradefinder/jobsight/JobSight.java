package de.greenman999.librariantradefinder.jobsight;

import de.greenman999.librariantradefinder.LibrarianTradeFinder;
import de.greenman999.librariantradefinder.TradeFinder;
import de.greenman999.librariantradefinder.TradeState;
import de.greenman999.librariantradefinder.config.TradeFinderConfig;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Job links are not sent to clients. They are inferred from the green particles (entity event 14) a villager
// shows when it takes a job block, and from its head turning toward a job block it has claimed but not reached.
public final class JobSight {
	static final int GREEN = 0xFF55FF55, YELLOW = 0xFFFFFF55, GRAY = 0xFFAAAAAA, WHITE = 0xFFFFFFFF, AQUA = 0xFF55FFFF, GOLD = 0xFFFFAA00, RED = 0xFFFF5555;
	static final int SCAN_H = 16, SCAN_V = 8, VILLAGER_RANGE = 32, LABEL_RANGE = 24;
	static final int GAZE_TICKS = 20, WANT_EXPIRE = 200, UNCLAIMED_WARN = 600;

	private static KeyMapping toggleKey;
	private static ClientLevel lastLevel;
	private static long tick;
	private static boolean scannedOnce;

	private static final Map<BlockPos, Station> stations = new HashMap<>();
	private static final Map<Integer, VInfo> villagers = new HashMap<>();
	private static final Map<String, Holder<VillagerProfession>> jobForPoi = new HashMap<>();
	private static int nextLabel = 1;

	static final class Station {
		final Holder<VillagerProfession> job;
		final String name;
		long placedTick = -1;
		boolean warned;

		Station(Holder<VillagerProfession> job, String name) {
			this.job = job;
			this.name = name;
		}
	}

	static final class VInfo {
		final String label;
		String lastJob;
		BlockPos link;
		String linkHow;
		BlockPos gazeAt;
		int gazeTicks;
		BlockPos wants;
		long wantsSeen;
		long greenTick = -1;
		int knownXp = -1;

		VInfo(String label) {
			this.label = label;
		}
	}

	public static void init() {
		toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.librarian-trade-finder.overlay", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F7, LibrarianTradeFinder.CATEGORY));
		ClientTickEvents.END_CLIENT_TICK.register(JobSight::tick);
	}

	private static TradeFinderConfig cfg() {
		return LibrarianTradeFinder.getConfig();
	}

	public static Villager villagerLinkedTo(BlockPos pos) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return null;
		for (Map.Entry<Integer, VInfo> e : villagers.entrySet()) {
			if (pos.equals(e.getValue().link) && mc.level.getEntity(e.getKey()) instanceof Villager v) return v;
		}
		return null;
	}

	static String debugState() {
		StringBuilder sb = new StringBuilder("stations=" + stations.size());
		for (Map.Entry<BlockPos, Station> e : stations.entrySet()) sb.append(" [").append(e.getValue().name).append(' ').append(xyz(e.getKey())).append(']');
		for (VInfo v : villagers.values()) {
			sb.append(" | ").append(v.label).append(" job=").append(v.lastJob).append(" link=").append(v.link == null ? "-" : xyz(v.link))
					.append(" wants=").append(v.wants == null ? "-" : xyz(v.wants)).append(" gaze=").append(v.gazeTicks);
		}
		return sb.toString();
	}

	public static void onGreenParticles(Villager v) {
		VInfo info = villagers.get(v.getId());
		if (info == null) info = track(v);
		info.greenTick = tick;
	}

	public static void onTradeScreen(int level, int xp) {
		Minecraft mc = Minecraft.getInstance();
		Villager v = TradeFinder.state != TradeState.IDLE && TradeFinder.villager != null ? TradeFinder.villager
				: mc.crosshairPickEntity instanceof Villager c ? c : null;
		if (v != null) {
			VInfo info = villagers.get(v.getId());
			if (info == null) info = track(v);
			info.knownXp = xp;
		}
	}

	private static void tick(Minecraft mc) {
		tick++;
		while (toggleKey.consumeClick()) {
			cfg().overlay = !cfg().overlay;
			cfg().save();
			say("Villager job overlay " + (cfg().overlay ? "§aON" : "§cOFF") + "§r (F7)");
		}
		ClientLevel level = mc.level;
		LocalPlayer me = mc.player;
		if (level != lastLevel) {
			lastLevel = level;
			stations.clear();
			villagers.clear();
			scannedOnce = false;
			nextLabel = 1;
		}
		if (level == null || me == null) return;

		if (tick % 10 == 0) scan(level, me);
		List<Villager> list = level.getEntitiesOfClass(Villager.class, me.getBoundingBox().inflate(VILLAGER_RANGE));
		List<? extends Player> players = level.players();
		for (Villager v : list) update(v, players);
		if (tick % 40 == 0) villagers.keySet().removeIf(id -> level.getEntity(id) == null);
		if (cfg().overlay) draw(me, list);
	}

	private static VInfo track(Villager v) {
		VInfo info = new VInfo("V" + nextLabel++);
		info.lastJob = jobKey(v.getVillagerData().profession());
		villagers.put(v.getId(), info);
		return info;
	}

	private static void update(Villager v, List<? extends Player> players) {
		VInfo info = villagers.get(v.getId());
		if (info == null) info = track(v);
		VillagerData d = v.getVillagerData();
		Holder<VillagerProfession> job = d.profession();
		String key = jobKey(job);

		if (!key.equals(info.lastJob)) {
			boolean nowNone = job.is(VillagerProfession.NONE);
			if (nowNone) {
				chat("§c" + info.label + " lost its job§r (" + prettyKey(info.lastJob) + " -> none)" + (info.link != null ? ", its " + stationName(info.link) + " at " + xyz(info.link) + " is free again" : ""));
				info.link = null;
			} else if (info.greenTick < 0) {
				info.greenTick = tick;
			}
			info.lastJob = key;
		}

		if (info.greenTick >= 0 && tick - info.greenTick >= 3) {
			if (resolveLink(v, info, job) || tick - info.greenTick > 30) info.greenTick = -1;
		}

		gaze(v, info, job, players);
		if (info.wants != null && tick - info.wantsSeen > WANT_EXPIRE) info.wants = null;
	}

	private static boolean resolveLink(Villager v, VInfo info, Holder<VillagerProfession> job) {
		if (job.is(VillagerProfession.NONE) || job.is(VillagerProfession.NITWIT)) return false; // bed, bell, or job not synced yet
		String key = jobKey(job);
		BlockPos best = null;
		double bestD = 2.7;
		for (Map.Entry<BlockPos, Station> e : stations.entrySet()) {
			if (!jobKey(e.getValue().job).equals(key)) continue;
			double dist = Vec3.atCenterOf(e.getKey()).distanceTo(v.position());
			if (dist < bestD) {
				bestD = dist;
				best = e.getKey();
			}
		}
		if (best == null) return false;
		if (!best.equals(info.link)) {
			setLink(info, best, "took it");
			chat("§a" + info.label + " took the " + stationName(best) + " at " + xyz(best) + "§r and is now a " + jobName(job));
		}
		return true;
	}

	private static void setLink(VInfo info, BlockPos pos, String how) {
		for (VInfo o : villagers.values()) if (o != info && pos.equals(o.link)) o.link = null;
		info.link = pos;
		info.linkHow = how;
		if (pos.equals(info.wants)) info.wants = null;
	}

	private static void gaze(Villager v, VInfo info, Holder<VillagerProfession> job, List<? extends Player> players) {
		Vec3 eye = v.getEyePosition();
		Vec3 dir = Vec3.directionFromRotation(v.getXRot(), v.getYHeadRot());
		BlockPos best = null;
		double bestPerp = Double.MAX_VALUE, bestT = 0;
		for (BlockPos p : stations.keySet()) {
			Vec3 to = Vec3.atCenterOf(p).subtract(eye);
			double t = to.dot(dir);
			if (t < 0.2 || t > 16) continue;
			double perp = to.subtract(dir.scale(t)).length();
			if (perp < 0.3 + 0.035 * t && perp < bestPerp) {
				bestPerp = perp;
				bestT = t;
				best = p;
			}
		}
		if (best != null) {
			// probably looking at a player, not the block
			for (Player pl : players) {
				Vec3 to = pl.getEyePosition().subtract(eye);
				double t = to.dot(dir);
				if (t > 0 && t < bestT + 0.5 && to.subtract(dir.scale(t)).length() < 0.6) {
					best = null;
					break;
				}
			}
		}
		if (best != null && best.equals(info.gazeAt)) info.gazeTicks++;
		else {
			info.gazeAt = best;
			info.gazeTicks = best == null ? 0 : 1;
		}
		if (best == null || info.gazeTicks < GAZE_TICKS || v.isBaby()) return;

		Station st = stations.get(best);
		if (job.is(VillagerProfession.NONE)) {
			if (!best.equals(info.wants)) {
				chat("§e" + info.label + " (no job) is staring at the " + st.name + " at " + xyz(best) + "§r, "
						+ String.format("%.1f", Math.sqrt(v.distanceToSqr(Vec3.atCenterOf(best)))) + " blocks away: it has claimed it and is trying to reach it");
			}
			info.wants = best;
			info.wantsSeen = tick;
		} else if (!job.is(VillagerProfession.NITWIT) && jobKey(st.job).equals(jobKey(job))) {
			if (!best.equals(info.link) && info.gazeTicks == GAZE_TICKS * 2) {
				setLink(info, best, "seen working at it");
				chat(info.label + " (" + jobName(job) + ") is using the " + st.name + " at " + xyz(best) + ", so that one is taken");
			}
		}
	}

	private static void scan(ClientLevel level, LocalPlayer me) {
		BlockPos c = me.blockPosition();
		Map<BlockPos, Station> found = new HashMap<>();
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int y = -SCAN_V; y <= SCAN_V; y++) {
			for (int x = -SCAN_H; x <= SCAN_H; x++) {
				for (int z = -SCAN_H; z <= SCAN_H; z++) {
					m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
					BlockState s = level.getBlockState(m);
					if (s.isAir() || !PoiTypes.hasPoi(s)) continue;
					Holder<VillagerProfession> job = jobFor(PoiTypes.forState(s));
					if (job != null) found.put(m.immutable(), new Station(job, s.getBlock().getName().getString()));
				}
			}
		}
		int minY = c.getY() - SCAN_V, maxY = c.getY() + SCAN_V;
		for (Iterator<Map.Entry<BlockPos, Station>> it = stations.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<BlockPos, Station> e = it.next();
			BlockPos p = e.getKey();
			boolean inBox = Math.abs(p.getX() - c.getX()) <= SCAN_H && Math.abs(p.getZ() - c.getZ()) <= SCAN_H && p.getY() >= minY && p.getY() <= maxY;
			if (!inBox) continue;
			Station now = found.get(p);
			if (now == null || !jobKey(now.job).equals(jobKey(e.getValue().job))) {
				it.remove();
				for (VInfo v : villagers.values()) {
					if (p.equals(v.link)) {
						v.link = null;
						chat(e.getValue().name + " at " + xyz(p) + " is gone; " + v.label + " is unlinked");
					}
					if (p.equals(v.wants)) v.wants = null;
				}
			}
		}
		for (Map.Entry<BlockPos, Station> e : found.entrySet()) {
			Station old = stations.get(e.getKey());
			if (old != null) continue;
			Station st = e.getValue();
			if (scannedOnce && e.getKey().distToCenterSqr(me.position()) < 8 * 8) {
				st.placedTick = tick;
				chat("New " + st.name + " at " + xyz(e.getKey()) + ": watching who claims it");
			}
			stations.put(e.getKey(), st);
		}
		scannedOnce = true;

		for (Map.Entry<BlockPos, Station> e : stations.entrySet()) {
			Station st = e.getValue();
			if (st.placedTick < 0 || st.warned || tick - st.placedTick < UNCLAIMED_WARN) continue;
			if (holder(e.getKey()) != null || wanter(e.getKey()) != null) {
				st.placedTick = -1;
				continue;
			}
			st.warned = true;
			chat("§6Nobody in view has claimed the " + st.name + " at " + xyz(e.getKey()) + " after 30 s.§r A villager you can't see may hold it, or no jobless adult villager can walk to it.");
		}
	}

	private static Holder<VillagerProfession> jobFor(Optional<Holder<PoiType>> poi) {
		if (poi.isEmpty()) return null;
		String key = poi.get().getRegisteredName();
		if (jobForPoi.containsKey(key)) return jobForPoi.get(key);
		Holder<VillagerProfession> hit = null;
		for (Holder<VillagerProfession> p : BuiltInRegistries.VILLAGER_PROFESSION.listElements().toList()) {
			if (p.is(VillagerProfession.NONE) || p.is(VillagerProfession.NITWIT)) continue;
			if (p.value().heldJobSite().test(poi.get())) {
				hit = p;
				break;
			}
		}
		jobForPoi.put(key, hit);
		if (hit != null) jobForPoi.put(hit.getRegisteredName(), hit);
		return hit;
	}

	private static VInfo holder(BlockPos p) {
		for (VInfo v : villagers.values()) if (p.equals(v.link)) return v;
		return null;
	}

	private static VInfo wanter(BlockPos p) {
		for (VInfo v : villagers.values()) if (p.equals(v.wants)) return v;
		return null;
	}

	private static void draw(LocalPlayer me, List<Villager> list) {
		Vec3 eyeMe = me.getEyePosition();
		for (Villager v : list) {
			if (v.distanceTo(me) > LABEL_RANGE) continue;
			VInfo info = villagers.get(v.getId());
			if (info == null) continue;
			VillagerData d = v.getVillagerData();
			Holder<VillagerProfession> job = d.profession();
			String text, sub = null;
			int color, subColor = GRAY;
			if (v.isBaby()) {
				text = info.label + " baby";
				color = GRAY;
			} else if (job.is(VillagerProfession.NONE)) {
				text = info.label + " no job";
				color = info.wants != null ? YELLOW : WHITE;
				if (info.wants != null) {
					sub = "heading for " + stationName(info.wants);
					subColor = YELLOW;
				}
			} else if (job.is(VillagerProfession.NITWIT)) {
				text = info.label + " nitwit";
				color = GRAY;
				sub = "never works";
			} else {
				boolean traded = d.level() >= 2 || info.knownXp > 0;
				text = info.label + " " + jobName(job) + " L" + d.level();
				color = traded ? GOLD : AQUA;
				if (traded) {
					sub = "traded: locked";
					subColor = GOLD;
				} else if (info.knownXp == 0) {
					sub = "never traded: rerollable";
					subColor = GREEN;
				} else sub = "open trades to check";
				if (info.link == null) sub += ", block unknown";
			}
			Vec3 top = v.position().add(0, v.getBbHeight() + 0.55, 0);
			if (cfg().overlayLabels) {
				Gizmos.billboardText(text, top, TextGizmo.Style.forColorAndCentered(color).withScale(0.3f)).setAlwaysOnTop();
				if (sub != null) Gizmos.billboardText(sub, top.add(0, -0.18, 0), TextGizmo.Style.forColorAndCentered(subColor).withScale(0.22f)).setAlwaysOnTop();
			}
			if (cfg().overlayLines) {
				if (info.link != null) Gizmos.line(v.getEyePosition(), Vec3.atCenterOf(info.link), GREEN, 2.5f).setAlwaysOnTop();
				if (info.wants != null) Gizmos.line(v.getEyePosition(), Vec3.atCenterOf(info.wants), YELLOW, 2.5f).setAlwaysOnTop();
			}
		}

		if (!cfg().overlayBlocks) return;
		for (Map.Entry<BlockPos, Station> e : stations.entrySet()) {
			BlockPos p = e.getKey();
			if (Vec3.atCenterOf(p).distanceTo(eyeMe) > LABEL_RANGE) continue;
			Station st = e.getValue();
			VInfo h = holder(p), w = h == null ? wanter(p) : null;
			String text;
			int color;
			if (h != null) {
				text = st.name + ": taken by " + h.label;
				color = GREEN;
			} else if (w != null) {
				text = st.name + ": claimed by " + w.label + " (on its way)";
				color = YELLOW;
			} else if (st.placedTick >= 0) {
				text = st.name + ": no claim seen (" + (tick - st.placedTick) / 20 + " s)";
				color = st.warned ? RED : WHITE;
			} else {
				text = st.name + ": owner unknown";
				color = GRAY;
			}
			Gizmos.cuboid(p, 0.02f, GizmoStyle.stroke(color, 2f)).setAlwaysOnTop();
			Gizmos.billboardText(text, Vec3.atCenterOf(p).add(0, 0.95, 0), TextGizmo.Style.forColorAndCentered(color).withScale(0.3f)).setAlwaysOnTop();
		}
	}

	static void chat(String msg) {
		if (!cfg().overlay || !cfg().overlayChat) return;
		if (cfg().overlayQuietWhileSearching && TradeFinder.state != TradeState.IDLE) return;
		say(msg);
	}

	static void say(String msg) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui != null && mc.player != null) mc.gui.getChat().addClientSystemMessage(Component.literal("§d[Villagers]§r " + msg));
	}

	private static String jobKey(Holder<VillagerProfession> h) {
		return h.getRegisteredName();
	}

	private static String jobName(Holder<VillagerProfession> h) {
		return h == null ? "?" : prettyKey(h.getRegisteredName());
	}

	private static String prettyKey(String key) {
		if (key == null) return "?";
		String path = key.substring(key.indexOf(':') + 1).replace('_', ' ');
		return path.isEmpty() ? path : Character.toUpperCase(path.charAt(0)) + path.substring(1);
	}

	private static String stationName(BlockPos p) {
		Station st = stations.get(p);
		return st == null ? "job block" : st.name.toLowerCase();
	}

	private static String xyz(BlockPos p) {
		return p.getX() + " " + p.getY() + " " + p.getZ();
	}
}
