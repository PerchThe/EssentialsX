package com.earth2me.essentials;

import net.ess3.api.IEssentials;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;

public final class PayHistoryManager {

    private static final int MAX_ENTRIES = 10;
    private static volatile PayHistoryManager instance;

    private final IEssentials ess;
    private final File file;
    private final Object lock = new Object();
    private final Object fileLock = new Object();
    private final YamlConfiguration config;
    private long saveVersion = 0L;
    private long lastWrittenVersion = 0L;

    private PayHistoryManager(final IEssentials ess) {
        this.ess = ess;
        this.file = new File(ess.getDataFolder(), "pay_history.yml");
        this.config = file.exists() ? YamlConfiguration.loadConfiguration(file) : new YamlConfiguration();
    }

    public static PayHistoryManager getInstance(final IEssentials ess) {
        if (instance == null) {
            synchronized (PayHistoryManager.class) {
                if (instance == null) {
                    instance = new PayHistoryManager(ess);
                }
            }
        }
        return instance;
    }

    public void recordPayment(final UUID senderId, final String senderName,
                              final UUID targetId, final String targetName,
                              final String formattedAmount, final boolean targetOffline) {
        final String date = new SimpleDateFormat("dd/MM HH:mm").format(new Date());
        final String sentEntry = date + " | Sent " + formattedAmount + " to " + targetName;
        final String recvEntry = date + " | Received " + formattedAmount + " from " + senderName;

        synchronized (lock) {
            appendHistory(senderId, sentEntry);
            appendHistory(targetId, recvEntry);
            if (targetOffline) {
                final String pendingKey = "pending." + targetId;
                final List<String> pending = new ArrayList<>(config.getStringList(pendingKey));
                pending.add(formattedAmount + " from " + senderName + " (" + date + ")");
                while (pending.size() > MAX_ENTRIES) {
                    pending.remove(0);
                }
                config.set(pendingKey, pending);
            }
            saveAsync();
        }
    }

    private void appendHistory(final UUID uuid, final String entry) {
        final String key = "history." + uuid;
        final List<String> list = new ArrayList<>(config.getStringList(key));
        list.add(0, entry);
        while (list.size() > MAX_ENTRIES) {
            list.remove(list.size() - 1);
        }
        config.set(key, list);
    }

    public List<String> getHistory(final UUID uuid) {
        synchronized (lock) {
            return new ArrayList<>(config.getStringList("history." + uuid));
        }
    }

    public void notifyOfflinePayments(final User user) {
        final List<String> pending;
        synchronized (lock) {
            final String key = "pending." + user.getUUID();
            pending = new ArrayList<>(config.getStringList(key));
            if (pending.isEmpty()) {
                return;
            }
            config.set(key, null);
            saveAsync();
        }

        user.sendMessage(ChatColor.translateAlternateColorCodes('&', "&aYou received payments while offline:"));
        for (final String line : pending) {
            user.sendMessage(ChatColor.translateAlternateColorCodes('&', "&8• &f" + line));
        }
    }

    private void saveAsync() {
        final long version = ++saveVersion;
        final String snapshot = config.saveToString();
        ess.runTaskAsynchronously(() -> writeSnapshot(version, snapshot));
    }

    private void writeSnapshot(final long version, final String snapshot) {
        synchronized (fileLock) {
            if (version <= lastWrittenVersion) {
                return;
            }
            try {
                if (file.getParentFile() != null && !file.getParentFile().exists()) {
                    file.getParentFile().mkdirs();
                }
                final Path target = file.toPath();
                final Path temp = target.resolveSibling(file.getName() + ".tmp");
                Files.write(temp, snapshot.getBytes(StandardCharsets.UTF_8));
                try {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (final AtomicMoveNotSupportedException ex) {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                }
                lastWrittenVersion = version;
            } catch (final IOException ex) {
                ess.getLogger().log(Level.WARNING, "Failed to save pay_history.yml", ex);
            }
        }
    }
}
