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

import com.google.inject.Inject;
import com.jakub.jpremium.proxy.api.App;
import com.jakub.jpremium.proxy.api.JPremiumApi;
import com.jakub.jpremium.proxy.api.user.User;
import com.velocitypowered.api.command.BrigadierCommand;
import com.velocitypowered.api.command.CommandManager;
import com.velocitypowered.api.command.CommandMeta;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PostLoginEvent;
import com.velocitypowered.api.event.connection.PreLoginEvent;
import com.velocitypowered.api.event.player.ServerPostConnectEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyPingEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.Dependency;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.PluginContainer;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.server.ServerPing;
import dev.dejvokep.boostedyaml.YamlDocument;
import dev.dejvokep.boostedyaml.dvs.versioning.BasicVersioning;
import dev.dejvokep.boostedyaml.route.Route;
import dev.dejvokep.boostedyaml.settings.dumper.DumperSettings;
import dev.dejvokep.boostedyaml.settings.general.GeneralSettings;
import dev.dejvokep.boostedyaml.settings.loader.LoaderSettings;
import dev.dejvokep.boostedyaml.settings.updater.UpdaterSettings;
import me.cdav.cban.vpn.VPNLookup;
import me.cdav.cban.commands.*;
import me.cdav.cban.vpn.VPNUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.slf4j.Logger;

import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Plugin(name = "cban", id = "cban" , description = "A Velocity Ban Plugin" +
        " with ASN/CIDR/IP/username ban functionality.", version = "1.0", authors = "cdav, theconezone", dependencies = @Dependency(id = "jpremium"))
public class Main {

    private final ProxyServer server;
    public final Logger logger;
    private TargetBanList nameBans, ipBans, uuidBans;
    private static YamlDocument config;
    private String defaultBanReason;
    private App authSystem;
    private int lookupTimeout;
    private long announceTimeout;
    private String apiKey;
    private boolean enabled, emergency, vpnEnabled, playerListForwarding, webhookEnabled;
    private ConcurrentMap<String, VPNLookup> ipCache;
    private VPNUtil vpnUtil;
    private RangeBanList subnetBans;
    private final Map<UUID, Boolean> alertHashMap;
    private DiscordWebhook webhook;
    private String webhookURL;
    private List<String> whitelist;
    private final Path pluginDirectory;

    @Inject
    public Main(ProxyServer server, Logger logger, @DataDirectory Path dataDirectory) throws IOException {
        this.server = server;
        this.logger = logger;

            try {
                config = YamlDocument.create(new File(dataDirectory.toFile(), "config.yml"),
                        Objects.requireNonNull(getClass().getResourceAsStream("/config.yml")), GeneralSettings.DEFAULT,
                        LoaderSettings.builder().setAutoUpdate(true).build(),
                        DumperSettings.DEFAULT,
                        UpdaterSettings.builder().setVersioning(new BasicVersioning("file-version")).setOptionSorting(UpdaterSettings.OptionSorting.SORT_BY_DEFAULTS).build());
                config.update();
                config.save();
            } catch (IOException e) {
                logger.error("Failed to create/load config! The plugin will now shutdown!");
                Optional<PluginContainer> container = server.getPluginManager().getPlugin("cban");
                container.ifPresent(pluginContainer -> {
                    pluginContainer.getExecutorService().shutdown();
                });
            }

            pluginDirectory = dataDirectory;
            ipBans = new TargetBanList(dataDirectory, server, "ip-bans", logger);
            nameBans = new TargetBanList(dataDirectory, server, "name-bans", logger);
            uuidBans = new TargetBanList(dataDirectory, server, "uuid-bans", logger);
            subnetBans = new RangeBanList(dataDirectory, logger);
            //Load from the config
            defaultBanReason = config.getString(Route.from("main", "default-ban-reason"));
            enabled = config.getBoolean(Route.from("main", "enabled"), true);
            //Load config for VPN module
            vpnEnabled = config.getBoolean(Route.from("vpn", "enabled"), true);
            lookupTimeout = config.getInt(Route.from("vpn", "lookup-timeout"), 1) * 1000;
            announceTimeout = config.getLong(Route.from("vpn", "announce-timeout"), 1L) * 1000;
            apiKey = config.getString(Route.from("vpn", "api-key"), "");
            vpnUtil = new VPNUtil(this ,apiKey);
            playerListForwarding = config.getBoolean(Route.from("misc", "ping-playerlist-forwarding"), false);
            // Initialize ipCache
            ipCache = new ConcurrentHashMap<String, VPNLookup>();
            //Hashmap for cban ban evasion alert toggleablity
            alertHashMap = new HashMap<UUID, Boolean>();
            //Webhook related
            webhookEnabled = config.getBoolean(Route.from("discord", "enabled"), false);
            webhookURL = config.getString(Route.from("discord", "webhook-url"), null);
            if (webhookEnabled) {
                webhook = new DiscordWebhook(webhookURL);
                logger.info("Webhook initialized!");
            }
            // load whitelist
            whitelist = config.getStringList(Route.from("main", "whitelist"));

        //Disable emergencies during init.
            emergency = false;

        if (apiKey.isEmpty()) {
            logger.warn("API Key is missing! VPN Detection/Blocking is disabled.");
            vpnEnabled = false;
        }

        logger.info("Proxycheck API Key: " + apiKey);
        logger.info("cban: VPN functionality: " + vpnEnabled + " lookup-timeout: " + lookupTimeout, " announce-timeout: " + announceTimeout);;
        logger.info("cban Whitelist count: " + (long) whitelist.size());
        logger.info("cban initialized!");
    }

    @Subscribe
    public void onProxyInitialize(ProxyInitializeEvent event) {
        try {
            authSystem = JPremiumApi.getApp();
            logger.info("Successfully hooked up to the authentication system!");
        } catch (Exception e) {
            logger.error("Failed to hook up to the authentication System! Shutting down.");
        }
        CommandManager commandManager = server.getCommandManager();
        // Here we add meta for the command and the plugin to which it belongs
        // in this case, the main command.
        CommandMeta generalMeta = commandManager.metaBuilder("cban")
                .plugin(this)
                .build();

        HelpCommand helpCommand = new HelpCommand(this);
        //Command registration is handled here, rework this later with a List of Class elements.
        commandManager.register(generalMeta , helpCommand);

        CommandMeta banMeta = commandManager.metaBuilder("ban")
                .aliases("cban", "hban")
                .plugin(this)
                .build();
        BanCommand banCommand = new BanCommand(this);
        commandManager.register(banMeta, banCommand);

        CommandMeta pardonMeta = commandManager.metaBuilder("pardon")
                .aliases("unban", "pardonname")
                .plugin(this)
                .build();
        BrigadierCommand pardonCommand = PardonCommandBrigadier.createBrigadierCommand(server, this);
        commandManager.register(pardonMeta, pardonCommand);

        CommandMeta pardonIPCommandMeta = commandManager.metaBuilder("pardonip")
                .aliases("unbanip", "unban-ip")
                .plugin(this)
                .build();
        BrigadierCommand pardonIPCommand = PardonIPCommandBrigadier.createBrigadierCommand(server, this);
        commandManager.register(pardonIPCommandMeta, pardonIPCommand);

        CommandMeta banIPCommandMeta = commandManager.metaBuilder("banip")
                .aliases("ipban", "ip-ban", "ban-ip")
                .plugin(this)
                .build();
        commandManager.register(banIPCommandMeta, new BanIPCommand(this));

        CommandMeta nameBanCommandMeta = commandManager.metaBuilder("nameban")
                .aliases("banname", "name-ban", "ban-name")
                .plugin(this)
                .build();
        commandManager.register(nameBanCommandMeta, new NameBanCommand(this));

        CommandMeta altsCommandMeta = commandManager.metaBuilder("alts")
                .plugin(this)
                .build();
        BrigadierCommand altsCommand = AltsCommandBrigadier.createBrigadierCommand(this);
        commandManager.register(altsCommandMeta, altsCommand);
    }

    //TODO: switch to PostLogin for the bans, only use PreLogin if being botted perhaps?
    // Fires pre-player authentication. This is fine because we want to be able to prevent botting,
    // we could theoretically switch to the post-Auth login event, however this coudl cause an
    // API-Rate limit during a bot attack.
    @Subscribe
    public void onPlayerLoginEvent(PreLoginEvent event) {

        // Get the player username
        String name = event.getUsername();
        // Get the player IP without the port
        String ipOriginal = event.getConnection().getRemoteAddress().getAddress().toString();
        // The IP returns as /192.168.1.1, we are simply stripping the '/'
        String ip = ipOriginal.substring(1);

        //check #1: Name ban check
        TargetBanEntry nameBan = nameBans.getBan(name);
        boolean isNameBanned = nameBan != null;

        //check #2: IP ban check
        TargetBanEntry ipBan = ipBans.getBan(ip);
        boolean isIPBanned = ipBan != null;

        //check #3: UUID ban check
        //I don't understand how this could be null, these are sent during the login process.
        TargetBanEntry uuidBan = uuidBans.getBan(String.valueOf(event.getUniqueId()));
        boolean isUUIDBanned = uuidBan != null;

        //track ban evaders
        logger.info("Connection (pre-check): " + name + "@" + ipOriginal + " [name=" + isNameBanned + ",ip=" + isIPBanned + "]");

        boolean shouldBlock = true;
        String originalReason = "";
        String originalTarget = "";
        boolean isOriginalBanIP = false;

        if (enabled) {

            // Prevent connection if connecting from a network whose CIDR Range
            if (subnetBans.isCIDRBanned(ip) && !whitelist.contains(event.getUsername())) {
                event.setResult(PreLoginEvent.PreLoginComponentResult.denied(Component.text(subnetBans.getReason())));
            }


            if (isNameBanned) {

                originalTarget = nameBan.getTarget();
                originalReason = nameBan.getReason();

                //check if player needs to be IP banned
                if (!isIPBanned) {

                    logger.info("Ban evasion detected: " + name + "@" + ip + " [original=" + name + ",reason=" + originalReason + "]");

                    ipBans.ban(ip, "autoban", originalReason);

                    isIPBanned = true;

                    //Asynchronous Config Saving
                    server.getScheduler().buildTask(this, this::saveBans).schedule();

                }

            } else if (isUUIDBanned) {
                originalTarget = uuidBan.getTarget();
                originalReason = uuidBan.getReason();
                String nameFromUUID = getNameByUUID(originalTarget);

                if (!isIPBanned) {
                    logger.info("Ban evasion detected: " + nameFromUUID + "@" + ip + " [original=" + nameFromUUID + ",reason=" + originalReason + "]");

                    ipBans.ban(ip, "autoban", originalReason);

                    isIPBanned = true;

                    //Asynchronous Config Saving
                    server.getScheduler().buildTask(this, this::saveBans).schedule();
                }

            } else if (isIPBanned) {

                originalTarget = ipBan.getTarget();
                originalReason = ipBan.getReason();
                isOriginalBanIP = true;

                logger.info("Ban evasion detected: " + name + "@" + ip + " [original=" + ip + ",reason=" + originalReason + "]");

            } else {
                //player not banned
                shouldBlock = false;
            }

            if (shouldBlock) {
                String ipBanOnly = "Your IP has been banned:";
                final TextComponent banMessage = Component.text()
                        .color(NamedTextColor.RED)
                        .content(isOriginalBanIP ? ipBanOnly : "You have been banned:")
                        .appendNewline()
                        .append(Component.text(originalReason, NamedTextColor.YELLOW))
                        .build();
                alert(name, ip, originalTarget, originalReason, isOriginalBanIP);
                event.setResult(PreLoginEvent.PreLoginComponentResult.denied(banMessage));
            }

        } else {
            logger.info("Connection (disabled): " + name + "@" + ip);
        }
        //event.setResult(PreLoginEvent.PreLoginComponentResult.denied(Component.text("Banned")));
    }


    // Broadcast lookup only after the player has connected to a backend server
    @Subscribe
    public void onPlayerPostConnect(ServerPostConnectEvent event) {
        VPNLookup lookupInfo = ipCache.get(event.getPlayer().getRemoteAddress().getAddress().getHostAddress());
        if (vpnEnabled && lookupInfo != null) {
            vpnUtil.broadcastLookup(null, event.getPlayer().getUsername(), lookupInfo);
        }

        Optional<ServerConnection> connectedServer = event.getPlayer().getCurrentServer();
        //TODO: Not hardcode the name.
        if (connectedServer.isPresent() && connectedServer.get().getServer().getServerInfo().getName().equals("main")) {
            server.getScheduler().buildTask(this, () -> {
                List<String> knownAlts = findAltsByName(event.getPlayer().getUsername());

                for (Player player : getServer().getAllPlayers()) {
                    if (player.hasPermission("cban.alt-notify") && !knownAlts.isEmpty() && knownAlts.size() > 1) {
                        TextComponent component = Component.text()
                                .content("Known alts of player " + event.getPlayer().getUsername() + ": ")
                                .color(NamedTextColor.YELLOW)
                                .append(Component.text(String.join(", ",knownAlts), NamedTextColor.GRAY))
                                .build();
                        player.sendMessage(component);
                    }
                }
            }).schedule();
        }
    }
    
    @Subscribe
    public void onPostLoginEvent(PostLoginEvent event) {
        // Every connecting player with this perm gets the cban ban alerts enabled every time they joined
        if (event.getPlayer().hasPermission("cban.alerts.enable-on-join")) {
            // Prevent Duplicate entries, since there are multiple connecting servers.
            if (!alertHashMap.containsKey(event.getPlayer().getUniqueId())) {
                alertHashMap.put(event.getPlayer().getUniqueId(), true);
            }
        }

        // ASN bans happen here, however janny notifications dont fire until the post connect event.
        if (vpnEnabled) {
            vpnUtil.lookupVPN(null, event.getPlayer().getUsername(), event.getPlayer().getRemoteAddress().getAddress().getHostAddress());
        }
    }

    //Forward Player names as Ping response, similar to how Vanilla MC does it.
    @Subscribe
    public void onProxyPingEvent(ProxyPingEvent event) {
        if (playerListForwarding) {
            ServerPing response = event.getPing();
            ServerPing.SamplePlayer[] playerInfo = server.getAllPlayers().stream().map(
                    player -> new ServerPing.SamplePlayer(player.getUsername(), player.getUniqueId())
            ).toArray(ServerPing.SamplePlayer[]::new);
            ServerPing newResponse = response.asBuilder().samplePlayers(playerInfo).build();
            event.setPing(newResponse);
        }
    }

    @Subscribe
    public void onProxyShutDown(ProxyShutdownEvent event) {
        server.getScheduler().buildTask(this ,this::saveBans).schedule();
        emergency = false;
        logger.info("cban shutting down! Bans have been saved");
    }

    // Returns null if it cannot find any accounts sharing the same IP.
    // if it returns null, then that means there are no accounts associated with that name, aka, no alts!
    public List<String> findAltsByName(String name) {
        // Alt check and notifier
        Optional<? extends User> authInfo = authSystem.fetchUserProfileByNickname(name);

        // Null check
        if (authInfo.isPresent()) {

            // Fetch th last seen IP address of the connecting player from the auth database
            String lastSeenIP = getIpByName(name);
            Collection<? extends User> allProfilesSharingIP = authSystem.fetchUsersByAddress(lastSeenIP);
            // This is necessary for the rare occassion that fetchUsersByAddress nulls. I've only had it happen once.
            if (allProfilesSharingIP != null) {
                List<String> knownAlts = new ArrayList<>();
                // Query the entire authDatabase to figure out which accounts share said IPs
                for (User user : allProfilesSharingIP) {
                    knownAlts.add(user.getLastNickname());
                }
                return knownAlts;
            }
        }
        return null;
    }

    public void banIP(CommandSource source, String target, String reason, boolean reply, boolean update) {

        ban(ipBans, source, target,reason, reply, update);

    }

    public void banName(CommandSource source, String target, String reason, boolean reply, boolean update) {

        ban(nameBans, source, target, reason, reply, update);
        if (webhookEnabled) {
            DiscordWebhook.EmbedObject embedObject = new DiscordWebhook.EmbedObject()
                    .setTitle(target)
                    .setColor(Color.RED)
                    .setDescription("**Reason**: " + reason + "\\n"
                    + "**Banned by**: "  + ((source instanceof Player player) ? player.getUsername()
                            : "CONSOLE")
                            + "\\n" +"**Updated Reason**: " + update)
                    .setThumbnail("https://minotar.net/helm/" + target.toLowerCase() + "/100")
                    .addField("Timestamp:", Utility.toDiscordTimestamp(Instant.now()), true);
            webhook.addEmbed(embedObject);
            // Asynchronous execution of the webhook.
            server.getScheduler().buildTask(this, () -> {
                try {
                    webhook.execute();
                    // This is needed so it doesn't duplicate the embeds
                    webhook.getEmbeds().clear();
                } catch (IOException e) {
                    logger.error(e.getMessage());
                }
            }).schedule();
        }
    }

    public void banUUID(CommandSource source, String target,String reason, boolean reply, boolean update) {

        ban(uuidBans, source, target, reason, reply, update);

    }
    public void saveBans() {
        try {
            getNameBans().saveBans();
            getIpBans().saveBans();
            getUuidBans().saveBans();
        } catch (IOException e) {
            logger.error("Failed to save ban lists!");
        }
    }

    /*
    @author
     */
    private void alert(String name, String ip, String originalTarget, String originalReason, boolean isIPBan) {

            for (Player player : server.getAllPlayers()) {
                if (alertHashMap.get(player.getUniqueId()) != null) {
                    if (player.hasPermission("cban.announce.ip")) {

                        //prefix by name@ip (aka originalTarget: "originalReason").
                        player.sendMessage(Component.text("Connection attempt from banned player" + " by " + name + "@" + ip + " (aka " + originalTarget + ": " + originalReason + ")", NamedTextColor.RED));

                    } else if (player.hasPermission("cban.announce.name")) {

                        //prefix by name (aka originalTarget: "originalReason").
                        player.sendMessage(Component.text("Connection attempt from banned player" + " by " + name + " (aka " + (!isIPBan ? originalTarget : "IP BAN") + ": " + originalReason + ")", NamedTextColor.RED));
                    }
                }
            }
    }

    private void ban(TargetBanList list, CommandSource source, String target,String reason, boolean reply, boolean update) {

        String banner;

        if (source instanceof Player player) {
             banner =  player.getUsername();
        } else {
             banner = "CONSOLE";
        }

        TargetBanEntry ban = list.getBan(target);

        //check if this is a new ban
        if(ban == null) {

            list.ban(target,banner, reason);

            logger.info(banner + " banned " + target + ": " + reason);
            if (reply) {

                //source.sendMessage("Banned " + target + ": " + reason);
                final TextComponent banReplyMessage =
                        Component.text(banner, NamedTextColor.RED).append()
                                .append(Component.text(" banned ", NamedTextColor.YELLOW)).append(Component.text(target ,NamedTextColor.RED))
                                .appendSpace().append(Component.text("for: ", NamedTextColor.YELLOW))
                                .append(Component.text(reason, NamedTextColor.RED));
                source.sendMessage(banReplyMessage);

            }

        } else if (update) {

            list.ban(target,banner, reason);

            logger.info(banner + " updated ban " + target + ": " + reason);

            if (reply) {

                source.sendMessage(Component.text("Updated ban for " + target + ": " + reason));

            }

        }

    }

    public String getIpByName(String name) {

        String ip = null;

        Optional<? extends User> user = authSystem.fetchUserProfileByNickname(name.toLowerCase());

        //user can be null if they've never joined the server
        if (user.isPresent()) {
            User player = user.get();
            ip = player.getLastAddress();

            if (ip == null) {
                logger.error("Unable to get the IP of player: " + name + ". IP is null!");
            }
        } else {
            logger.error("Unable to get the IP of player: " + name + ". IP is null!");
        }

        return ip;
    }

    public String getUUIDByName(String name) {
        Optional<? extends User> optionalUser = authSystem.fetchUserProfileByNickname(name);
        if (optionalUser.isPresent()) {
            User playerData = optionalUser.get();
            return playerData.getUniqueId().toString();
        } else {
            return null;
        }
    }

    public String getNameByUUID (String uuid) {
        Optional<? extends User> optionalUser = authSystem.fetchUserProfileByUniqueId(UUID.fromString(uuid));
        if (optionalUser.isPresent()) {
            User playerData = optionalUser.get();
            return playerData.getLastNickname();
        } else {
            return null;
        }
    }

    public RangeBanList getSubnetBans() {
        return subnetBans;
    }

    public List<String> getWhitelist() {
        return whitelist;
    }

    public void reloadConfigs() {

        try {
            config.reload();
            nameBans.getConfig().reload();
            ipBans.getConfig().reload();
            uuidBans.getConfig().reload();
            subnetBans.load(pluginDirectory);
            saveBans();
        } catch (IOException e) {
            logger.error("Failed to reload configs! Severe plugin instability will occur from here.");
        }

        defaultBanReason = config.getString(Route.from("cban", "default-ban-reason"));
        enabled = config.getBoolean(Route.from("cban", "enabled"), true);
        vpnEnabled = config.getBoolean(Route.from("vpn", "enabled"), true);
        lookupTimeout = config.getInt(Route.from("vpn", "lookup-timeout"), 1) * 1000;
        announceTimeout = config.getLong(Route.from("vpn", "announce-timeout"), 1L) * 1000;
        apiKey = config.getString(Route.from("vpn", "api-key"), "");
        vpnUtil = new VPNUtil(this ,apiKey);
        playerListForwarding = config.getBoolean(Route.from("misc", "ping-playerlist-forwarding"), false);
        ipCache = new ConcurrentHashMap<String, VPNLookup>();
        webhookEnabled = config.getBoolean(Route.from("discord", "enabled"), false);
        webhookURL = config.getString(Route.from("discord", "webhook-url"), null);
        whitelist = config.getStringList(Route.from("cban", "whitelist"));
        logger.info("cban Whitelist: " + (long) whitelist.size());
        if (webhookEnabled) {
            webhook = new DiscordWebhook(webhookURL);
        }
    }

    public Logger getLogger() {
        return logger;
    }

    public int getLookupTimeout() {
        return lookupTimeout;
    }


    public ConcurrentMap<String, VPNLookup> getIpCache() {
        return ipCache;
    }

    public VPNUtil getVpnUtil() {
        return vpnUtil;
    }

    public Map<UUID, Boolean> getAlertHashMap() {
        return alertHashMap;
    }

    public long getAnnounceTimeout() {
        return announceTimeout;
    }

    public String getApiKey() {
        return apiKey;
    }

    public TargetBanList getNameBans() {
        return nameBans;
    }

    public TargetBanList getIpBans() {
        return ipBans;
    }

    public TargetBanList getUuidBans() {
        return uuidBans;
    }

    public ProxyServer getServer() {
        return server;
    }

    public String getDefaultBanReason() {
        return defaultBanReason;
    }
}
