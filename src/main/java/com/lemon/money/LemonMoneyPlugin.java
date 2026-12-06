package com.lemon.money;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

public class LemonMoneyPlugin extends JavaPlugin implements Listener, TabCompleter {

    private static final String LEMON_MOB_META = "lemonmoney_mob";

    private Economy economy;
    private BukkitTask autoSpawnTask;
    private final List<EntityType> mobPool = Arrays.asList(
            EntityType.CHICKEN,
            EntityType.COW,
            EntityType.SHEEP
    );
    private final List<String> subCommands = Arrays.asList(
            "create",
            "delete",
            "spawn",
            "setmoney",
            "setinterval",
            "list",
            "reload"
    );

    @Override
    public void onEnable() {
        saveDefaultConfig();

        if (!setupEconomy()) {
            getLogger().severe("Vault or Economy plugin (such as EssentialsX) not found! Disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getServer().getPluginManager().registerEvents(this, this);
        if (getCommand("lemonmoney") != null) {
            getCommand("lemonmoney").setTabCompleter(this);
        }

        restartAutoSpawnTask();
        getLogger().info("LemonMoney v" + getDescription().getVersion() + " enabled successfully!");
    }

    @Override
    public void onDisable() {
        if (autoSpawnTask != null) {
            autoSpawnTask.cancel();
            autoSpawnTask = null;
        }
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            return false;
        }
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            return false;
        }
        economy = rsp.getProvider();
        return economy != null;
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    private String toSmallCaps(String input) {
        StringBuilder out = new StringBuilder(input.length());
        for (char c : input.toLowerCase(Locale.ROOT).toCharArray()) {
            switch (c) {
                case 'a' -> out.append('ᴀ');
                case 'b' -> out.append('ʙ');
                case 'c' -> out.append('ᴄ');
                case 'd' -> out.append('ᴅ');
                case 'e' -> out.append('ᴇ');
                case 'f' -> out.append('ꜰ');
                case 'g' -> out.append('ɢ');
                case 'h' -> out.append('ʜ');
                case 'i' -> out.append('ɪ');
                case 'j' -> out.append('ᴊ');
                case 'k' -> out.append('ᴋ');
                case 'l' -> out.append('ʟ');
                case 'm' -> out.append('ᴍ');
                case 'n' -> out.append('ɴ');
                case 'o' -> out.append('ᴏ');
                case 'p' -> out.append('ᴘ');
                case 'q' -> out.append('ǫ');
                case 'r' -> out.append('ʀ');
                case 's' -> out.append('ꜱ');
                case 't' -> out.append('ᴛ');
                case 'u' -> out.append('ᴜ');
                case 'v' -> out.append('ᴠ');
                case 'w' -> out.append('ᴡ');
                case 'x' -> out.append('x');
                case 'y' -> out.append('ʏ');
                case 'z' -> out.append('ᴢ');
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    private String formatNumber(double value) {
        if (value == Math.rint(value)) {
            return String.valueOf((long) value);
        }
        return String.valueOf(Math.round(value * 100.0) / 100.0);
    }

    /**
     * Formats time durations with suffixes:
     * - hours -> "h" (e.g. 1h)
     * - minutes -> "mn" (e.g. 1mn)
     * - seconds -> "s" (e.g. 60s)
     */
    public String formatDurationSuffix(double minutes) {
        if (minutes <= 0) {
            return "0s";
        }
        long totalSeconds = Math.max(1L, Math.round(minutes * 60.0));
        if (totalSeconds >= 3600L && totalSeconds % 3600L == 0L) {
            return (totalSeconds / 3600L) + "h";
        }
        if (totalSeconds >= 60L && totalSeconds % 60L == 0L) {
            return (totalSeconds / 60L) + "mn";
        }
        return totalSeconds + "s";
    }

    private double getMobHealth(EntityType type) {
        String key = type.name();
        double defaultHealth = switch (type) {
            case CHICKEN -> 4.0;
            case COW, SHEEP -> 10.0;
            default -> 10.0;
        };
        double health = getConfig().getDouble("mob-health." + key, defaultHealth);
        return Math.max(1.0, health);
    }

    private void applyMobHealth(LivingEntity living, EntityType type) {
        double maxHealth = getMobHealth(type);
        AttributeInstance attr = living.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        if (attr != null) {
            attr.setBaseValue(maxHealth);
        }
        living.setHealth(Math.min(maxHealth, attr != null ? attr.getValue() : maxHealth));
    }

    private String buildMobHologram(EntityType type) {
        String key = type.name();
        double min = getConfig().getDouble("mob-rewards." + key + ".min", 1000.0);
        double max = getConfig().getDouble("mob-rewards." + key + ".max", 2000.0);
        double hp = getMobHealth(type);

        String defaultLabel = "&e" + toSmallCaps(key);
        String mobLabel = getConfig().getString("mob-labels." + key, defaultLabel);
        String format = getConfig().getString(
                "hologram-format",
                "&fᴍᴏɴᴇʏ &7| &e{mob} &7(&a${min}&7-&a${max}&7) &7[&c❤ {hp}&7]"
        );

        String formatted = format
                .replace("{mob}", mobLabel)
                .replace("{min}", formatNumber(min))
                .replace("{max}", formatNumber(max))
                .replace("{hp}", formatNumber(hp));

        return color(formatted);
    }

    public void restartAutoSpawnTask() {
        if (autoSpawnTask != null) {
            autoSpawnTask.cancel();
            autoSpawnTask = null;
        }

        boolean enabled = getConfig().getBoolean("auto-spawn.enabled", true);
        double minutes = getConfig().getDouble("auto-spawn.interval-minutes", 2.0);
        if (!enabled || minutes <= 0) {
            return;
        }

        long periodTicks = Math.max(20L, Math.round(minutes * 60.0 * 20.0));
        autoSpawnTask = Bukkit.getScheduler().runTaskTimer(this, this::spawnAllZones, periodTicks, periodTicks);
    }

    public void spawnAllZones() {
        ConfigurationSection zonesSec = getConfig().getConfigurationSection("zones");
        if (zonesSec == null) {
            return;
        }

        int defaultAmount = getConfig().getInt("default-spawn-amount", 5);
        for (String zoneName : zonesSec.getKeys(false)) {
            ConfigurationSection sec = zonesSec.getConfigurationSection(zoneName);
            if (sec == null) {
                continue;
            }
            int amount = sec.getInt("amount", defaultAmount);
            spawnInZone(zoneName, amount);
        }
    }

    private boolean spawnInZone(String zoneName, int amount) {
        ConfigurationSection sec = getConfig().getConfigurationSection("zones." + zoneName.toLowerCase(Locale.ROOT));
        if (sec == null) {
            return false;
        }

        String worldName = sec.getString("world");
        World world = (worldName != null) ? Bukkit.getWorld(worldName) : null;
        if (world == null) {
            return false;
        }

        Location baseLoc = new Location(
                world,
                sec.getDouble("x"),
                sec.getDouble("y"),
                sec.getDouble("z")
        );

        int safeAmount = Math.max(1, amount);
        for (int i = 0; i < safeAmount; i++) {
            double offsetX = ThreadLocalRandom.current().nextDouble(-1.5, 1.5);
            double offsetZ = ThreadLocalRandom.current().nextDouble(-1.5, 1.5);
            Location spawnLoc = baseLoc.clone().add(offsetX, 0.2, offsetZ);

            EntityType chosen = mobPool.get(ThreadLocalRandom.current().nextInt(mobPool.size()));
            Entity spawned = world.spawnEntity(spawnLoc, chosen);

            if (spawned instanceof LivingEntity living) {
                living.setMetadata(LEMON_MOB_META, new FixedMetadataValue(this, true));
                applyMobHealth(living, chosen);
                living.setCustomName(buildMobHologram(chosen));
                living.setCustomNameVisible(true);
            }
        }
        return true;
    }

    private void sendAllCommandsHelp(CommandSender sender) {
        String ver = getDescription().getVersion();
        double interval = getConfig().getDouble("auto-spawn.interval-minutes", 2.0);
        String suffix = formatDurationSuffix(interval);
        sender.sendMessage(color("&fʟᴇᴍᴏɴ ᴍᴏɴᴇʏ &7v" + ver + " &8(&7" + suffix + "&8)"));
        sender.sendMessage(color("&f/lemonmoney create <zone> [minutes] [amount] &7- &8create zone"));
        sender.sendMessage(color("&f/lemonmoney delete <zone> &7- &8delete zone"));
        sender.sendMessage(color("&f/lemonmoney spawn <zone> [amount] &7- &8spawn mobs"));
        sender.sendMessage(color("&f/lemonmoney setmoney <CHICKEN|COW|SHEEP> <min> <max> &7- &8set money"));
        sender.sendMessage(color("&f/lemonmoney setinterval <minutes> &7- &8set timer (1h / 1mn / 60s)"));
        sender.sendMessage(color("&f/lemonmoney list &7- &8list zones"));
        sender.sendMessage(color("&f/lemonmoney reload &7- &8reload config"));
    }

    @EventHandler
    public void onMobDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (!mobPool.contains(entity.getType())) {
            return;
        }

        // Prevent all item & experience drops so kills never clutter drops
        if (getConfig().getBoolean("no-drops", true)) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }

        Player killer = entity.getKiller();
        if (killer == null) {
            return;
        }

        String mobKey = entity.getType().name();
        double min = getConfig().getDouble("mob-rewards." + mobKey + ".min", 0.0);
        double max = getConfig().getDouble("mob-rewards." + mobKey + ".max", 0.0);

        if (max < min) {
            double tmp = min;
            min = max;
            max = tmp;
        }

        double reward = (max == min)
                ? min
                : ThreadLocalRandom.current().nextDouble(min, max);
        reward = Math.round(reward * 100.0) / 100.0;

        if (reward > 0) {
            economy.depositPlayer(killer, reward);
            String defaultLabel = toSmallCaps(mobKey);
            String mobLabel = getConfig().getString("mob-labels." + mobKey, defaultLabel);
            // Soft white & light-gray with subtle dark/black accent, non-bold, lowercase
            String msg = getConfig().getString(
                    "kill-message",
                    "&f+ &a${amount} &8| &fkilled &7" + toSmallCaps("{mob}")
            );
            String resolvedLabel = toSmallCaps(ChatColor.stripColor(color(mobLabel)).toLowerCase(Locale.ROOT));
            killer.sendMessage(color(msg
                    .replace("{amount}", formatNumber(reward))
                    .replace("{mob}", resolvedLabel)));
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("lemonmoney")) {
            return false;
        }

        if (args.length == 0) {
            sendAllCommandsHelp(sender);
            return true;
        }

        if (!sender.hasPermission("lemonmoney.admin")) {
            sender.sendMessage(color("&7you do not have &8permission&7."));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        if (sub.equals("reload")) {
            reloadConfig();
            restartAutoSpawnTask();
            sender.sendMessage(color("&f" + toSmallCaps("reloaded") + " &8| &7config updated."));
            return true;
        }

        if (sub.equals("list")) {
            ConfigurationSection zonesSec = getConfig().getConfigurationSection("zones");
            if (zonesSec == null || zonesSec.getKeys(false).isEmpty()) {
                sender.sendMessage(color("&7no " + toSmallCaps("zones") + " &8found."));
                return true;
            }
            double interval = getConfig().getDouble("auto-spawn.interval-minutes", 2.0);
            String timeLabel = formatDurationSuffix(interval);
            sender.sendMessage(color("&f" + toSmallCaps("zones") + " &8(&7" + timeLabel + "&8): &f" + String.join("&8, &f", zonesSec.getKeys(false))));
            return true;
        }

        if (sub.equals("setinterval")) {
            if (args.length < 2) {
                sender.sendMessage(color("&7usage: &f/lemonmoney setinterval <minutes> &8(e.g. 1, 0.5, 60)"));
                return true;
            }
            double minutes;
            try {
                minutes = Double.parseDouble(args[1]);
            } catch (NumberFormatException e) {
                sender.sendMessage(color("&7invalid &8number&7."));
                return true;
            }
            if (minutes <= 0) {
                sender.sendMessage(color("&7timer must be &8> 0&7."));
                return true;
            }
            getConfig().set("auto-spawn.enabled", true);
            getConfig().set("auto-spawn.interval-minutes", minutes);
            saveConfig();
            restartAutoSpawnTask();
            sender.sendMessage(color("&f" + toSmallCaps("timer") + " &8| &7set to &f" + formatDurationSuffix(minutes)));
            return true;
        }

        if (sub.equals("setmoney")) {
            if (args.length < 4) {
                sender.sendMessage(color("&7usage: &f/lemonmoney setmoney <CHICKEN|COW|SHEEP> <min> <max>"));
                return true;
            }
            String mobKey = args[1].toUpperCase(Locale.ROOT);
            EntityType type;
            try {
                type = EntityType.valueOf(mobKey);
            } catch (IllegalArgumentException e) {
                sender.sendMessage(color("&7invalid mob. use &fCHICKEN&8, &fCOW&8, &fSHEEP"));
                return true;
            }
            if (!mobPool.contains(type)) {
                sender.sendMessage(color("&7invalid mob. use &fCHICKEN&8, &fCOW&8, &fSHEEP"));
                return true;
            }

            double min;
            double max;
            try {
                min = Double.parseDouble(args[2]);
                max = Double.parseDouble(args[3]);
            } catch (NumberFormatException e) {
                sender.sendMessage(color("&7min and max must be &8numbers&7."));
                return true;
            }

            if (min < 0 || max < min) {
                sender.sendMessage(color("&7max must be &8>= min&7."));
                return true;
            }

            getConfig().set("mob-rewards." + mobKey + ".min", min);
            getConfig().set("mob-rewards." + mobKey + ".max", max);
            saveConfig();

            sender.sendMessage(color("&f" + toSmallCaps("reward") + " &8| &f" + toSmallCaps(mobKey)
                    + " &7$" + formatNumber(min) + "&8-&7$" + formatNumber(max)));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(color("&7in-game &8only&7."));
            return true;
        }

        if (sub.equals("create")) {
            if (args.length < 2) {
                player.sendMessage(color("&7usage: &f/lemonmoney create <zone> [minutes] [amount]"));
                return true;
            }
            String zoneName = args[1].toLowerCase(Locale.ROOT);
            Location loc = player.getLocation();
            World world = loc.getWorld();
            if (world == null) {
                player.sendMessage(color("&7world &8not found&7."));
                return true;
            }

            if (args.length >= 3) {
                try {
                    double minutes = Double.parseDouble(args[2]);
                    if (minutes > 0) {
                        getConfig().set("auto-spawn.enabled", true);
                        getConfig().set("auto-spawn.interval-minutes", minutes);
                    }
                } catch (NumberFormatException ignored) {
                }
            }

            int amount = getConfig().getInt("default-spawn-amount", 5);
            if (args.length >= 4) {
                try {
                    amount = Math.max(1, Integer.parseInt(args[3]));
                } catch (NumberFormatException ignored) {
                }
            }

            String path = "zones." + zoneName;
            getConfig().set(path + ".world", world.getName());
            getConfig().set(path + ".x", loc.getX());
            getConfig().set(path + ".y", loc.getY());
            getConfig().set(path + ".z", loc.getZ());
            getConfig().set(path + ".amount", amount);
            saveConfig();
            restartAutoSpawnTask();

            double interval = getConfig().getDouble("auto-spawn.interval-minutes", 2.0);
            player.sendMessage(color("&f" + toSmallCaps("created") + " &8| &f" + toSmallCaps(zoneName)
                    + " &8(&7" + formatDurationSuffix(interval) + "&8, &f" + amount + "&8)"));
            return true;
        }

        if (sub.equals("delete")) {
            if (args.length < 2) {
                player.sendMessage(color("&7usage: &f/lemonmoney delete <zone>"));
                return true;
            }
            String zoneName = args[1].toLowerCase(Locale.ROOT);
            if (!getConfig().contains("zones." + zoneName)) {
                player.sendMessage(color("&7zone &f" + toSmallCaps(zoneName) + " &8not found&7."));
                return true;
            }
            getConfig().set("zones." + zoneName, null);
            saveConfig();
            player.sendMessage(color("&f" + toSmallCaps("deleted") + " &8| &f" + toSmallCaps(zoneName)));
            return true;
        }

        if (sub.equals("spawn")) {
            if (args.length < 2) {
                player.sendMessage(color("&7usage: &f/lemonmoney spawn <zone> [amount]"));
                return true;
            }
            String zoneName = args[1].toLowerCase(Locale.ROOT);
            ConfigurationSection sec = getConfig().getConfigurationSection("zones." + zoneName);
            if (sec == null) {
                player.sendMessage(color("&7zone &f" + toSmallCaps(zoneName) + " &8not found&7."));
                return true;
            }

            int amount = sec.getInt("amount", getConfig().getInt("default-spawn-amount", 5));
            if (args.length >= 3) {
                try {
                    amount = Math.max(1, Integer.parseInt(args[2]));
                } catch (NumberFormatException e) {
                    player.sendMessage(color("&7amount must be a &8number&7."));
                    return true;
                }
            }

            if (!spawnInZone(zoneName, amount)) {
                player.sendMessage(color("&7world &8not loaded&7."));
                return true;
            }

            player.sendMessage(color("&f" + toSmallCaps("spawned") + " &8| &f" + amount + " &7in &f" + toSmallCaps(zoneName)));
            return true;
        }

        sendAllCommandsHelp(sender);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!command.getName().equalsIgnoreCase("lemonmoney")) {
            return Collections.emptyList();
        }
        if (!sender.hasPermission("lemonmoney.admin")) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> matches = new ArrayList<>();
            for (String s : subCommands) {
                if (s.startsWith(prefix)) {
                    matches.add(s);
                }
            }
            return matches;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2 && (sub.equals("delete") || sub.equals("spawn"))) {
            ConfigurationSection zonesSec = getConfig().getConfigurationSection("zones");
            if (zonesSec == null) {
                return Collections.emptyList();
            }
            String prefix = args[1].toLowerCase(Locale.ROOT);
            List<String> matches = new ArrayList<>();
            for (String z : zonesSec.getKeys(false)) {
                if (z.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    matches.add(z);
                }
            }
            return matches;
        }

        if (args.length == 2 && sub.equals("setmoney")) {
            String prefix = args[1].toUpperCase(Locale.ROOT);
            List<String> matches = new ArrayList<>();
            for (EntityType type : mobPool) {
                if (type.name().startsWith(prefix)) {
                    matches.add(type.name());
                }
            }
            return matches;
        }

        return Collections.emptyList();
    }
}
