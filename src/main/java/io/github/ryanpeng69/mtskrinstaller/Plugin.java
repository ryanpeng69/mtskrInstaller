package io.github.ryanpeng69.mtskrinstaller;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.Objects;

import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.Component;

public final class Plugin extends JavaPlugin implements Listener {

    private boolean requireInstall = false;

    @Override
    public void onEnable() {
        checkInstallationRequirements();

        Objects.requireNonNull(this.getCommand("mtskrinstallerjar")).setExecutor(new mtskrinstallerjarCmd(this));
        Objects.requireNonNull(this.getCommand("mtskrinstallerjar")).setTabCompleter(new mtskrinstallerjarCmdTab());

        getServer().getPluginManager().registerEvents(this, this);
    }

    public void checkInstallationRequirements() {
        File skriptDir = new File(getDataFolder().getParentFile(), "Skript/scripts/mtskr");
        String[] requiredScripts = {"mtskr.main.sk", "mtskr.functions.sk", "mtskr.items.sk"};

        boolean missingAny = false;
        for (String script : requiredScripts) {
            if (!new File(skriptDir, script).exists()) {
                missingAny = true;
                break;
            }
        }

        if (missingAny) {
            this.requireInstall = true;
            getLogger().info("[MTskR Installer] Type /mtskrinstallerjar to install MTskR");
        } else {
            this.requireInstall = false;
        }
    }

    public void setRequireInstall(boolean requireInstall) {
        this.requireInstall = requireInstall;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (player.isOp() && requireInstall) {
            MiniMessage mm = MiniMessage.miniMessage();
            Component parsed = mm.deserialize("<click:run_command:/mtskrinstallerjar>[MTskR Installer Jar] <white>Type <gold>/mtskrinstallerjar</gold> to install MTskR</white>");
            player.sendMessage(parsed);
        }
    }
}