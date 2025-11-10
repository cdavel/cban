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
package me.cdav.cban.vpn;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.proxy.Player;
import me.cdav.cban.Main;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public class VPNUtil {

    private final Main plugin;
    private int lookupTimeout;
    private long announceTimeout;
    private String apiKey;


    public VPNUtil(Main plugin, String apiKey) {
        this.plugin = plugin;
        this.lookupTimeout = plugin.getLookupTimeout();
        this.announceTimeout = plugin.getAnnounceTimeout();
        this.apiKey = apiKey;
    }

    public void broadcastLookup(CommandSource sender, String playerName, VPNLookup lookup) {

        //do broadcast
        if (lookup.isVPN()) {

            if (sender == null) {

                long now = System.currentTimeMillis();

                if ((now - lookup.getLastAnnounced()) > lookupTimeout) {

                    lookup.setLastAnnounced(now);

                    for (Player player : plugin.getServer().getAllPlayers()) {

                        if (player.hasPermission("cban.vpn.announce")) {

                            player.sendMessage(Component.text("The player " + playerName + " is using a known VPN: " + lookup.toString(), NamedTextColor.YELLOW));

                        }

                    }

                }

            } else {

                sender.sendMessage(Component.text("The player " + playerName + " is using a known VPN: " + lookup.toString(), NamedTextColor.YELLOW));

            }

        } else if (sender != null) {

            sender.sendMessage(Component.text(playerName + " is not using a known VPN.", NamedTextColor.YELLOW));

        }

    }

    private void error(CommandSource sender, String consoleReason, String chatReason) {

        plugin.getLogger().warn(consoleReason);

        sender.sendMessage(Component.text(chatReason, NamedTextColor.RED));

    }

    //https://proxycheck.io/api/
    private void parseAPIResponse(CommandSource sender, String playerName, String ip, JsonObject apiResult) {

        JsonElement statusResult = apiResult.get("status");

        if (statusResult != null) {

            String status = statusResult.getAsString();

            if (status.equals("ok") || status.equals("warning")) {

                if (status.equals("warning")) {

                    plugin.getLogger().warn("API returned warning: " + apiResult.get("message").getAsString());

                }

                JsonElement lookupResult = apiResult.get(ip);

                if (lookupResult != null) {

                    VPNLookup lookup = VPNLookup.parse(ip, lookupResult.getAsJsonObject());

                    plugin.getServer().getScheduler().buildTask(plugin, () -> {

                        plugin.getIpCache().put(ip, lookup);

                        // Check for ASN Bans here!
                        if (plugin.getSubnetBans().isASNBanned(lookup) && !plugin.getWhitelist().contains(playerName)) {
                            Optional<Player> player = plugin.getServer().getPlayer(UUID.fromString(plugin.getUUIDByName(playerName)));

                            player.ifPresent(value -> value.disconnect(Component.text(plugin.getSubnetBans().getReason())));
                        } else if (Objects.equals(playerName, "IP")) {
                            broadcastLookup(sender, ip, lookup);
                        }
                    }).schedule();

                } else {

                    error(sender, "Malformed API response, ip is null", "Unable to perform API lookup. See console for error.");

                }

            } else {

                JsonElement message = apiResult.get("message");

                if (message != null) {

                    error(sender, "API returned " + status + ": " + message.getAsString(), "Unable to perform API lookup. See console for error.");

                } else {

                    error(sender, "API returned " + status + " but message was null", "Unable to perform API lookup. See console for error.");

                }

            }

        } else {

            error(sender, "Malformed API response, status is null", "Unable to perform API lookup. See console for error.");

        }

    }

    //if sender is null, this is a broadcast message to jannies, otherwise it's a command reply
    public void lookupVPN(CommandSource sender, String playerName, String ip) {

        VPNLookup cached = plugin.getIpCache().get(ip);

        if (cached == null) {

          plugin.getServer().getScheduler().buildTask(plugin, () -> {

                plugin.getLogger().info("Performing VPN lookup on " + ip);

                try {

                    HttpURLConnection connection = (HttpURLConnection) new URL("http://proxycheck.io/v2/" + ip + "?key=" + apiKey + "&vpn=1&asn=1").openConnection();

                    connection.setConnectTimeout(lookupTimeout);
                    connection.setReadTimeout(lookupTimeout);

                    connection.setRequestMethod("GET");

                    connection.connect();

                    BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()));

                    JsonObject apiResult = new JsonParser().parse(reader).getAsJsonObject();

                    parseAPIResponse(sender, playerName, ip, apiResult);

                } catch (JsonSyntaxException e) {

                    error(sender, "API returned malformed Json in response", "Unable to perform API lookup. See console for error.");

                } catch (SocketTimeoutException e) {

                    error(sender, "Unable to perform API Request for VPN lookup: connection timed out", "Unable to perform API lookup. Connection to API timed out.");

                } catch (IOException e) {

                    error(sender, "Unable to perform API Request for VPN lookup: " + e.toString(), "Unable to perform API lookup. See console for error.");

                }

            }).schedule();

        } else {

            if (plugin.getSubnetBans().isASNBanned(cached) && !plugin.getWhitelist().contains(playerName)) {
                Optional<Player> player = plugin.getServer().getPlayer(UUID.fromString(plugin.getUUIDByName(playerName)));

                player.ifPresent(value -> value.disconnect(Component.text(plugin.getSubnetBans().getReason())));
            } else {
                broadcastLookup(sender, playerName, cached);
            }
        }

    }
}
