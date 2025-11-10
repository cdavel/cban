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
import com.velocitypowered.api.proxy.Player;
import me.cdav.cban.Main;
import me.cdav.cban.Utility;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public class BanCommand implements SimpleCommand {

    private Main plugin;

    public BanCommand(Main mainPlugin) {
        this.plugin = mainPlugin;
    }

    @Override
    public void execute(Invocation invocation) {
        //Command sender
        CommandSource source = invocation.source();
        String[] args = invocation.arguments();
        String reason;



        // The sender is allowed to ban another user without giving a reason for the ban, if this is the case
        // we will use the default ban reason.
        if (args.length > 0) {
            String name = args[0];
            if (args.length > 1) {
                reason = Utility.recombineArguments(args, 1, plugin.getDefaultBanReason());
            } else {
                reason = plugin.getDefaultBanReason();
            }

            final TextComponent banMessage = Component.text()
                    .color(NamedTextColor.RED)
                    .content("You have been banned: ")
                    .appendNewline()
                    .append(Component.text(reason, NamedTextColor.YELLOW)).build();

            //ban the player by name
            plugin.banName(source, args[0],reason, true, true);

            //on the condition we can fetch the player's UUID from the
            //auth database, then we will also ban it. Otherwise,
            // we are issuing a pure name-ban.
            if (plugin.getUUIDByName(name) != null) {
                String uuid = plugin.getUUIDByName(name);
                plugin.banUUID(source, uuid, reason, false, true);
            }

            //attempt to ban the player IP
            String ip = plugin.getIpByName(name);

            if (ip != null) {
                plugin.banIP(source, ip,reason, false, false);
            }

            //Kick any online player with the same IP
            for (Player player : plugin.getServer().getAllPlayers()) {
                if (Objects.equals(player.getRemoteAddress().getAddress().toString().substring(1), ip)) {
                    player.disconnect(banMessage);
                }
            }

            //Kick player if they are online
            Optional<Player> optionalPlayer = plugin.getServer().getPlayer(name);
            if (optionalPlayer.isPresent()) {
                Player player = optionalPlayer.get();
                player.disconnect(banMessage);
            }

            plugin.getServer().getScheduler().buildTask(plugin, plugin::saveBans).schedule();

        } else {
            source.sendMessage(Component.text("Usage: /ban <name> [reason]", NamedTextColor.YELLOW));
        }
    }

    //Permission Check from the sender
    @Override
    public boolean hasPermission(Invocation invocation) {
        return invocation.source().hasPermission("cban.ban");
    }

    // Asynchronous Command suggestion :)
    @Override
    public CompletableFuture<List<String>> suggestAsync(final Invocation invocation) {
        if (invocation.arguments().length == 1) {
            return CompletableFuture.completedFuture(Utility.getAllPlayernames(plugin.getServer()));
        } else {
            return CompletableFuture.completedFuture(List.of());
        }
    }

}
