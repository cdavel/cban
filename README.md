# Velocity Ban plugin.

A simple Velocity plugin which handles ASN/CIDR/Wildcard/IP/username bans.
It contains some barebones anti-bot heuristics, multi-threading and a few other goodies. This was done as a passion project for a server I used to run.
I might continue this at some point, expect no support.

## Dependencies

- Velocity 3.4.0 >=
- JPremium API 1.27.0-BETA (Public release is missing API methods for fetching Alt accounts.) >=

## TODO
- Further LuckPerms integration 
- Heuristic checks
- IPTables integration for rate-limiting during attacks.

### Javadocs for the current dependencies
- Velocity API: https://jd.papermc.io/velocity/3.4.0/index.html
- JPremiumn API: https://jakubson.github.io/JPremiumCleared/index.html

###### Special Thanks to
- theconezone - For providing his old Bukkit-based Ban plugin, which
I based my plugin on.
- Jakubson - For implementing API changes to suit my demands.