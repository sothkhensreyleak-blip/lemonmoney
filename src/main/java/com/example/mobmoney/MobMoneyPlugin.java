package com.example.mobmoney;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

public class MobMoneyPlugin extends JavaPlugin implements Listener {

    private Economy economy;
    private final List<EntityType> mobPool = Arrays.asList(
            EntityType.CHICKEN,
            EntityType.COW,
            EntityType.SHEEP
    );

    @Override
    public void onEnable() {
        saveDefaultConfig();

        if (!setupEconomy()) {
            getLogger().severe("រកមិនឃើញ Vault ឬ Economy plugin (ដូចជា EssentialsX)! Plugin នឹងបិទ។");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("MobMoneyPlugin បានដំណើរការដោយជោគជ័យ!");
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
                "&6&lᴍᴏɴᴇʏ &e{mob} &7(&a${min}&7-&a${max}&7)"
        );

        String formatted = format
                .replace("{mob}", mobLabel)
                .replace("{min}", formatNumber(min))
                .replace("{max}", formatNumber(max));

        return color(formatted);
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
                    "&a+ &l${amount} &r&7| &fᴋɪʟʟᴇᴅ &e{mob}"
            );
            killer.sendMessage(color(msg
                    .replace("{amount}", formatNumber(reward))
                    .replace("{mob}", mobLabel)));
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("mobmoney")) {
            return false;
        }

        if (args.length == 0) {
            sender.sendMessage(color("&e/mobmoney &7create <zone> | delete <zone> | spawn <zone> [amount] | setmoney <mob> <min> <max> | reload"));
            return true;
        }

        if (!sender.hasPermission("mobmoney.admin")) {
            sender.sendMessage(color("&cអ្នកគ្មានសិទ្ធិប្រើ command នេះទេ។"));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        if (sub.equals("reload")) {
            reloadConfig();
            sender.sendMessage(color("&a&lʀᴇʟᴏᴀᴅ &r&aConfig រួចរាល់!"));
            return true;
        }

        if (sub.equals("setmoney")) {
            if (args.length < 4) {
                sender.sendMessage(color("&cប្រើ: /mobmoney setmoney <CHICKEN|COW|SHEEP> <min> <max>"));
                return true;
            }
            String mobKey = args[1].toUpperCase(Locale.ROOT);
            EntityType type;
            try {
                type = EntityType.valueOf(mobKey);
            } catch (IllegalArgumentException e) {
                sender.sendMessage(color("&cMob មិនត្រឹមត្រូវ! ប្រើបានតែ: CHICKEN, COW, SHEEP"));
                return true;
            }
            if (!mobPool.contains(type)) {
                sender.sendMessage(color("&cMob មិនត្រឹមត្រូវ! ប្រើបានតែ: CHICKEN, COW, SHEEP"));
                return true;
            }

            double min;
            double max;
            try {
                min = Double.parseDouble(args[2]);
                max = Double.parseDouble(args[3]);
            } catch (NumberFormatException e) {
                sender.sendMessage(color("&cMin និង Max ត្រូវតែជាលេខ (ឧទាហរណ៍ 1500 3000)។"));
                return true;
            }

            if (min < 0 || max < min) {
                sender.sendMessage(color("&cMax ត្រូវធំជាង ឬស្មើ Min ហើយមិនត្រូវអវិជ្ជមានទេ។"));
                return true;
            }

            getConfig().set("mob-rewards." + mobKey + ".min", min);
            getConfig().set("mob-rewards." + mobKey + ".max", max);
            saveConfig();

            sender.sendMessage(color("&aបានកំណត់លុយ random សម្រាប់ &e" + toSmallCaps(mobKey)
                    + " &aពី &6$" + formatNumber(min) + " &aទៅ &6$" + formatNumber(max) + "&a!"));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(color("&cCommand create/delete/spawn ប្រើបានតែក្នុងហ្គេមប៉ុណ្ណោះ។"));
            return true;
        }

        if (sub.equals("create")) {
            if (args.length < 2) {
                player.sendMessage(color("&cប្រើ: /mobmoney create <ឈ្មោះកន្លែង>"));
                return true;
            }
            String zoneName = args[1].toLowerCase(Locale.ROOT);
            Location loc = player.getLocation();
            World world = loc.getWorld();
            if (world == null) {
                player.sendMessage(color("&cរកមិនឃើញ World ទេ។"));
                return true;
            }

            String path = "zones." + zoneName;
            getConfig().set(path + ".world", world.getName());
            getConfig().set(path + ".x", loc.getX());
            getConfig().set(path + ".y", loc.getY());
            getConfig().set(path + ".z", loc.getZ());
            saveConfig();

            player.sendMessage(color("&aបានបង្កើត zone &e" + zoneName + " &aរួចរាល់!"));
            return true;
        }

        if (sub.equals("delete")) {
            if (args.length < 2) {
                player.sendMessage(color("&cប្រើ: /mobmoney delete <ឈ្មោះកន្លែង>"));
                return true;
            }
            String zoneName = args[1].toLowerCase(Locale.ROOT);
            if (!getConfig().contains("zones." + zoneName)) {
                player.sendMessage(color("&cរកមិនឃើញ zone &e" + zoneName + " &cទេ។"));
                return true;
            }
            getConfig().set("zones." + zoneName, null);
            saveConfig();
            player.sendMessage(color("&aបានលុប zone &e" + zoneName + " &aរួចរាល់!"));
            return true;
        }

        if (sub.equals("spawn")) {
            if (args.length < 2) {
                player.sendMessage(color("&cប្រើ: /mobmoney spawn <ឈ្មោះកន្លែង> [ចំនួន]"));
                return true;
            }
            String zoneName = args[1].toLowerCase(Locale.ROOT);
            ConfigurationSection sec = getConfig().getConfigurationSection("zones." + zoneName);
            if (sec == null) {
                player.sendMessage(color("&cរកមិនឃើញ zone &e" + zoneName + " &cទេ។"));
                return true;
            }

            int amount = getConfig().getInt("default-spawn-amount", 5);
            if (args.length >= 3) {
                try {
                    amount = Math.max(1, Integer.parseInt(args[2]));
                } catch (NumberFormatException e) {
                    player.sendMessage(color("&cចំនួនត្រូវតែជាលេខ!"));
                    return true;
                }
            }

            String worldName = sec.getString("world");
            World world = (worldName != null) ? Bukkit.getWorld(worldName) : null;
            if (world == null) {
                player.sendMessage(color("&cWorld មិនមាន ឬមិនទាន់ load!"));
                return true;
            }

            Location baseLoc = new Location(
                    world,
                    sec.getDouble("x"),
                    sec.getDouble("y"),
                    sec.getDouble("z")
            );

            for (int i = 0; i < amount; i++) {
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

            player.sendMessage(color("&aបាន spawn &e" + amount + " &amobs នៅ zone &e" + zoneName + "&a!"));
            return true;
        }

        player.sendMessage(color("&e/mobmoney &7create <zone> | delete <zone> | spawn <zone> [amount] | setmoney <mob> <min> <max> | reload"));
        return true;
    }
}
