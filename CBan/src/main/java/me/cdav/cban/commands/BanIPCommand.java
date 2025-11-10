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
import me.cdav.cban.Main;
import me.cdav.cban.Utility;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

//TODO: Add the ability to ban IP from username. Query the Authentication Database for this information
public class BanIPCommand implements SimpleCommand {

    private Main plugin;

    public BanIPCommand(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(Invocation invocation) {
        String[] args = invocation.arguments();
        CommandSource source = invocation.source();
        String reason;

        if (args.length > 0) {
            String ip = args[0];
            if (Utility.isValidIP(args[0])) {
                if (args.length > 1) {
                    reason = Utility.recombineArguments(args, 1, plugin.getDefaultBanReason());
                } else {
                    reason = plugin.getDefaultBanReason();
                }

                plugin.banIP(source, ip, reason, true, true);
            }
        } else {
            source.sendMessage(Component.text("Usage: /banip <name|ip>", NamedTextColor.YELLOW));
        }
    }

    @Override
    public boolean hasPermission(Invocation invocation) {
        return invocation.source().hasPermission("cban.banip");
    }
}
