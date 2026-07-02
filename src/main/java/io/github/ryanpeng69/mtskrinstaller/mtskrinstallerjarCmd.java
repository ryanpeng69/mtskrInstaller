package io.github.ryanpeng69.mtskrinstaller;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

import net.kyori.adventure.text.Component;

public class mtskrinstallerjarCmd implements CommandExecutor {

    private final Plugin plugin;

    public mtskrinstallerjarCmd(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage("§cYou do not have permission to execute this command.");
            return true;
        }

        if (args.length == 0) {
            sendHelpMenu(sender);
            return true;
        }

        String targetArg = args[0].toLowerCase();

        if (targetArg.equals("requirements")) {
            sender.sendMessage("Installing requirements...");
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                try {
                    Map<String, String> requiredPlugins = new HashMap<>();
                    requiredPlugins.put("Skript", "https://github.com/SkriptLang/Skript/releases/download/2.14.3/Skript-2.14.3.jar");
                    requiredPlugins.put("SkBee", "https://cdn.modrinth.com/data/a0tlbHZO/versions/43MUzWIZ/SkBee-3.20.0.jar");
                    requiredPlugins.put("skript-gui", "https://github.com/APickledWalrus/skript-gui/releases/download/1.3.2/skript-gui-1.3.2.jar");
                    requiredPlugins.put("skript-reflect", "https://github.com/SkriptLang/skript-reflect/releases/download/v2.6.3/skript-reflect-2.6.3.jar");
                    requiredPlugins.put("skript-yaml", "https://github.com/Sashie/skript-yaml/releases/download/v1.7.2/skript-yaml-1.7.2.jar");

                    File pluginsDir = new File(plugin.getDataFolder().getParentFile().getParentFile(), "plugins");
                    Map<File, String> downloadQueue = new HashMap<>();

                    for (Map.Entry<String, String> entry : requiredPlugins.entrySet()) {
                        String pluginName = entry.getKey();
                        String downloadUrl = entry.getValue();
                        String filename = downloadUrl.substring(downloadUrl.lastIndexOf('/') + 1);
                        File destFile = new File(pluginsDir, filename);

                        if (Bukkit.getPluginManager().getPlugin(pluginName) == null) {
                            downloadQueue.put(destFile, downloadUrl);
                        }
                    }

                    if (downloadQueue.isEmpty()) {
                        sender.sendMessage("§eAll requirements are already installed.");
                        return;
                    }

                    int totalFiles = downloadQueue.size();
                    int currentFileCount = 0;
                    long totalStartTime = System.currentTimeMillis();

                    for (Map.Entry<File, String> downloadItem : downloadQueue.entrySet()) {
                        currentFileCount++;
                        File destination = downloadItem.getKey();
                        String downloadUrl = downloadItem.getValue();

                        double progress = ((double) currentFileCount / totalFiles) * 100;
                        sendActionBarToPlayers(String.format("§fDownloading requirements §6%d§f/§6%d files §7(%.1f%%)", currentFileCount, totalFiles, progress));

                        long fileStartTime = System.currentTimeMillis();
                        downloadFile(downloadUrl, destination);
                        long fileDuration = System.currentTimeMillis() - fileStartTime;

                        plugin.getLogger().info("Downloaded " + destination.getName() + " in " + fileDuration + "ms.");
                    }

                    long totalDuration = System.currentTimeMillis() - totalStartTime;
                    sendActionBarToPlayers("§aDownloaded §6" + totalFiles + " files. §7(" + totalDuration + "ms)");
                    Bukkit.getConsoleSender().sendMessage("§aRequirements downloaded.");

                    if (sender instanceof Player player) {
                        player.sendMessage("§aDone installing requirements, please restart your server to apply changes.");
                        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
                    } else {
                        Bukkit.getConsoleSender().sendMessage("§aDone installing requirements, please restart your server to apply changes.");
                    }

                } catch (Exception e) {
                    sender.sendMessage("§cAn unexpected error occurred during requirements installation: " + e.getMessage());
                    playFailureSound(sender);
                }
            });
            return true;
        }

        sender.sendMessage("Installing MTskR...");

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                String langJsonRaw = makeRequest("https://api.github.com/repositories/1254744123/contents/mtskr/lang");
                String scriptsJsonRaw = makeRequest("https://api.github.com/repositories/1254744123/contents/mtskr");

                if (langJsonRaw.startsWith("§cError") || scriptsJsonRaw.startsWith("§cError")) {
                    sender.sendMessage(langJsonRaw.startsWith("§cError") ? langJsonRaw : scriptsJsonRaw);
                    playFailureSound(sender);
                    return;
                }

                Map<String, String> langMap = parseGitHubContents(langJsonRaw);
                Map<String, String> scriptMap = parseGitHubContents(scriptsJsonRaw);

                File baseDir = new File(plugin.getDataFolder().getParentFile(), "Skript/scripts/mtskr");
                Map<File, String> downloadQueue = new HashMap<>();

                for (Map.Entry<String, String> entry : scriptMap.entrySet()) {
                    File scriptFile = new File(baseDir, entry.getKey());
                    if (!scriptFile.exists() || targetArg.equals("update")) {
                        downloadQueue.put(scriptFile, entry.getValue());
                    }
                }

                if (downloadQueue.isEmpty() && targetArg.equals("download")) {
                    sender.sendMessage("§eMTskR is already installed.");
                    return;
                }

                for (Map.Entry<String, String> entry : langMap.entrySet()) {
                    String filename = entry.getKey();
                    if (filename.equals("en_us.yml") || targetArg.contains(filename.replace(".yml", ""))) {
                        File langFile = new File(baseDir, "lang/" + filename);
                        downloadQueue.put(langFile, entry.getValue());
                    }
                }

                int totalFiles = downloadQueue.size();
                int currentFileCount = 0;
                long totalStartTime = System.currentTimeMillis();

                for (Map.Entry<File, String> downloadItem : downloadQueue.entrySet()) {
                    currentFileCount++;
                    File destination = downloadItem.getKey();
                    String downloadUrl = downloadItem.getValue();

                    double progress = ((double) currentFileCount / totalFiles) * 100;
                    sendActionBarToPlayers(String.format("§fDownloading §6%d§f/§6%d files §7(%.1f%%)", currentFileCount, totalFiles, progress));

                    long fileStartTime = System.currentTimeMillis();
                    downloadFile(downloadUrl, destination);
                    long fileDuration = System.currentTimeMillis() - fileStartTime;

                    plugin.getLogger().info("Downloaded " + destination.getName() + " in " + fileDuration + "ms.");
                }

                long totalDuration = System.currentTimeMillis() - totalStartTime;
                sendActionBarToPlayers("§aDownloaded §6" + totalFiles + " files. §7(" + totalDuration + "ms)");
                Bukkit.getConsoleSender().sendMessage("[mtskrinstaller] §aMTskR downloaded.");
                plugin.getLogger().info("Loading MTskR...");

                Bukkit.getScheduler().runTask(plugin, () -> {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "sk reload mtskr/");
                    plugin.setRequireInstall(false);

                    Bukkit.getConsoleSender().sendMessage("§aDone installing, head in game and type /mtskr to get started.");
                    if (sender instanceof Player player) {
                        player.sendMessage("§aDone installing, type /mtskr to get started.");
                        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
                    }
                });

            } catch (Exception e) {
                sender.sendMessage("§cAn unexpected error occurred during installation: " + e.getMessage());
                playFailureSound(sender);
            }
        });

        return true;
    }

    private void sendHelpMenu(@NotNull CommandSender sender) {
        sender.sendMessage("§e/mtskrinstallerjar download §6Install MTskR. §2*");
        sender.sendMessage("§e/mtskrinstallerjar requirements §6Download required plugins.");
        sender.sendMessage("§e/mtskrinstallerjar <locale codes> §6Download languages and install MTskR.");
        sender.sendMessage("§e/mtskrinstallerjar update §6Download every script again.");
    }

    private String makeRequest(String urlStr) {
        try {
            URL url = URI.create(urlStr).toURL();
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "MTskR.Installer.jar");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);

            if (conn.getResponseCode() == 200) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                    return response.toString();
                }
            } else {
                return "§cError: Response Code: " + conn.getResponseCode();
            }
        } catch (Exception e) {
            return "§cError: No response code, please check your network connection.";
        }
    }

    private Map<String, String> parseGitHubContents(String jsonRaw) {
        Map<String, String> results = new HashMap<>();
        JsonElement element = JsonParser.parseString(jsonRaw);
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                JsonObject obj = array.get(i).getAsJsonObject();
                if (obj.get("type").getAsString().equals("file")) {
                    String name = obj.get("name").getAsString();
                    String downloadUrl = obj.get("download_url").getAsString();
                    results.put(name, downloadUrl);
                }
            }
        }
        return results;
    }

    private void downloadFile(String urlStr, File destination) throws Exception {
        if (!destination.getParentFile().exists()) {
            boolean ignored = destination.getParentFile().mkdirs();
        }
        URL url = URI.create(urlStr).toURL();
        try (InputStream in = url.openStream()) {
            Files.copy(in, destination.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void sendActionBarToPlayers(String message) {
        Component actionBarComponent = Component.text(message);
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendActionBar(actionBarComponent);
        }
    }

    private void playFailureSound(CommandSender sender) {
        if (sender instanceof Player p) {
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
        }
    }
}