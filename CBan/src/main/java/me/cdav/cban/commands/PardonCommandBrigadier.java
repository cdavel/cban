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
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;

public final class PardonCommandBrigadier {

    public static BrigadierCommand createBrigadierCommand(final ProxyServer proxy, Main server) {
        LiteralCommandNode<CommandSource> pardonNode = BrigadierCommand.literalArgumentBuilder("pardon")
                .requires(source -> source.hasPermission("cban.pardon"))
                .executes(content -> {
                    CommandSource source = content.getSource();
                    source.sendMessage(Component.text("Usage: /pardon <name>", NamedTextColor.YELLOW));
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

                            if (server.getNameBans().pardon(argument)) {

                                String sourceName;

                                if (context.getSource() instanceof Player player) {
                                    sourceName = player.getUsername();
                                } else {
                                    sourceName = "CONSOLE";
                                }
                                server.logger.info(sourceName + " pardoned: " + argument);

                                if (server.getUUIDByName(argument) != null) {
                                    if (server.getUuidBans().pardon(server.getUUIDByName(argument))) {
                                        server.logger.info(sourceName + " pardoned UUID associated with: " + argument);
                                    }
                                }

                                context.getSource().sendMessage(Component.text("Unbanned " + argument, NamedTextColor.YELLOW));
                            } else {
                                context.getSource().sendMessage(Component.text("The player " + argument + " is not banned!", NamedTextColor.RED));
                            }

                            server.getServer().getScheduler().buildTask(server, server::saveBans).schedule();

                            return Command.SINGLE_SUCCESS;
                        })
                )
                .build();

        return new BrigadierCommand(pardonNode);
    }
}
