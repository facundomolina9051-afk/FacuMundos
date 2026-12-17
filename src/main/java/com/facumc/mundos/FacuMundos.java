package com.facumc.mundos;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

public class FacuMundos extends JavaPlugin implements CommandExecutor, Listener {

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        registrarComando("jtmundo");
        registrarComando("jt");
        registrarComando("separar");
        registrarComando("facumundos");

        for (Player p : Bukkit.getOnlinePlayers()) {
            actualizarTablist(p);
        }
        getLogger().info("FacuMundos activado correctamente!");
    }

    private void registrarComando(String nombre) {
        PluginCommand cmd = getCommand(nombre);
        if (cmd != null) {
            cmd.setExecutor(this);
        }
    }

    public String obtenerGrupoMundo(String nombreMundo) {
        String mundo = nombreMundo.toLowerCase();
        String destino = getConfig().getString("mundos-juntos." + mundo);
        return (destino != null && !destino.isEmpty()) ? destino.toLowerCase() : mundo;
    }

    public boolean mismoGrupo(Player p1, Player p2) {
        String g1 = obtenerGrupoMundo(p1.getWorld().getName());
        String g2 = obtenerGrupoMundo(p2.getWorld().getName());
        return g1.equals(g2);
    }

    public void actualizarTablist(Player objetivo) {
        for (Player otro : Bukkit.getOnlinePlayers()) {
            if (objetivo.equals(otro)) continue;

            if (mismoGrupo(objetivo, otro)) {
                objetivo.showPlayer(this, otro);
                otro.showPlayer(this, objetivo);
            } else {
                objetivo.hidePlayer(this, otro);
                otro.hidePlayer(this, objetivo);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void alChatear(AsyncChatEvent event) {
        Player emisor = event.getPlayer();
        event.viewers().removeIf(audience -> {
            if (audience instanceof Player receptor) {
                return !mismoGrupo(emisor, receptor);
            }
            return false;
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void alMorir(PlayerDeathEvent event) {
        Player victima = event.getEntity();
        Component msgMuerte = event.deathMessage();
        event.deathMessage(null);

        if (msgMuerte != null) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (mismoGrupo(victima, online)) {
                    online.sendMessage(msgMuerte);
                }
            }
        }
    }

    @EventHandler
    public void alEntrar(PlayerJoinEvent event) {
        Player jugador = event.getPlayer();
        Component msgOriginal = event.joinMessage();
        event.joinMessage(null);

        Bukkit.getScheduler().runTaskLater(this, () -> {
            actualizarTablist(jugador);
            if (msgOriginal != null) {
                for (Player online : Bukkit.getOnlinePlayers()) {
                    if (mismoGrupo(jugador, online)) {
                        online.sendMessage(msgOriginal);
                    }
                }
            }
        }, 2L);
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent event) {
        Player jugador = event.getPlayer();
        Component msgOriginal = event.quitMessage();
        event.quitMessage(null);

        if (msgOriginal != null) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (!online.equals(jugador) && mismoGrupo(jugador, online)) {
                    online.sendMessage(msgOriginal);
                }
            }
        }
    }

    @EventHandler
    public void alCambiarMundo(PlayerChangedWorldEvent event) {
        Player jugador = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(this, () -> actualizarTablist(jugador), 2L);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("facumundos.admin")) {
            sender.sendMessage(Component.text("No tienes permiso para usar este comando.", NamedTextColor.RED));
            return true;
        }

        String cmd = command.getName().toLowerCase();

        if (cmd.equals("facumundos")) {
            if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    actualizarTablist(p);
                }
                sender.sendMessage(Component.text("Configuracion de FacuMundos recargada y tablist actualizada!", NamedTextColor.GREEN));
                return true;
            }
            sender.sendMessage(Component.text("Uso: /facumundos reload", NamedTextColor.RED));
            return true;
        }

        if (cmd.equals("jtmundo") || cmd.equals("jt")) {
            if (args.length != 2) {
                sender.sendMessage(Component.text("Uso correcto: /" + label + " mundo_origen mundo_destino", NamedTextColor.RED));
                return true;
            }
            String origen = args[0].toLowerCase();
            String destino = obtenerGrupoMundo(args[1].toLowerCase());

            if (origen.equals(destino)) {
                sender.sendMessage(Component.text("No puedes juntar un mundo consigo mismo.", NamedTextColor.RED));
                return true;
            }

            getConfig().set("mundos-juntos." + origen, destino);
            saveConfig();

            for (Player p : Bukkit.getOnlinePlayers()) {
                actualizarTablist(p);
            }

            sender.sendMessage(Component.text("Los mundos han sido juntados con exito", NamedTextColor.GREEN));
            return true;
        }

        if (cmd.equals("separar")) {
            if (args.length != 1) {
                sender.sendMessage(Component.text("Uso correcto: /separar mundo", NamedTextColor.RED));
                return true;
            }
            String mundo = args[0].toLowerCase();
            if (!getConfig().contains("mundos-juntos." + mundo)) {
                sender.sendMessage(Component.text("Ese mundo no estaba juntado con ningun otro.", NamedTextColor.RED));
                return true;
            }

            getConfig().set("mundos-juntos." + mundo, null);
            saveConfig();

            for (Player p : Bukkit.getOnlinePlayers()) {
                actualizarTablist(p);
            }

            sender.sendMessage(Component.text("El mundo '" + mundo + "' ahora vuelve a tener su propio chat y tablist separados.", NamedTextColor.GREEN));
            return true;
        }

        return false;
    }
}
