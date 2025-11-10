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

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.velocitypowered.api.command.BrigadierCommand;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.command.VelocityBrigadierMessage;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import me.cdav.cban.Main;
import me.cdav.cban.Utility;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;

public final class PardonIPCommandBrigadier {

    public static BrigadierCommand createBrigadierCommand(final ProxyServer proxy, Main server) {
        LiteralCommandNode<CommandSource> pardonIPNode = BrigadierCommand.literalArgumentBuilder("pardonip")
                .requires(source -> source.hasPermission("cban.pardon"))
                .executes(content -> {
                    CommandSource source = content.getSource();
                    source.sendMessage(Component.text("Usage: /pardonip <name | ip>", NamedTextColor.YELLOW));
                    return Command.SINGLE_SUCCESS;
                })
                .then(BrigadierCommand.requiredArgumentBuilder("name", StringArgumentType.word())
                        .suggests((context, builder) -> {
                            proxy.getAllPlayers().forEach(player -> builder.suggest(
                                    player.getUsername(),
                                    VelocityBrigadierMessage.tooltip(
                                            MiniMessage.miniMessage().deserialize("<yellow>" + player.getUsername())
                                    )
                            ));
                            return builder.buildFuture();
                        })
                        .executes(context -> {
                            String argument = context.getArgument("name", String.class);
                            CommandSource source = context.getSource();

                            if (Utility.isValidIP(argument)) {

                                if (server.getIpBans().pardon(argument)) {

                                    String sourceName;

                                    if (source instanceof Player player) {
                                        sourceName = player.getUsername();
                                    } else {
                                        sourceName = "CONSOLE";
                                    }

                                      server.logger.info(sourceName + " pardoned: " + argument);
                                    source.sendMessage(Component.text("Unbanned " + argument, NamedTextColor.YELLOW));

                                    server.getServer().getScheduler().buildTask(server, server::saveBans).schedule();

                                } else {
                                    source.sendMessage(Component.text("The IP " + argument + " is not banned", NamedTextColor.RED));
                                }
                            } else if (server.getIpByName(argument) != null) {
                                String latestPlayerIP = server.getIpByName(argument);
                                if (server.getIpBans().pardon(latestPlayerIP)) {
                                    String sourceName;

                                    if (source instanceof Player player) {
                                        sourceName = player.getUsername();
                                    } else {
                                        sourceName = "CONSOLE";
                                    }

                                    server.logger.info(sourceName + " pardoned: " + latestPlayerIP + " associated with " + argument);
                                    source.sendMessage(Component.text("Unbanned " + latestPlayerIP, NamedTextColor.YELLOW));

                                    server.getServer().getScheduler().buildTask(server, server::saveBans).schedule();

                                } else {
                                    source.sendMessage(Component.text("User " + argument + " is not associated with any banned IPs!", NamedTextColor.RED));
                                }
                            } else {
                                source.sendMessage(Component.text("Invalid argument! You've not given a valid IP or username.", NamedTextColor.RED));
                            }

                            return Command.SINGLE_SUCCESS;
                        })
                )
                .build();

        return new BrigadierCommand(pardonIPNode);
    }


}
