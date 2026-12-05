package de.greenman999.librariantradefinder.screens;

import de.greenman999.librariantradefinder.LibrarianTradeFinder;
import de.greenman999.librariantradefinder.config.TradeFinderConfig;
import de.greenman999.librariantradefinder.config.TradeFinderConfig.EnchantmentOption;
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
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class EnchantmentList extends ContainerObjectSelectionList<EnchantmentList.Row> {
	static final int ROW = 22, ROW_SELECTED = 46;
	private String filter = "";
	private boolean dirty = true;

	public EnchantmentList(Minecraft mc, int width, int height, int y) {
		super(mc, width, height, y, ROW);
	}

	public void setFilter(String filter) {
		this.filter = filter.toLowerCase(Locale.ROOT).trim();
		this.dirty = true;
	}

	public void refresh() {
		this.dirty = true;
	}

	public int selectedCount() {
		return (int) LibrarianTradeFinder.getConfig().enchantments.values().stream().filter(o -> o.enabled).count();
	}

	private void rebuild() {
		dirty = false;
		double scroll = scrollAmount();
		clearEntries();
		List<EnchantmentOption> opts = new ArrayList<>(LibrarianTradeFinder.getConfig().enchantments.values());
		opts.sort(Comparator.comparing((EnchantmentOption o) -> !o.enabled).thenComparing(EnchantmentList::name));
		for (EnchantmentOption o : opts) {
			if (!filter.isEmpty() && !name(o).toLowerCase(Locale.ROOT).contains(filter)) continue;
			addEntry(new Row(o), o.enabled ? ROW_SELECTED : ROW);
		}
		setScrollAmount(scroll);
	}

	static String name(EnchantmentOption o) {
		return o.enchantment.description().getString();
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

	static String roman(int n) {
		return switch (n) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			case 5 -> "V";
			default -> String.valueOf(n);
		};
	}

	public class Row extends ContainerObjectSelectionList.Entry<Row> {
		final EnchantmentOption opt;
		final Button toggle;
		final Button level;
		final PriceSlider price;
		final List<AbstractWidget> widgets = new ArrayList<>();

		Row(EnchantmentOption opt) {
			this.opt = opt;
			Component label = opt.enabled
					? Component.literal("✔ ").withStyle(ChatFormatting.GREEN).append(opt.enchantment.description().copy().withStyle(ChatFormatting.WHITE))
					: opt.enchantment.description().copy().withStyle(ChatFormatting.GRAY);
			toggle = Button.builder(label, b -> {
				opt.enabled = !opt.enabled;
				refresh();
			}).bounds(0, 0, 100, 20).build();
			widgets.add(toggle);
			if (opt.enabled) {
				int max = opt.enchantment.getMaxLevel();
				level = Button.builder(Component.literal("Lvl " + roman(opt.level) + (opt.level < max ? "+" : "")), b -> {
					opt.setLevel(opt.level >= max ? 1 : opt.level + 1);
					refresh();
				}).bounds(0, 0, 44, 20).tooltip(Tooltip.create(Component.literal(
						"Lowest level to accept (" + roman(opt.level) + (opt.level < max ? " or higher" : "") + "). Click to change."))).build();
				level.active = max > 1;
				widgets.add(level);
				price = new PriceSlider(opt);
				widgets.add(price);
			} else {
				level = null;
				price = null;
			}
		}

		@Override
		public void extractContent(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float delta) {
			int x = getContentX(), y = getContentY(), w = getContentWidth();
			if (opt.enabled) {
				g.fill(x - 2, y - 2, x + w + 2, y + ROW_SELECTED - 4, 0x2A00FF00);
				toggle.setX(x);
				toggle.setY(y);
				toggle.setWidth(w - 48);
				level.setX(x + w - 44);
				level.setY(y);
				price.setX(x);
				price.setY(y + 22);
				price.setWidth(w);
			} else {
				toggle.setX(x);
				toggle.setY(y);
				toggle.setWidth(w);
			}
			for (AbstractWidget wd : widgets) wd.extractRenderState(g, mouseX, mouseY, delta);
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return widgets;
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return widgets;
		}
	}

	static class PriceSlider extends AbstractSliderButton {
		private final EnchantmentOption opt;
		private final int lo, natMax;

		PriceSlider(EnchantmentOption opt) {
			super(0, 0, 100, 20, Component.empty(), 0);
			this.opt = opt;
			this.lo = TradeFinderConfig.minPrice(opt.enchantment, opt.level);
			this.natMax = TradeFinderConfig.maxPrice(opt.enchantment, opt.level);
			this.value = lo >= 64 ? 1 : (opt.maxPrice - lo) / (double) (64 - lo);
			updateMessage();
			setTooltip(Tooltip.create(Component.literal("Highest price you accept, in emeralds. A " + roman(opt.level)
					+ " book costs " + lo + " to " + natMax + " before discounts" + (TradeFinderConfig.priceMultiplier(opt.enchantment) > 1 ? " (double price: treasure enchantment)" : "")
					+ ".")));
		}

		int price() {
			return lo + (int) Math.round(value * (64 - lo));
		}

		@Override
		protected void updateMessage() {
			int p = price();
			String any = p >= natMax ? "  (any " + roman(opt.level) + ")" : "";
			setMessage(Component.literal("Max price: " + p + " emeralds" + any));
		}

		@Override
		protected void applyValue() {
			opt.maxPrice = Mth.clamp(price(), lo, 64);
		}
	}
}
