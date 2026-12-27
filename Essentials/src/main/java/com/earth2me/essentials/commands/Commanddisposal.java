package com.earth2me.essentials.commands;

import com.earth2me.essentials.CommandSource;
import com.earth2me.essentials.User;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class Commanddisposal extends EssentialsCommand {

    public Commanddisposal() {
        super("disposal");
    }

    @Override
    protected void run(final Server server, final User user, final String commandLabel, final String[] args) throws Exception {
        if (args.length == 0) {
            user.sendTl("openingDisposal");
            user.getBase().openInventory(ess.getServer().createInventory(user.getBase(), 54, user.playerTl("disposal")));
            return;
        }

        final Material target = Material.matchMaterial(args[0]);
        if (target == null || target.isAir() || !target.isItem()) {
            user.sendMessage(ChatColor.RED + "Unknown item: " + args[0]);
            return;
        }

        final Player player = user.getBase();
        final PlayerInventory inv = player.getInventory();
        final ItemStack[] contents = inv.getStorageContents();
        int removed = 0;
        int skippedProtected = 0;

        for (int i = 0; i < contents.length; i++) {
            final ItemStack stack = contents[i];
            if (stack == null || stack.getType() != target) {
                continue;
            }
            if (isProtectedItem(stack)) {
                skippedProtected++;
                continue;
            }
            removed += stack.getAmount();
            contents[i] = null;
        }

        final String prettyName = target.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        if (removed == 0) {
            if (skippedProtected > 0) {
                user.sendMessage(ChatColor.GRAY + "Skipped renamed/enchanted/custom " + prettyName + " (nothing trashed).");
            } else {
                user.sendMessage(ChatColor.GRAY + "No " + prettyName + " found in your inventory.");
            }
            return;
        }

        inv.setStorageContents(contents);
        String msg = ChatColor.GREEN + "Trashed " + ChatColor.WHITE + removed + "x " + prettyName + ChatColor.GREEN + " from your inventory.";
        if (skippedProtected > 0) {
            msg += ChatColor.GRAY + " (Skipped " + skippedProtected + " custom/enchanted stack(s).)";
        }
        user.sendMessage(msg);
    }

    private static boolean isProtectedItem(final ItemStack stack) {
        if (!stack.hasItemMeta()) {
            return false;
        }
        final ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return false;
        }
        if (meta.hasDisplayName() || meta.hasLore() || meta.hasEnchants() || !meta.getPersistentDataContainer().isEmpty()) {
            return true;
        }
        if (meta instanceof BundleMeta && !((BundleMeta) meta).getItems().isEmpty()) {
            return true;
        }
        if (meta instanceof BlockStateMeta) {
            final BlockStateMeta bsm = (BlockStateMeta) meta;
            if (bsm.hasBlockState() && bsm.getBlockState() instanceof Container) {
                return !((Container) bsm.getBlockState()).getInventory().isEmpty();
            }
        }
        return false;
    }

    @Override
    protected List<String> getTabCompleteOptions(final Server server, final CommandSource sender, final String commandLabel, final String[] args) {
        if (args.length != 1 || !sender.isPlayer()) {
            return Collections.emptyList();
        }
        final Set<String> materials = new LinkedHashSet<>();
        for (final ItemStack stack : sender.getPlayer().getInventory().getStorageContents()) {
            if (stack == null || stack.getType().isAir() || isProtectedItem(stack)) {
                continue;
            }
            materials.add(stack.getType().name().toLowerCase(Locale.ROOT));
        }
        return new ArrayList<>(materials);
    }
}
