package com.earth2me.essentials.commands;

import com.earth2me.essentials.CommandSource;
import com.earth2me.essentials.User;
import com.earth2me.essentials.utils.AdventureUtil;
import com.earth2me.essentials.utils.NumberUtil;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class Commandbalance extends EssentialsCommand {
    public Commandbalance() {
        super("balance");
    }

    @Override
    protected void run(final Server server, final CommandSource sender, final String commandLabel, final String[] args) throws Exception {
        if (args.length == 0) {
            throw new NotEnoughArgumentsException();
        }

        final User target = getPlayer(server, args, 0, true, true);
        sender.sendTl("balanceOther", target.isHidden() ? target.getName() : target.getDisplayName(), AdventureUtil.parsed(NumberUtil.displayCurrency(target.getMoney(), ess)));
        sendBalanceRank(sender, target.getUUID());
    }

    @Override
    public void run(final Server server, final User user, final String commandLabel, final String[] args) throws Exception {
        if (args.length == 1 && user.isAuthorized("essentials.balance.others")) {
            final User target = getPlayer(server, args, 0, false, true);
            user.sendTl("balanceOther", target.isHidden() ? target.getName() : target.getDisplayName(), AdventureUtil.parsed(NumberUtil.displayCurrency(target.getMoney(), ess)));
            sendBalanceRank(user.getSource(), target.getUUID());
        } else if (args.length < 2) {
            user.sendTl("balance", AdventureUtil.parsed(NumberUtil.displayCurrency(user.getMoney(), ess)));
            sendBalanceRank(user.getSource(), user.getUUID());
        } else {
            throw new NotEnoughArgumentsException();
        }
    }

    private void sendBalanceRank(final CommandSource sender, final UUID uuid) {
        final int rank = lookupMoneyRank(uuid);
        if (rank > 0) {
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', "&7Balance Rank: &a#" + rank));
        }
    }

    private static int lookupMoneyRank(final UUID uuid) {
        try {
            Plugin pl = Bukkit.getPluginManager().getPlugin("PerchLeaderboards");
            if (pl == null || !pl.isEnabled()) {
                pl = Bukkit.getPluginManager().getPlugin("EvergreenLeaderboards");
            }
            if (pl == null || !pl.isEnabled()) {
                return -1;
            }
            final Object manager = pl.getClass().getMethod("getLeaderboardManager").invoke(pl);
            if (manager == null) {
                return -1;
            }
            final Object lb = manager.getClass().getMethod("getLeaderboard", String.class).invoke(manager, "money");
            if (lb == null) {
                return -1;
            }
            final Method getRank = lb.getClass().getMethod("getPlayerRank", UUID.class);
            final Object res = getRank.invoke(lb, uuid);
            return res instanceof Integer ? (Integer) res : -1;
        } catch (final Throwable ignored) {
            return -1;
        }
    }

    @Override
    protected List<String> getTabCompleteOptions(final Server server, final CommandSource sender, final String commandLabel, final String[] args) {
        if (args.length == 1 && sender.isAuthorized("essentials.balance.others")) {
            return getPlayers(server, sender);
        } else {
            return Collections.emptyList();
        }
    }
}
