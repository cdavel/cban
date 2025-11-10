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
package me.cdav.cban;

import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class Utility {

    public static boolean isValidIP(String ip) {

        boolean isValid = true;

        String[] stringOctets = ip.split("\\.");

        if (stringOctets.length == 4) {

            try {

                for (String stringOctet : stringOctets) {

                    int octet = Integer.parseInt(stringOctet);

                    if (octet < 0 || octet > 255) {

                        isValid = false;
                        break;

                    }

                }

            } catch (NumberFormatException e) {

                isValid = false;

            }

        } else {

            isValid = false;

        }

        return isValid;

    }

    @SuppressWarnings("StringConcatenationInLoop")
    public static String recombineArguments(String[] args, int start, String defaultValue) {

        String recombined = (args.length >= start + 1 ? "" : defaultValue);

        for (int k = start; k < args.length; k++) {

            recombined += args[k];

            if (k + 1 < args.length) {

                recombined += " ";

            }

        }

        return recombined;

    }

    public static String toDiscordTimestamp(Instant instant) {
        long epochSeconds = instant.getEpochSecond();  // get seconds since Unix epoch
        return "<t:" + epochSeconds + ">";
    }

    public static List<String> getAllPlayernames(ProxyServer server) {
        List<String> players = new ArrayList<>();
        for (Player player : server.getAllPlayers()) players.add(player.getUsername());
        return players;
    }

}