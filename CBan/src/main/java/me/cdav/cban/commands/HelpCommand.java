/*
    Copyright (C) 2025  C. davelidis

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package me.cdav.cban.commands;

import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.ConsoleCommandSource;
import com.velocitypowered.api.proxy.Player;
import me.cdav.cban.Main;
import me.cdav.cban.TargetBanEntry;
import me.cdav.cban.Utility;
import me.cdav.cban.vpn.VPNLookup;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;

public final class HelpCommand implements SimpleCommand {

    private Main plugin;

    public HelpCommand(Main plugin) {
        this.plugin = plugin;
    }

    //Command Execution
    @Override
    public void execute(Invocation invocation) {
        CommandSource source = invocation.source();
        String[] args = invocation.arguments();

        if (args.length > 0) {
            String subCommand = args[0];
            if (subCommand.equalsIgnoreCase("reload") && source.hasPermission("cban.reload")) {
                //Reload the configs
                plugin.getServer().getScheduler().buildTask(plugin, plugin::reloadConfigs).schedule();
               source.sendMessage(Component.text("The configs have been successfully reloaded!"));
            } else if (subCommand.equalsIgnoreCase("checkban") && source.hasPermission("cban.query")) {
                if (args.length >= 2) {
                    String target = args[1];
                    TargetBanEntry ban;

                    if ((ban = plugin.getNameBans().getBan(target)) != null) {
                        source.sendMessage(Component.text("Name ban found for " + target + ": " + ban.getReason()));
                    } else if ((ban = plugin.getIpBans().getBan(target)) != null) {
                        source.sendMessage(Component.text("IP ban found for " + target + ": " + ban.getReason()));
                    } else {
                        source.sendMessage(Component.text("No bans found for: " + target));
                    }
                } else {
                    source.sendMessage(Component.text("Usage: /cban checkban <name|ip>"));
                }
            } else if (subCommand.equalsIgnoreCase("lookup") && source.hasPermission("cban.vpn.lookup")) {
                if (args.length >= 2) {
                    String name = args[1];
                    Player targetPlayer = null;

                    //no reason to convert to UUID or search offline players for this, so Bukkit.getPlayer is out
                    for (Player player : plugin.getServer().getAllPlayers()) {

                        if (player.getUsername().equalsIgnoreCase(name)) {

                            targetPlayer = player;
                            break;

                        }

                    }

                    if (targetPlayer != null) {

                       // plugin.getVpnUtil().lookupVPN(source, name, targetPlayer.getRemoteAddress().getAddress().getHostAddress());
                        VPNLookup lookupInfo = plugin.getIpCache().get(targetPlayer.getRemoteAddress().getAddress().getHostAddress());
                        if (lookupInfo != null) {
                            plugin.getVpnUtil().broadcastLookup(source, targetPlayer.getUsername(), lookupInfo);
                        }

                    } else {

                        source.sendMessage(Component.text("No online player with the name " + name, NamedTextColor.YELLOW));

                    }
                } else {
                    source.sendMessage(Component.text("Usage: /cban lookup <name>", NamedTextColor.YELLOW));
                }
            } else if (subCommand.equalsIgnoreCase("lookupip") && source.hasPermission("cban.vpn.lookupip")) {
                if (args.length >= 2) {

                    String ip = args[1];

                    if (Utility.isValidIP(ip)) {

                        plugin.getVpnUtil().lookupVPN(source, "IP", ip);

                    } else {

                        source.sendMessage(Component.text(ip + " is not a valid IP."));

                    }
                } else {
                    source.sendMessage(Component.text("Usage: /cban lookuip <ip>", NamedTextColor.YELLOW));
                }
            } else if (subCommand.equalsIgnoreCase("alerts")) {
                if (source instanceof Player player && source.hasPermission("cban.alerts")) {
                    if (plugin.getAlertHashMap().containsKey(player.getUniqueId())) {
                        plugin.getAlertHashMap().put(player.getUniqueId(), !plugin.getAlertHashMap().get(player.getUniqueId()));
                        source.sendMessage(Component.text("[cban] Alerts toggled!",
                                plugin.getAlertHashMap().get(player.getUniqueId()) ? NamedTextColor.GREEN : NamedTextColor.RED));
                    }
                } else if (source instanceof ConsoleCommandSource comSource) {
                    comSource.sendMessage(Component.text("Alerts can only be toggled by players.", NamedTextColor.RED));
                }
            }
        } else {
            final TextComponent helpMessage = Component.text().color(NamedTextColor.YELLOW).content("cban made by theconezone and cdav")
                    .appendNewline().append(Component.text("-/ban <name> <reason> (bans the username and the IP of the user)"))
                    .appendNewline().append(Component.text("-/cban checkban <name|ip> (check if the player|ip is banned)"))
                    .appendNewline().append(Component.text("-/cban reload (reloads the config/ban lists)")
                    .appendNewline().append(Component.text("-/pardon <name> (pardon username ban)"))
                    .appendNewline().append(Component.text("-/pardonip <ip|name> (pardon an IP ban)")))
                    .appendNewline().append(Component.text("-/cban lookup (queries a player's VPN status)"))
                    .appendNewline().append(Component.text("-/cban lookupip (queries an IP's VPN status)"))
                    .appendNewline().append(Component.text("-/cban alerts (toggles ban alerts)")).build();
            source.sendMessage(helpMessage);
        }
    }

    //Check if the sender has permission to execute the command
    @Override
    public boolean hasPermission(Invocation invocation) {
        return invocation.source().hasPermission("cban.usage");
    }
}
