package com.lemon.money;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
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

    private String buildMobHologram(EntityType type) {
        String key = type.name();
        double min = getConfig().getDouble("mob-rewards." + key + ".min", 1000.0);
        double max = getConfig().getDouble("mob-rewards." + key + ".max", 2000.0);

        String defaultLabel = "&e" + toSmallCaps(key);
        String mobLabel = getConfig().getString("mob-labels." + key, defaultLabel);
        String format = getConfig().getString(
                "hologram-format",
                "&6ᴍᴏɴᴇʏ &e{mob} &7(&a${min}&7-&a${max}&7)"
        );

        String formatted = format
                .replace("{mob}", mobLabel)
                .replace("{min}", formatNumber(min))
                .replace("{max}", formatNumber(max));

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
                living.setCustomName(buildMobHologram(chosen));
                living.setCustomNameVisible(true);
            }
        }
        return true;
    }

    private void sendAllCommandsHelp(CommandSender sender) {
        String ver = getDescription().getVersion();
        sender.sendMessage(color("&6&lʟᴇᴍᴏɴ ᴍᴏɴᴇʏ &7v" + ver + " &7- &fᴀᴠᴀɪʟᴀʙʟᴇ ᴄᴏᴍᴍᴀɴᴅꜱ:"));
        sender.sendMessage(color("&e/lemonmoney create <zone> [minutes] [amount] &7- create auto-spawn zone"));
        sender.sendMessage(color("&e/lemonmoney delete <zone> &7- delete spawn zone"));
        sender.sendMessage(color("&e/lemonmoney spawn <zone> [amount] &7- spawn mobs now"));
        sender.sendMessage(color("&e/lemonmoney setmoney <CHICKEN|COW|SHEEP> <min> <max> &7- set random money"));
        sender.sendMessage(color("&e/lemonmoney setinterval <minutes> &7- set auto-spawn minutes"));
        sender.sendMessage(color("&e/lemonmoney list &7- list all spawn zones"));
        sender.sendMessage(color("&e/lemonmoney reload &7- reload config"));
    }

    @EventHandler
    public void onMobDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        Player killer = entity.getKiller();

        if (killer == null) {
            return;
        }
        if (!mobPool.contains(entity.getType())) {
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
            String defaultLabel = "&e" + toSmallCaps(mobKey);
            String mobLabel = getConfig().getString("mob-labels." + mobKey, defaultLabel);
            String msg = getConfig().getString(
                    "kill-message",
                    "&a+ ${amount} &7| &fkilled &e{mob}"
            );
            killer.sendMessage(color(msg
                    .replace("{amount}", formatNumber(reward))
                    .replace("{mob}", mobLabel.toLowerCase(Locale.ROOT))));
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
            sender.sendMessage(color("&cyou do not have permission to use this command."));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        if (sub.equals("reload")) {
            reloadConfig();
            restartAutoSpawnTask();
            sender.sendMessage(color("&aʀᴇʟᴏᴀᴅ &7- &aconfig reloaded."));
            return true;
        }

        if (sub.equals("list")) {
            ConfigurationSection zonesSec = getConfig().getConfigurationSection("zones");
            if (zonesSec == null || zonesSec.getKeys(false).isEmpty()) {
                sender.sendMessage(color("&7no spawn zones created yet."));
                return true;
            }
            double interval = getConfig().getDouble("auto-spawn.interval-minutes", 2.0);
            sender.sendMessage(color("&6ᴢᴏɴᴇꜱ &7(auto-spawn every &e" + formatNumber(interval) + "m&7): &f" + String.join(", ", zonesSec.getKeys(false))));
            return true;
        }

        if (sub.equals("setinterval")) {
            if (args.length < 2) {
                sender.sendMessage(color("&cusage: /lemonmoney setinterval <minutes>"));
                return true;
            }
            double minutes;
            try {
                minutes = Double.parseDouble(args[1]);
            } catch (NumberFormatException e) {
                sender.sendMessage(color("&cminutes must be a number (e.g. 1, 2, 5)."));
                return true;
            }
            if (minutes <= 0) {
                sender.sendMessage(color("&cminutes must be greater than 0."));
                return true;
            }
            getConfig().set("auto-spawn.enabled", true);
            getConfig().set("auto-spawn.interval-minutes", minutes);
            saveConfig();
            restartAutoSpawnTask();
            sender.sendMessage(color("&aauto-spawn interval set to &e" + formatNumber(minutes) + " &aminutes."));
            return true;
        }

        if (sub.equals("setmoney")) {
            if (args.length < 4) {
                sender.sendMessage(color("&cusage: /lemonmoney setmoney <CHICKEN|COW|SHEEP> <min> <max>"));
                return true;
            }
            String mobKey = args[1].toUpperCase(Locale.ROOT);
            EntityType type;
            try {
                type = EntityType.valueOf(mobKey);
            } catch (IllegalArgumentException e) {
                sender.sendMessage(color("&cinvalid mob! use: CHICKEN, COW, SHEEP"));
                return true;
            }
            if (!mobPool.contains(type)) {
                sender.sendMessage(color("&cinvalid mob! use: CHICKEN, COW, SHEEP"));
                return true;
            }

            double min;
            double max;
            try {
                min = Double.parseDouble(args[2]);
                max = Double.parseDouble(args[3]);
            } catch (NumberFormatException e) {
                sender.sendMessage(color("&cmin and max must be numbers (e.g. 1500 3000)."));
                return true;
            }

            if (min < 0 || max < min) {
                sender.sendMessage(color("&cmax must be >= min and non-negative."));
                return true;
            }

            getConfig().set("mob-rewards." + mobKey + ".min", min);
            getConfig().set("mob-rewards." + mobKey + ".max", max);
            saveConfig();

            sender.sendMessage(color("&aset random money for &e" + toSmallCaps(mobKey)
                    + " &afrom &a$" + formatNumber(min) + " &ato &a$" + formatNumber(max) + "&a."));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(color("&ccreate, delete, and spawn commands can only be used in-game."));
            return true;
        }

        if (sub.equals("create")) {
            if (args.length < 2) {
                player.sendMessage(color("&cusage: /lemonmoney create <zone> [minutes] [amount]"));
                return true;
            }
            String zoneName = args[1].toLowerCase(Locale.ROOT);
            Location loc = player.getLocation();
            World world = loc.getWorld();
            if (world == null) {
                player.sendMessage(color("&cworld not found."));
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
            player.sendMessage(color("&acreated zone &e" + zoneName + " &a(auto-spawn every &e"
                    + formatNumber(interval) + "m&a, &e" + amount + " &amobs)."));
            return true;
        }

        if (sub.equals("delete")) {
            if (args.length < 2) {
                player.sendMessage(color("&cusage: /lemonmoney delete <zone>"));
                return true;
            }
            String zoneName = args[1].toLowerCase(Locale.ROOT);
            if (!getConfig().contains("zones." + zoneName)) {
                player.sendMessage(color("&czone &e" + zoneName + " &cnot found."));
                return true;
            }
            getConfig().set("zones." + zoneName, null);
            saveConfig();
            player.sendMessage(color("&adeleted zone &e" + zoneName + "&a."));
            return true;
        }

        if (sub.equals("spawn")) {
            if (args.length < 2) {
                player.sendMessage(color("&cusage: /lemonmoney spawn <zone> [amount]"));
                return true;
            }
            String zoneName = args[1].toLowerCase(Locale.ROOT);
            ConfigurationSection sec = getConfig().getConfigurationSection("zones." + zoneName);
            if (sec == null) {
                player.sendMessage(color("&czone &e" + zoneName + " &cnot found."));
                return true;
            }

            int amount = sec.getInt("amount", getConfig().getInt("default-spawn-amount", 5));
            if (args.length >= 3) {
                try {
                    amount = Math.max(1, Integer.parseInt(args[2]));
                } catch (NumberFormatException e) {
                    player.sendMessage(color("&camount must be a number."));
                    return true;
                }
            }

            if (!spawnInZone(zoneName, amount)) {
                player.sendMessage(color("&cworld not found or not loaded."));
                return true;
            }

            player.sendMessage(color("&aspawned &e" + amount + " &amobs in zone &e" + zoneName + "&a."));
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
