package ru.ivbans;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.math.BigInteger;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public final class IVBansPlugin extends JavaPlugin implements TabCompleter {

    private final Map<UUID, BanTask> tasks = new ConcurrentHashMap<>();
    private String banCommand;
    private long defaultDelayMs;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadConfig();
        getCommand("ivban").setExecutor((sender, command, label, args) -> handleBan(sender, args));
        getCommand("ivban").setTabCompleter(this);
        getCommand("ivcancel").setExecutor((sender, command, label, args) -> handleCancel(sender));
        getLogger().info("IV-Bans enabled.");
    }

    @Override
    public void onDisable() {
        tasks.values().forEach(BanTask::cancel);
        tasks.clear();
        getLogger().info("IV-Bans disabled, cancelled all running range bans.");
    }

    private void loadConfig() {
        reloadConfig();
        banCommand = getConfig().getString("ban-command", "/ban {ip} f");
        defaultDelayMs = parseDelayMs(getConfig().getString("delay-ms", "1000"));
    }

    private long parseDelayMs(String raw) {
        if (raw == null) return 1000L;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        double mult = 1.0;
        if (s.endsWith("ms")) {
            s = s.substring(0, s.length() - 2);
        } else if (s.endsWith("s")) {
            mult = 1000.0;
            s = s.substring(0, s.length() - 1);
        }
        try {
            return Math.max(1L, Math.round(Double.parseDouble(s) * mult));
        } catch (NumberFormatException e) {
            return 1000L;
        }
    }

    private boolean handleBan(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§cUsage: /ivban <startIP> <endIP> [delay]");
            return true;
        }

        String startIp = args[0];
        String endIp = args[1];

        BigInteger start = ipToInt(startIp);
        BigInteger end = ipToInt(endIp);

        if (start == null || end == null) {
            sender.sendMessage("§cInvalid IP address. Use format x.x.x.x");
            return true;
        }
        if (start.compareTo(end) > 0) {
            sender.sendMessage("§cStart IP must be <= end IP.");
            return true;
        }

        BigInteger total = end.subtract(start).add(BigInteger.ONE);
        long totalLong = total.longValueExact();
        if (totalLong > 1_000_000L) {
            sender.sendMessage("§cRange too large (max 1,000,000 IPs). Got " + totalLong + ".");
            return true;
        }

        long delayMs = (args.length >= 3) ? parseDelayMs(args[2]) : defaultDelayMs;

        final UUID taskId = UUID.randomUUID();
        BanTask task = new BanTask(taskId, sender, start, end, totalLong, delayMs);
        tasks.put(taskId, task);
        task.start();

        String delayLabel = (delayMs % 1000 == 0) ? (delayMs / 1000 + "s") : (delayMs + "ms");
        sender.sendMessage("§aIV-Bans started: " + startIp + " - " + endIp
                + " (" + totalLong + " IPs), command \"" + banCommand + "\", delay " + delayLabel + ".");
        if (sender instanceof Player) {
            getLogger().info("Range ban started by " + sender.getName() + ": " + startIp + " - " + endIp);
        }
        return true;
    }

    private boolean handleCancel(CommandSender sender) {
        if (tasks.isEmpty()) {
            sender.sendMessage("§cNo running range bans to cancel.");
            return true;
        }
        int count = tasks.size();
        tasks.values().forEach(BanTask::cancel);
        tasks.clear();
        sender.sendMessage("§aCancelled " + count + " running range ban(s).");
        return true;
    }

    private final class BanTask {
        private final UUID id;
        private final CommandSender sender;
        private final BigInteger end;
        private final long total;
        private final long delayMs;
        private final AtomicReference<BigInteger> current;
        private final AtomicBoolean running = new AtomicBoolean(true);
        private final Thread thread;

        BanTask(UUID id, CommandSender sender, BigInteger start, BigInteger end, long total, long delayMs) {
            this.id = id;
            this.sender = sender;
            this.end = end;
            this.total = total;
            this.delayMs = delayMs;
            this.current = new AtomicReference<>(start);
            this.thread = new Thread(this::run, "IV-Bans-" + id.toString().substring(0, 8));
            this.thread.setDaemon(true);
        }

        void start() {
            thread.start();
        }

        void cancel() {
            running.set(false);
            thread.interrupt();
        }

        private void run() {
            BigInteger local = current.get();
            while (running.get() && local.compareTo(end) <= 0) {
                String ip = intToIp(local);

                Bukkit.getScheduler().callSyncMethod(IVBansPlugin.this, () -> {
                    String cmd = banCommand.replace("{ip}", ip);
                    getServer().dispatchCommand(getServer().getConsoleSender(),
                            cmd.startsWith("/") ? cmd.substring(1) : cmd);
                    return true;
                });

                local = local.add(BigInteger.ONE);
                current.set(local);

                if (local.compareTo(end) > 0) break;
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException e) {
                    break;
                }
            }

            if (running.get()) {
                getServer().getScheduler().scheduleSyncDelayedTask(IVBansPlugin.this,
                        () -> sender.sendMessage("§aIV-Bans: finished, executed " + total + " bans."));
            }
            tasks.remove(id);
        }
    }

    private BigInteger ipToInt(String ip) {
        String[] parts = ip.split("\\.");
        if (parts.length != 4) return null;
        try {
            long value = 0;
            for (String part : parts) {
                int octet = Integer.parseInt(part);
                if (octet < 0 || octet > 255) return null;
                value = (value << 8) | octet;
            }
            return BigInteger.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String intToIp(BigInteger ip) {
        BigInteger byteMask = BigInteger.valueOf(255);
        int a = ip.shiftRight(24).and(byteMask).intValue();
        int b = ip.shiftRight(16).and(byteMask).intValue();
        int c = ip.shiftRight(8).and(byteMask).intValue();
        int d = ip.and(byteMask).intValue();
        return a + "." + b + "." + c + "." + d;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("ivban")) {
            switch (args.length) {
                case 1:
                case 2:
                    String prefix = args.length == 1 ? "" : joinMyIp(args[0]);
                    return Arrays.asList(prefix + "0.0.0.0", prefix + "255.255.255.255");
                case 3:
                    return Arrays.asList("10", "100", "500", "1000", "1s");
            }
        }
        return Collections.emptyList();
    }

    private String joinMyIp(String base) {
        return base.endsWith(".") ? base : base + ".";
    }
}