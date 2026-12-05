package de.greenman999.librariantradefinder.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import de.greenman999.librariantradefinder.LibrarianTradeFinder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.enchantment.Enchantment;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

public class TradeFinderConfig {
    public static final TradeFinderConfig INSTANCE = new TradeFinderConfig();

    public final Path configFile = FabricLoader.getInstance().getConfigDir().resolve("librarian-trade-finder.json");
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public boolean preventAxeBreaking = true;
    public boolean tpToVillager = false;
    public boolean legitMode = true;
    // ticks between steps, 0 = off
    public int slowDelay = 0;
    public boolean pickupLectern = false;
    public boolean showSkipped = true;
    public boolean autoAxe = true;

    public boolean markLectern = true;
    public boolean markStand = true;
    public boolean markVillager = true;

    public boolean overlay = false;
    public boolean overlayLabels = true;
    public boolean overlayBlocks = true;
    public boolean overlayLines = true;
    public boolean overlayChat = true;
    public boolean overlayQuietWhileSearching = true;

    public boolean slowMode() {
        return slowDelay > 0;
    }

    public HashMap<Enchantment, EnchantmentOption> enchantments = new HashMap<>();

    private final HashMap<String, EnchantmentOption> enchantmentConfigs = new HashMap<>();

    private static Registry<Enchantment> currentEnchantmentRegistry;

    private static Registry<Enchantment> getEnchantmentRegistry(boolean refresh) {
        if (refresh || currentEnchantmentRegistry == null) {
            if (currentEnchantmentRegistry == null && !refresh) {
                LibrarianTradeFinder.LOGGER.warn("Enchantment registry is null!");
            }
            assert Minecraft.getInstance().level != null;
            currentEnchantmentRegistry = Minecraft.getInstance().level
                    .registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        }
        return currentEnchantmentRegistry;
    }

    private static Registry<Enchantment> getEnchantmentRegistry() {
        return getEnchantmentRegistry(false);
    }

    public void save() {
        try {
            Files.deleteIfExists(configFile);

            JsonObject json = new JsonObject();
            json.addProperty("configVersion", 1);
            json.addProperty("preventAxeBreaking", preventAxeBreaking);
            json.addProperty("tpToVillager", tpToVillager);
            json.addProperty("legitMode", legitMode);
            json.addProperty("slowMode", slowMode());
            json.addProperty("slowDelay", slowDelay);
            json.addProperty("pickupLectern", pickupLectern);
            json.addProperty("showSkipped", showSkipped);
            json.addProperty("autoAxe", autoAxe);
            json.addProperty("markLectern", markLectern);
            json.addProperty("markStand", markStand);
            json.addProperty("markVillager", markVillager);
            json.addProperty("overlayEnabled", overlay);
            json.addProperty("overlayLabels", overlayLabels);
            json.addProperty("overlayBlocks", overlayBlocks);
            json.addProperty("overlayLines", overlayLines);
            json.addProperty("overlayChat", overlayChat);
            json.addProperty("overlayQuietWhileSearching", overlayQuietWhileSearching);

            JsonObject enchantmentsJson = new JsonObject();

            enchantmentConfigs.forEach((resLocation, enchantmentOption) ->
                    enchantmentsJson.add(resLocation, enchantmentOption.toJson()));

            if (Minecraft.getInstance().level != null) {
                Registry<Enchantment> enchantmentRegistry = getEnchantmentRegistry();
                enchantments.forEach((enchantment, enchantmentOption) -> enchantmentsJson.add(
                        enchantmentRegistry.wrapAsHolder(enchantment).unwrapKey().orElseThrow()
                                .identifier().toString(),
                        enchantmentOption.toJson()));
                json.add("enchantments", enchantmentsJson);
            }

            Files.writeString(configFile, gson.toJson(json));
        } catch (IOException e) {
            LibrarianTradeFinder.LOGGER.error("Failed to save config file", e);
        }
    }

    public void load() {
        try {
            if(!Files.exists(configFile)) {
                Files.createFile(configFile);
                Files.writeString(configFile, "{}");
            }
            JsonObject json = gson.fromJson(Files.readString(configFile), JsonObject.class);

            Registry<Enchantment> enchantmentRegistry = getEnchantmentRegistry(true);

            enchantments.clear();
            enchantmentConfigs.clear();

            if(!(!json.has("configVersion") || json.get("configVersion").getAsInt() != 1)) {
                if (json.has("preventAxeBreaking"))
                    preventAxeBreaking = json.getAsJsonPrimitive("preventAxeBreaking").getAsBoolean();
                if (json.has("tpToVillager"))
                    tpToVillager = json.getAsJsonPrimitive("tpToVillager").getAsBoolean();
                if (json.has("legitMode"))
                    legitMode = json.getAsJsonPrimitive("legitMode").getAsBoolean();
                if (json.has("slowDelay"))
                    slowDelay = Math.max(0, Math.min(40, json.getAsJsonPrimitive("slowDelay").getAsInt()));
                else if (json.has("slowMode") && json.getAsJsonPrimitive("slowMode").getAsBoolean())
                    slowDelay = 3;
                pickupLectern = bool(json, "pickupLectern", pickupLectern);
                showSkipped = bool(json, "showSkipped", showSkipped);
                autoAxe = bool(json, "autoAxe", autoAxe);
                markLectern = bool(json, "markLectern", markLectern);
                markStand = bool(json, "markStand", markStand);
                markVillager = bool(json, "markVillager", markVillager);
                overlay = bool(json, "overlayEnabled", overlay);
                overlayLabels = bool(json, "overlayLabels", overlayLabels);
                overlayBlocks = bool(json, "overlayBlocks", overlayBlocks);
                overlayLines = bool(json, "overlayLines", overlayLines);
                overlayChat = bool(json, "overlayChat", overlayChat);
                overlayQuietWhileSearching = bool(json, "overlayQuietWhileSearching", overlayQuietWhileSearching);
                if (json.has("enchantments")) {
                    JsonObject enchantmentsJson = json.getAsJsonObject("enchantments");
                    enchantmentsJson.entrySet().forEach(entry -> {
                        EnchantmentOption enchantmentOption = EnchantmentOption.fromJson(entry.getValue().getAsJsonObject());
                        if (enchantmentOption != null) {
                            enchantmentConfigs.put(entry.getKey(), enchantmentOption);
                        }
                    });
                }
            }
            
            final TagKey<Enchantment> tradeableTag = TagKey.create(enchantmentRegistry.key(),
                    Identifier.fromNamespaceAndPath("minecraft","tradeable"));
            for (Enchantment enchantment : enchantmentRegistry) {
                ResourceKey<Enchantment> enchantmentKey = enchantmentRegistry.getResourceKey(enchantment).orElseThrow();
                boolean availableAsTrade = enchantmentRegistry.getOrThrow(enchantmentKey).is(tradeableTag);
                if (!availableAsTrade) continue;
                String resLocation = enchantmentKey.identifier().toString();
                EnchantmentOption enchantmentOption =
                        enchantmentConfigs.containsKey(resLocation)
                                ? enchantmentConfigs.get(resLocation)
                                : new EnchantmentOption(enchantment, false);
                enchantmentOption.clampPrice();
                enchantments.put(enchantment, enchantmentOption);
            }

            sortEnchantmentsMap();

            save();
            LibrarianTradeFinder.LOGGER.info("Config file loaded successfully. Enchantments size: {}", enchantments.size());
        } catch (IOException e) {
            LibrarianTradeFinder.LOGGER.error("Failed to load config file", e);
        }
    }

    private static boolean bool(JsonObject json, String key, boolean fallback) {
        return json.has(key) ? json.getAsJsonPrimitive(key).getAsBoolean() : fallback;
    }

    // book price: 2 + 3*level + rand(4 + 10*level), doubled for #double_trade_price, capped at 64
    public static int minPrice(Enchantment enchantment, int level) {
        return Math.min(64, (2 + 3 * level) * priceMultiplier(enchantment));
    }

    public static int maxPrice(Enchantment enchantment, int level) {
        return Math.min(64, (6 + 13 * level) * priceMultiplier(enchantment));
    }

    public static int priceMultiplier(Enchantment enchantment) {
        try {
            return getEnchantmentRegistry().wrapAsHolder(enchantment).is(EnchantmentTags.DOUBLE_TRADE_PRICE) ? 2 : 1;
        } catch (RuntimeException e) {
            return 1;
        }
    }

    private void sortEnchantmentsMap() {
        enchantments = enchantments.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(enchantment -> Enchantment.getFullname(Holder.direct(enchantment), enchantment.getMaxLevel()).copy().withStyle(ChatFormatting.WHITE).getString())))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
    }

    public static class EnchantmentOption {

        public Enchantment enchantment;
        public boolean enabled;
        public int level;
        public int maxPrice;

        EnchantmentOption(Enchantment enchantment, boolean enabled, int level, int maxPrice) {
            this.enchantment = enchantment;
            this.enabled = enabled;
            this.level = level;
            this.maxPrice = maxPrice;
        }

        public EnchantmentOption(Enchantment enchantment, boolean enabled) {
            this(enchantment, enabled, enchantment.getMaxLevel(), 64);
        }

        public static EnchantmentOption fromJson(JsonObject json) {
            ResourceKey<Enchantment> enchantmentKey = ResourceKey.create(Registries.ENCHANTMENT, Identifier.tryParse(json.getAsJsonPrimitive("enchantment").getAsString()));
            Enchantment enchantment = getEnchantmentRegistry().getValue(enchantmentKey);
            if (enchantment == null) return null;
            return new EnchantmentOption(enchantment, json.getAsJsonPrimitive("enabled").getAsBoolean(), json.getAsJsonPrimitive("level").getAsInt(), json.getAsJsonPrimitive("maxPrice").getAsInt());
        }

        public JsonObject toJson() {
            JsonObject json = new JsonObject();
            json.addProperty("enchantment", getEnchantmentRegistry().wrapAsHolder(enchantment).unwrapKey().orElseThrow().identifier().toString());
            json.addProperty("enabled", enabled);
            json.addProperty("level", level);
            json.addProperty("maxPrice", maxPrice);
            return json;
        }

        public void setLevel(int level) {
            this.level = level;
            clampPrice();
        }

        public void clampPrice() {
            level = Math.max(1, Math.min(level, enchantment.getMaxLevel()));
            maxPrice = Math.max(minPrice(enchantment, level), Math.min(64, maxPrice));
        }

        public void setMaxPrice(int maxPrice) {
            this.maxPrice = maxPrice;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public int getLevel() {
            return level;
        }

        public int getMaxPrice() {
            return maxPrice;
        }

        public String getName() {
            return Enchantment.getFullname(Holder.direct(enchantment), level).copy().withStyle(ChatFormatting.WHITE).getString();
        }
    }

}
