package de.greenman999.librariantradefinder.screens;

import de.greenman999.librariantradefinder.LibrarianTradeFinder;
import de.greenman999.librariantradefinder.config.TradeFinderConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class OptionsList extends ContainerObjectSelectionList<OptionsList.Row> {
	private boolean dirty = true;

	public OptionsList(Minecraft mc, int width, int height, int y) {
		super(mc, width, height, y, 22);
	}

	private static TradeFinderConfig cfg() {
		return LibrarianTradeFinder.getConfig();
	}

	private void rebuild() {
		dirty = false;
		double scroll = scrollAmount();
		clearEntries();
		addEntry(new Header("Search"), 16);
		toggle("Teleport to villager", () -> cfg().tpToVillager, v -> cfg().tpToVillager = v,
				"Teleports you to the villager when the lectern breaks, to grab the dropped lectern. Many servers punish this.");
		toggle("Prevent axe breaking", () -> cfg().preventAxeBreaking, v -> cfg().preventAxeBreaking = v,
				"Never use an axe with 5 or less durability left. With \"Switch axes\" on, another axe is used instead; the search only stops when every axe is worn out.");
		toggle("Switch axes automatically", () -> cfg().autoAxe, v -> cfg().autoAxe = v,
				"Starts with your best axe and, when it breaks or wears out, takes the next one from your hotbar or inventory. Any kind of axe works.");
		toggle("Legit mode", () -> cfg().legitMode, v -> {
			cfg().legitMode = v;
			if (!v) cfg().slowDelay = 0;
			dirty = true;
		}, "Looks at the lectern or villager before using it, so anti-cheats see normal aiming.");
		addEntry(new WidgetRow(new SlowSlider(() -> dirty = true)), 22);
		toggle("Pick up lectern (budget mode)", () -> cfg().pickupLectern, v -> cfg().pickupLectern = v,
				"After breaking the lectern, collect the dropped one: if it lands out of reach, sneak over to it, pick it up and walk back to the stand spot. Lets you reroll with a single lectern. Lecterns anywhere in your inventory are moved to the offhand automatically.");

		toggle("Show skipped books in chat", () -> cfg().showSkipped, v -> cfg().showSkipped = v,
				"While searching, print every book the villager offered and its price, e.g. \"#12 skipped: Unbreaking II for 21\". Yellow marks a wanted enchantment that was too expensive or too low a level.");
		addEntry(new Header("Search markers"), 16);
		toggle("Lectern spot", () -> cfg().markLectern, v -> cfg().markLectern = v,
				"Orange box where the lectern goes. Keep it clear.");
		toggle("Stand spot", () -> cfg().markStand, v -> cfg().markStand = v,
				"Cyan square where you stand while rerolling: the block in front of the lectern. The search walks you back here after picking up a lectern.");
		toggle("Highlight villager", () -> cfg().markVillager, v -> cfg().markVillager = v,
				"Purple box around the librarian being rerolled, with the attempt count.");
		addEntry(new Header("Villager overlay (F7)"), 16);
		toggle("Overlay", () -> cfg().overlay, v -> cfg().overlay = v, "Master switch for everything below. F7 also toggles it.");
		toggle("Villager labels", () -> cfg().overlayLabels, v -> cfg().overlayLabels = v,
				"Job, level and trade state above each villager: rerollable, locked, or no job.");
		toggle("Job block boxes", () -> cfg().overlayBlocks, v -> cfg().overlayBlocks = v,
				"Box and label on lecterns and other job blocks: taken by, claimed by, or owner unknown.");
		toggle("Lines to job blocks", () -> cfg().overlayLines, v -> cfg().overlayLines = v,
				"Green line from a villager to the block it took, yellow to the block it is heading for.");
		toggle("Chat alerts", () -> cfg().overlayChat, v -> cfg().overlayChat = v,
				"Chat messages when a villager takes, claims or loses a job block.");
		toggle("Quiet while searching", () -> cfg().overlayQuietWhileSearching, v -> cfg().overlayQuietWhileSearching = v,
				"No overlay chat messages while the trade finder is rerolling (each reroll would print several).");
		setScrollAmount(scroll);
	}

	private void toggle(String name, Supplier<Boolean> get, Consumer<Boolean> set, String tip) {
		Button[] holder = new Button[1];
		holder[0] = Button.builder(label(name, get.get()), b -> {
			set.accept(!get.get());
			b.setMessage(label(name, get.get()));
		}).bounds(0, 0, 100, 20).tooltip(Tooltip.create(Component.literal(tip))).build();
		addEntry(new WidgetRow(holder[0]), 22);
	}

	private static Component label(String name, boolean on) {
		return Component.literal(name + ": ").append(on ? Component.literal("On").withStyle(ChatFormatting.GREEN) : Component.literal("Off").withStyle(ChatFormatting.RED));
	}

	@Override
	public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		if (dirty) rebuild();
		super.extractWidgetRenderState(g, mouseX, mouseY, delta);
	}

	@Override
	protected void extractListBackground(GuiGraphicsExtractor g) {
	}

	@Override
	protected void extractListSeparators(GuiGraphicsExtractor g) {
	}

	@Override
	public int getRowWidth() {
		return this.width - 14;
	}

	@Override
	protected int scrollBarX() {
		return this.getRight() - 6;
	}

	public abstract static class Row extends ContainerObjectSelectionList.Entry<Row> {
	}

	static class Header extends Row {
		final String text;

		Header(String text) {
			this.text = text;
		}

		@Override
		public void extractContent(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float delta) {
			g.text(Minecraft.getInstance().font, Component.literal(text).withStyle(ChatFormatting.YELLOW), getContentX() + 2, getContentY() + 4, 0xFFFFFFFF);
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return List.of();
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return List.of();
		}
	}

	static class WidgetRow extends Row {
		final AbstractWidget widget;

		WidgetRow(AbstractWidget widget) {
			this.widget = widget;
		}

		@Override
		public void extractContent(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float delta) {
			widget.setX(getContentX());
			widget.setY(getContentY());
			widget.setWidth(getContentWidth());
			widget.extractRenderState(g, mouseX, mouseY, delta);
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return List.of(widget);
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return List.of(widget);
		}
	}

	static class SlowSlider extends AbstractSliderButton {
		static final int MAX = 40;
		private final Runnable onLegitChange;

		SlowSlider(Runnable onLegitChange) {
			super(0, 0, 100, 20, Component.empty(), cfg().slowDelay / (double) MAX);
			this.onLegitChange = onLegitChange;
			updateMessage();
			setTooltip(Tooltip.create(Component.literal("Pause before each step (talk to villager, break, place) and turn smoothly. Slower looks more human. Off is fastest.")));
		}

		int ticks() {
			return (int) Math.round(value * MAX);
		}

		@Override
		protected void updateMessage() {
			int t = ticks();
			setMessage(t == 0 ? Component.literal("Slow mode: ").append(Component.literal("Off").withStyle(ChatFormatting.RED))
					: Component.literal(String.format(Locale.ROOT, "Slow mode: %d ticks (%.2f s) per step", t, t / 20.0)));
		}

		@Override
		protected void applyValue() {
			int t = ticks();
			boolean legitBefore = cfg().legitMode;
			cfg().slowDelay = t;
			if (t > 0) cfg().legitMode = true;
			if (legitBefore != cfg().legitMode) onLegitChange.run();
		}
	}
}
