# LobbyHub
All-in-one lobby plugin (DeluxeHub-style). Spigot/Paper, built against API 1.20.1, uses only version-safe calls so it targets 1.20 -> 26.x.

## Build
    mvn clean package        # needs JDK 17+
Jar: target/LobbyHub.jar -> drop in /plugins (server Java 21+ on newer versions). PlaceholderAPI optional.

## Commands
/lobbyhub reload, /lobby (hub, spawn), /setlobby, /gamemode (gm), /fly, /vanish, /lockchat, /clearchat,
/hologram (holo) create|delete|addline|setline|removeline|movehere|list, /menu <id>

## Permissions
lobbyhub.* (all). Key ones: build, items.bypass, chat.bypass, swear.bypass, command.bypass,
gamemode(.others), fly(.others), vanish(.see), lockchat, clearchat, setlobby, hologram, wdl.bypass

## Menus
Every .yml in plugins/LobbyHub/menus/ is a menu (id = filename). Open with /menu <id> or action [MENU] <id>.
