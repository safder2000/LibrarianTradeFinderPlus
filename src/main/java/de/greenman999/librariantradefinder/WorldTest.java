package de.greenman999.librariantradefinder;

import de.greenman999.librariantradefinder.config.TradeFinderConfig;
import de.greenman999.librariantradefinder.jobsight.JobSight;
import de.greenman999.librariantradefinder.screens.ControlUi;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.LecternBlock;

import java.lang.reflect.Method;

// gradle runWorldtest: one lectern out of pickup range, search with lectern pickup on
final class WorldTest {
	private static int stage, inWorld, wait, startTick = -1, maxTries;
	private static BlockPos lectern;

	static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			try {
				step(mc);
			} catch (Throwable t) {
				t.printStackTrace();
				System.out.println("TF_WORLDTEST_FAIL " + t);
				Runtime.getRuntime().halt(1);
			}
		});
	}

	private static void step(Minecraft mc) throws Exception {
		if (stage == 0 && mc.screen instanceof TitleScreen) {
			CreateWorldScreen.openFresh(mc, () -> {});
			stage = 1;
		} else if (stage == 1 && mc.screen instanceof CreateWorldScreen cws) {
			if (++wait < 20) return;
			WorldCreationUiState ui = cws.getUiState();
			ui.setName("tradefinder-test-" + System.currentTimeMillis());
			ui.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
			ui.setAllowCommands(true);
			ui.setGenerateStructures(false);
			for (WorldCreationUiState.WorldTypeEntry e : ui.getNormalPresetList()) {
				if (e.preset() != null && e.preset().getRegisteredName().endsWith("flat")) ui.setWorldType(e);
			}
			Method m = CreateWorldScreen.class.getDeclaredMethod("onCreate");
			m.setAccessible(true);
			m.invoke(cws);
			stage = 2;
		} else if (stage == 2 && mc.player != null && mc.level != null) {
			mc.options.pauseOnLostFocus = false;
			if (mc.screen != null && !(mc.screen instanceof ControlUi) && !(mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen && startTick >= 0 && inWorld - startTick > 1435)) {
				mc.setScreen(null);
				return;
			}
			inWorld++;
			TradeFinderConfig cfg = LibrarianTradeFinder.getConfig();
			if (inWorld == 40) {
				BlockPos b = mc.player.blockPosition();
				int x = b.getX(), y = b.getY(), z = b.getZ();
				lectern = new BlockPos(x + 4, y, z);
				run(mc, "time set 1000");
				run(mc, "weather clear");
				run(mc, "difficulty peaceful");
				run(mc, String.format("fill %d %d %d %d %d %d minecraft:stone", x - 6, y - 1, z - 6, x + 8, y - 1, z + 6));
				run(mc, String.format("fill %d %d %d %d %d %d minecraft:air", x - 6, y, z - 6, x + 8, y + 4, z + 6));
				run(mc, String.format("fill %d %d %d %d %d %d minecraft:glass hollow", x + 4, y, z - 1, x + 6, y + 2, z + 1));
				run(mc, String.format("setblock %d %d %d minecraft:lectern", x + 4, y, z));
				run(mc, String.format("summon minecraft:villager %s %d %s", x + 5.5, y, z + 0.5));
				run(mc, "clear @p");
				run(mc, "item replace entity @p hotbar.0 with minecraft:iron_axe[damage=248]");
				run(mc, "item replace entity @p inventory.11 with minecraft:diamond_axe");
				run(mc, "item replace entity @p hotbar.5 with minecraft:lectern");
				run(mc, String.format("tp @p %s %d %s facing %s %d %s", x + 1.5, y, z + 0.5, x + 4.5, y, z + 0.5));
			}
			if (inWorld > 60 && startTick < 0) {
				Villager v = JobSight.villagerLinkedTo(lectern);
				if (v != null || inWorld > 600) {
					if (v == null) throw new IllegalStateException("villager never took the lectern");
					mc.player.getInventory().setSelectedSlot(0);
					TradeFinder.villager = v;
					TradeFinder.lecternPos = lectern;
					cfg.pickupLectern = true;
						cfg.autoAxe = true;
						cfg.preventAxeBreaking = true;
					cfg.tpToVillager = false;
					cfg.legitMode = true;
					cfg.slowDelay = 0;
					cfg.enchantments.values().forEach(o -> o.enabled = false);
					cfg.enchantments.values().stream().filter(o -> o.enchantment.description().getString().equals("Mending")).forEach(o -> {
						o.enabled = true;
						o.setLevel(1);
						o.maxPrice = 10;
					});
					cfg.enchantments.values().stream().filter(o -> o.enchantment.description().getString().equals("Unbreaking")).forEach(o -> {
						o.enabled = true;
						o.setLevel(3);
						o.maxPrice = 11;
					});
					System.out.println("TF_WORLDTEST start: villager " + v.getId() + " lectern " + lectern.toShortString() + " lecterns in inventory " + LecternPickup.countLecterns(mc.player));
					TradeFinder.searchList();
						System.out.println("TF_WORLDTEST stand " + (SearchSpot.stand == null ? "none" : SearchSpot.stand.toShortString()) + " player " + mc.player.blockPosition().toShortString() + " state " + TradeFinder.state + " held " + mc.player.getMainHandItem() + " offhand " + mc.player.getOffhandItem());
					startTick = inWorld;
				}
				return;
			}
			if (startTick < 0) return;
			int t = inWorld - startTick;
			maxTries = Math.max(maxTries, TradeFinder.tries);
			if (t % 100 == 0) System.out.println("TF_WORLDTEST t=" + t + " state=" + TradeFinder.state + " tries=" + TradeFinder.tries + " pos=" + String.format("%.2f,%.2f", mc.player.getX(), mc.player.getZ()) + " held=" + mc.player.getMainHandItem() + " offhand=" + mc.player.getOffhandItem()
					+ " lectern placed=" + (mc.level.getBlockState(lectern).getBlock() instanceof LecternBlock) + " in inventory=" + LecternPickup.countLecterns(mc.player));
			if (t == 300) Screenshot.grab(mc.gameDirectory, mc.getMainRenderTarget(), c -> System.out.println("TF_WORLDTEST screenshot (search): " + c.getString()));
			if (t == 1400 || (TradeFinder.state == TradeState.IDLE && t > 5 && t < 1400)) {
				if (TradeFinder.state != TradeState.IDLE) TradeFinder.stop();
				startTick = inWorld - 1401;
				mc.setScreen(new ControlUi(null));
			}
			if (t == 1430) Screenshot.grab(mc.gameDirectory, mc.getMainRenderTarget(), c -> System.out.println("TF_WORLDTEST screenshot (ui): " + c.getString()));
			if (t == 1432) {
				mc.setScreen(null);
				mc.player.connection.sendCommand("tradefinder");
			}
			if (t == 1436) {
				System.out.println("TF_WORLDTEST bare command opened config: " + (mc.screen instanceof ControlUi));
				mc.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true));
			}
			if (t == 1439) Screenshot.grab(mc.gameDirectory, mc.getMainRenderTarget(), c -> System.out.println("TF_WORLDTEST screenshot (pause): " + c.getString()));
			if (t == 1445) {
				System.out.println("TF_WORLDTEST_DONE tries=" + maxTries + " lectern placed=" + (mc.level.getBlockState(lectern).getBlock() instanceof LecternBlock)
						+ " in inventory=" + LecternPickup.countLecterns(mc.player) + " player=" + mc.player.position() + " stand=" + SearchSpot.stand + " held=" + mc.player.getMainHandItem() + " offhand=" + mc.player.getOffhandItem());
				Runtime.getRuntime().halt(0);
			}
		}
		if (stage == 1 && ++wait > 2000) throw new IllegalStateException("stuck creating the world");
	}

	private static void run(Minecraft mc, String cmd) {
		IntegratedServer s = mc.getSingleplayerServer();
		s.execute(() -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), cmd));
	}
}
