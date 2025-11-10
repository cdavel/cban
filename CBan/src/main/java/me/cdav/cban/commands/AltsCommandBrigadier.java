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
import me.cdav.cban.Main;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.List;

public final class AltsCommandBrigadier {

    public static BrigadierCommand createBrigadierCommand(Main main) {
        LiteralCommandNode<CommandSource> altsNode = BrigadierCommand.literalArgumentBuilder("alts")
                .requires(source -> source.hasPermission("cban.alt-notify"))
                .executes(context -> {
                    context.getSource().sendMessage(Component.text("Usage: /alts <name> (see known alts)", NamedTextColor.YELLOW));
                    return Command.SINGLE_SUCCESS;
                }).then(BrigadierCommand.requiredArgumentBuilder("name", StringArgumentType.word())
                        .executes(context -> {

                            String argument = context.getArgument("name", String.class);
                            List<String> knownAlts = main.findAltsByName(argument);

                            if (knownAlts != null) {
                                TextComponent component = Component.text()
                                        .content("Known alts of player " + argument + ": ")
                                        .color(NamedTextColor.YELLOW)
                                        .append(Component.text(String.join(", ",knownAlts), NamedTextColor.GRAY))
                                        .build();
                                context.getSource().sendMessage(component);
                            } else {
                                context.getSource().sendMessage(Component.text("The user " + argument + " has no known alts!", NamedTextColor.YELLOW));
                            }

                            return Command.SINGLE_SUCCESS;
                        }))
                .build();

        return new BrigadierCommand(altsNode);
    }
}
