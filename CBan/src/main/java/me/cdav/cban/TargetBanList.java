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


import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import dev.dejvokep.boostedyaml.YamlDocument;
import dev.dejvokep.boostedyaml.route.Route;
import dev.dejvokep.boostedyaml.settings.dumper.DumperSettings;
import dev.dejvokep.boostedyaml.settings.loader.LoaderSettings;
import org.slf4j.Logger;
import org.yaml.snakeyaml.error.YAMLException;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.*;

/*
Must contain:
Banned username
Reason for the ban
Source of the ban
Duration

Due to the nature of the server, players have mixed UUIDs.
Premium accounts will always connect with their Mojang enforced UUID, whilst cracked
accounts generate a UUID from OfflinePlayer() of the Notchian server. Further work needed here,
should we store player bans from UUIDs instead of usernames and query the authentication database?
Should we store both, and if there's a UUID Mismatch we pardon the player? (subject to abuse)
I think the best way forward is to save everything in UUIDs and query the database.
 */
public class TargetBanList {

    @DataDirectory
    private Path getPath;
    private ProxyServer server;
    private HashMap<String, TargetBanEntry> banList;
    private YamlDocument config;
    private String listName;
    private final Logger logger;

    public TargetBanList(@DataDirectory Path getPath, ProxyServer server, String listName, Logger logger) {
        this.getPath = getPath;
        this.server = server;
        this.listName = listName;
        this.logger = logger;

        // Create or load config
        banList = new HashMap<String, TargetBanEntry>();
        try {
            config = YamlDocument.create(new File(getPath.toFile(), listName + ".yml"),
                    Objects.requireNonNull(getClass().getResourceAsStream("/" + listName + ".yml")),
                    LoaderSettings.builder().setAutoUpdate(true).build(),
                    DumperSettings.DEFAULT);
            config.update();
            config.save();
        } catch (IOException e) {
            logger.error("Failed to save/load " + listName + "! The ban system will NOT function!");
        }

        // Malformed config check @author theconezone
        if (config.contains(listName)) {
            for (Map<?, ?> banEntry : config.getMapList(listName)) {

                String target = getOrThrow(banEntry, "target");
                String created = getOrThrow(banEntry, "created");
                String source = getOrThrow(banEntry, "source");
                String expires = getOrThrow(banEntry, "expires");
                String reason = getOrThrow(banEntry, "reason");

                if (!banList.containsKey(target)) {
                    //convert target to lower case, we store it in entry in case it was saved as, but index as lower case
                    banList.put(target.toLowerCase(), new TargetBanEntry(target,created, source, expires, reason));
                } else {
                    logger.error("Found duplicate in " + listName + " ban for " + target + ", the ban has been loaded but may have the incorrect ban reason.");
                }
            }
        } else {
            logger.error("Failed to load config, missing header key: " + listName);
        }
    }

    public void saveBans() throws IOException {

        ArrayList<LinkedHashMap<String, String>> output = new ArrayList<LinkedHashMap<String, String>>(banList.size());

        for (TargetBanEntry entry : banList.values()) {
            output.add(entry.save());
        }

        config.set(Route.from(listName), output);
        config.save(new File(String.valueOf(config.getFile())));
    }

    public TargetBanEntry getBan(String target) {

        return banList.get(target.toLowerCase());

    }

    /**
     * Bans a target. If target was already banned, updates ban with new information.
     * @param target Target of ban (depends on type of list)
     * @param source Player/plugin/sender that banned this user.
     * @param reason Reason this target was banned.
     * @return True if the player was already banned and the ban entry was updated, false if this is a fresh ban
     */
    public boolean ban(String target, String source, String reason) {

        boolean updated = getBan(target) != null;

        //Format from net.minecraft.server.players.ExpirableListEntry<T>.DATE_FORMAT
        banList.put(target.toLowerCase(), new TargetBanEntry(target,new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z").format(new Date()), source, "forever", reason));

        return updated;

    }

    /**
     * Unbans a target.
     * @param target Target of ban (depends on type of list)
     * @return true if the player was banned, false if the player was not banned
     */
    public boolean pardon(String target) {

        return banList.remove(target.toLowerCase()) != null;

    }

    private String getOrThrow(Map<?, ?> entry, String name) throws YAMLException {

        String s = (String) entry.get(name);

        if (s == null) {

            throw new YAMLException("Malformed ban entry in config " + listName + ": " + name + " is missing");

        }

        return s;

    }

    public HashMap<String, TargetBanEntry> getBanList() {
        return banList;
    }

    public YamlDocument getConfig() {
        return config;
    }
}