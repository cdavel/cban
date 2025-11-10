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
import com.google.gson.JsonSyntaxException;

public class VPNLookup {

    private boolean isVPN;
    private String asn, provider, type, ip;
    private long lastAnnounced;

    public VPNLookup(String ip, String asn, String provider, String type, boolean isVPN) {

        this.isVPN = isVPN;
        this.asn = asn;
        this.provider = provider;
        this.type = type;
        this.ip = ip;
        lastAnnounced = 0;

    }

    public boolean isVPN() {
        return isVPN;
    }

    public String getASN() {
        return asn;
    }

    public String getProvider() {
        return provider;
    }

    public String getType() {
        return type;
    }

    public String getIP() {
        return ip;
    }

    public void setLastAnnounced(long lastAnnounced) {

        this.lastAnnounced = lastAnnounced;

    }

    public long getLastAnnounced() {

        return lastAnnounced;

    }

    @Override
    public String toString() {

        return "asn " + asn + ", provider " + provider;

    }

    // TODO: add operator-name
    public static VPNLookup parse(String ip, JsonObject json) {

        JsonElement proxyElement = json.get("proxy");
        JsonElement asnElement = json.get("asn");
        JsonElement providerElement = json.get("provider");
        JsonElement typeElement = json.get("type");

        if (proxyElement == null) throw new JsonSyntaxException("Malformed API response, proxy is null");
        if (asnElement == null) throw new JsonSyntaxException("Malformed API response, asn is null");
        if (providerElement == null) throw new JsonSyntaxException("Malformed API response, provider is null");
        if (typeElement == null) throw new JsonSyntaxException("Malformed API response, type is null");

        return new VPNLookup(ip, asnElement.getAsString(), providerElement.getAsString(), typeElement.getAsString(), proxyElement.getAsString().equals("yes"));

    }

}
