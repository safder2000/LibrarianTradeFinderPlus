package de.greenman999.librariantradefinder.screens;

import de.greenman999.librariantradefinder.LibrarianTradeFinder;
import de.greenman999.librariantradefinder.TradeFinder;
import de.greenman999.librariantradefinder.config.TradeFinderConfig.EnchantmentOption;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ControlUi extends Screen {

	private final Screen parent;
	private EnchantmentList enchantments;
	private EditBox search;

	public ControlUi(Screen parent) {
		super(Component.translatable("tradefinderui.screen.title"));
		this.parent = parent;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
		this.extractBackground(context, mouseX, mouseY, delta);
		int mid = this.width / 2;
		context.fill(mid, 4, mid + 1, this.height - 5, 0xFFC7C0C0);
		context.fill(5, 5, mid - 5, 20, 0xAFC7C0C0);
		context.text(Minecraft.getInstance().font, Component.translatable("tradefinderui.enchantments.title")
				.append(Component.literal("  " + enchantments.selectedCount() + " selected").withStyle(ChatFormatting.GREEN)), 9, 9, 0xFFFFFFFF);
		context.fill(mid + 6, 5, this.width - 5, 20, 0x3FC7C0C0);
		context.text(Minecraft.getInstance().font, Component.translatable("tradefinderui.options.title"), mid + 10, 9, 0xFFFFFFFF);
		for (Renderable drawable : this.renderables) {
			drawable.extractRenderState(context, mouseX, mouseY, delta);
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		if (this.minecraft != null && this.minecraft.level == null) {
			this.extractPanorama(context, deltaTicks);
		} else {
			context.fill(0, 0, this.width, this.height, 0x90202020);
		}
		this.extractMenuBackground(context);
	}

	@Override
	protected void init() {
		int mid = this.width / 2;
		String oldSearch = search != null ? search.getValue() : "";

		this.addRenderableWidget(Button.builder(Component.translatable("tradefinderui.reset"), b -> {
			for (EnchantmentOption o : LibrarianTradeFinder.getConfig().enchantments.values()) {
				o.enabled = false;
				o.level = o.enchantment.getMaxLevel();
				o.maxPrice = 64;
			}
			enchantments.refresh();
		}).bounds(mid - 5 - 54, 5, 54, 15).tooltip(Tooltip.create(Component.translatable("tradefinderui.reset.tooltip"))).build());

		search = new EditBox(this.font, 6, 24, mid - 12, 16, Component.literal("Search"));
		search.setHint(Component.literal("Search enchantments...").withStyle(ChatFormatting.DARK_GRAY));
		search.setValue(oldSearch);
		this.addRenderableWidget(search);

		enchantments = new EnchantmentList(this.minecraft, mid - 6, this.height - 44 - 30, 44);
		enchantments.setX(3);
		enchantments.setFilter(oldSearch);
		search.setResponder(enchantments::setFilter);
		this.addRenderableWidget(enchantments);

		OptionsList options = new OptionsList(this.minecraft, mid - 8, this.height - 24 - 30, 24);
		options.setX(mid + 4);
		this.addRenderableWidget(options);

		this.addRenderableWidget(Button.builder(Component.translatable("tradefinderui.buttons.save"), b -> {
			LibrarianTradeFinder.getConfig().save();
			if (this.minecraft != null) this.minecraft.setScreen(this.parent);
		}).bounds(mid + 6, this.height - 25, mid / 2 - 9, 20).build());

		this.addRenderableWidget(Button.builder(Component.translatable("tradefinderui.buttons.start").withStyle(ChatFormatting.GREEN), b -> {
			LibrarianTradeFinder.getConfig().save();
			if (this.minecraft != null) this.minecraft.setScreen(this.parent);
			TradeFinder.searchList();
		}).bounds(mid + mid / 2, this.height - 25, mid / 2 - 5, 20).build());
	}

	@Override
	public void onClose() {
		LibrarianTradeFinder.getConfig().save();
		super.onClose();
	}
}
