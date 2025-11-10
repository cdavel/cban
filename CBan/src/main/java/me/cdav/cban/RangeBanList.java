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
import dev.dejvokep.boostedyaml.YamlDocument;
import dev.dejvokep.boostedyaml.settings.loader.LoaderSettings;
import me.cdav.cban.vpn.VPNLookup;
import org.slf4j.Logger;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class RangeBanList {

    @DataDirectory
    private Path getPath;
    private ArrayList<RangeBanEntry> banList;
    private String name;
    private String reason;

    public RangeBanList(@DataDirectory Path getPath, Logger logger) throws IOException {

        //Initialize ban-list array
        banList = new ArrayList<>();
        //Create or Load the Subranges
        load(getPath);
    }

    //also reloads
    public void load(@DataDirectory Path getPath) throws IOException {

        //create config directory if not exists
        File configDirectory = new File(getPath.toFile(),"rangebans");

        if (!configDirectory.exists()) {

            if (!configDirectory.mkdir()) {

                throw new IOException("Unable to create range ban directory.");

            }

        }

        //save example file if not exists
        File exampleFile = new File(configDirectory, "range-bans.yml.example");

        if (!exampleFile.exists()) {

            YamlDocument.create(new File(configDirectory  + File.separator + "range-bans.yml.example"),
                    Objects.requireNonNull(getClass().getResourceAsStream("/rangebans/range-bans.yml.example")),
                    LoaderSettings.builder().build()).save();

        }

        File[] configFiles = configDirectory.listFiles((dir, name) -> name.endsWith(".yml"));

        ArrayList<RangeBanEntry> ranges = new ArrayList<>(configFiles.length);

        for (File configFile : configFiles) {

            YamlDocument config  = YamlDocument.create(configFile);


            if (config.getString("name") == null) {
                throw new IOException("Malformed configuration file, name: " + configFile.getName());
            } else if (config.getString("reason") == null) {
                throw new IOException("Malformed configuration file, reason: " + configFile.getName());
            } else {

                //name: NordVPN
                String name = config.getString("name");

                //reason: NordVPN ...
                String reason = config.getString("reason");

                //ranges: [172.83.40.219/24]
                List<String> subnets = config.getStringList("ranges");

                //ASN: AS1241
                List<String> asn = config.getStringList("ASN");

                ranges.add(new RangeBanEntry(name, reason, subnets, asn));
            }
        }

        this.banList = ranges;
    }

    public boolean isCIDRBanned(String target) {

        boolean isBanned = false;

        for (int k = 0; k < banList.size(); k++) {

            if (banList.get(k).isCIDRBanned(target)) {

                isBanned = true;
                name = banList.get(k).getName();
                reason = banList.get(k).getReason();
                break;

            }

        }

        return isBanned;

    }

    public boolean isASNBanned(VPNLookup lookupInfo) {

        boolean isASNBlocked = false;

        for (int i = 0; i < banList.size(); i++) {

            if (banList.get(i).getAsnList().contains(lookupInfo.getASN())) {
                isASNBlocked = true;
                name = banList.get(i).getName();
                reason = banList.get(i).getReason();
                break;
            }

        }

        return isASNBlocked;
    }

    public String getName() {
        return name;
    }

    public String getReason() {
        return reason;
    }

    public int count() {

        return banList.size();

    }

}
