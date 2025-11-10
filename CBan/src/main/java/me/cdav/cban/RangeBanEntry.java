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

import java.util.ArrayList;
import java.util.List;
import org.apache.commons.net.util.SubnetUtils;

public class RangeBanEntry {

    private String name;
    private String reason;
    private ArrayList<SubnetUtils> ranges;
    private ArrayList<String> asnList;

    public RangeBanEntry(String name, String reason, List<String> ranges, List<String> asnList) {

        this. name = name;
        this.reason = reason;
        this.asnList = new ArrayList<String>(asnList);
        this.ranges = new ArrayList<>(ranges.size());

        for (String subnet : ranges) {

            SubnetUtils s = new SubnetUtils(subnet);

            //necessary for CIDR/32 to match
            s.setInclusiveHostCount(true);

            this.ranges.add(s);

        }

    }

    public String getName() {
        return name;
    }

    public String getReason() {
        return reason;
    }

    public boolean isCIDRBanned(String ip) {

        boolean isBanned = false;

        for (int k = 0; k < ranges.size(); k++) {

            if (ranges.get(k).getInfo().isInRange(ip)) {

                isBanned = true;
                break;

            }

        }

        return isBanned;

    }

    public ArrayList<String> getAsnList() {
        return asnList;
    }

    public int count() {

        return ranges.size();

    }

}
