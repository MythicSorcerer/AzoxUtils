package com.azox.utils.module.logging;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

final class PlayerLogger {

    private static final DateTimeFormatter DATE_HEADER = DateTimeFormatter.ofPattern("MMM dd yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final File logFile;

    PlayerLogger(File playerdataRoot, UUID playerUuid) {
        File dir = new File(playerdataRoot, playerUuid.toString());
        dir.mkdirs();
        this.logFile = new File(dir, "log.txt");
        writeDateHeaderIfNew();
    }

    void logLogin(String ip, String world, double x, double y, double z) {
        append(String.format("[L] [%s] Login [%s] (%.1f, %.1f, %.1f)", now(), ip, x, y, z));
    }

    void logCommand(String command) {
        append(String.format("[C] [%s] %s", now(), command));
    }

    void logGamemode(String oldGm, String newGm) {
        append(String.format("[G] [%s] %s -> %s", now(), oldGm, newGm));
    }

    void logCreativeItem(ItemStack item, int slot, boolean dropped) {
        String name = item.getType().getKey().getKey();
        int amount = item.getAmount();
        String slotStr = dropped ? "drop" : String.valueOf(slot);
        append(String.format("[T] [%s] Took %s", now(), name));
        append(String.format("- Count %d", amount));
        append(String.format("- Slot %s", slotStr));
        String nbt = nbtSummary(item);
        if (nbt != null) {
            append(String.format("- NBT %s", nbt));
        }
    }

    private static String nbtSummary(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return null;
        StringBuilder sb = new StringBuilder();
        if (meta.hasDisplayName()) {
            sb.append("name=").append(meta.getDisplayName());
        }
        if (meta.hasLore()) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append("lore");
        }
        if (!meta.getEnchants().isEmpty()) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append("ench=");
            var it = meta.getEnchants().entrySet().iterator();
            while (it.hasNext()) {
                var e = it.next();
                sb.append(e.getKey().getKey().getKey()).append(':').append(e.getValue());
                if (it.hasNext()) sb.append(',');
            }
        }
        return sb.isEmpty() ? null : sb.toString();
    }

    private void writeDateHeaderIfNew() {
        if (logFile.exists()) return;
        try (PrintWriter w = new PrintWriter(new FileWriter(logFile, true))) {
            w.println(LocalDateTime.now(ZoneId.systemDefault()).format(DATE_HEADER));
        } catch (IOException e) {
            // ignore
        }
    }

    private void append(String line) {
        try (PrintWriter w = new PrintWriter(new FileWriter(logFile, true))) {
            w.println(line);
        } catch (IOException e) {
            // ignore
        }
    }

    private static String now() {
        return LocalDateTime.now(ZoneId.systemDefault()).format(TIME);
    }
}
