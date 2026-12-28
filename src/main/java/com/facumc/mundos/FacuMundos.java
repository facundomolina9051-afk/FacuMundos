package com.facumc.mundos;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class FacuMundos extends JavaPlugin implements CommandExecutor, Listener {

    private File archivoDatos;
    private FileConfiguration configDatos;

    private final List<String> comandosBloqueados = Arrays.asList(
            "msg", "tell", "w", "whisper", "emsg", "etell", "ewhisper",
            "tp", "teleport", "etp", "eteleport", "tpa", "etpa", "tpahere", "etpahere"
    );

    @Override
    public void onEnable() {
        saveDefaultConfig();
        cargarArchivoDatos();
        getServer().getPluginManager().registerEvents(this, this);
        registrarComando("jtmundo");
        registrarComando("separar");
        registrarComando("facumundos");

        actualizarTodaLaTablist();
        getLogger().info("FacuMundos activado correctamente!");
    }

    private void cargarArchivoDatos() {
        archivoDatos = new File(getDataFolder(), "datos.yml");
        if (!archivoDatos.exists()) {
            try {
                archivoDatos.getParentFile().mkdirs();
                archivoDatos.createNewFile();
            } catch (IOException e) {
                getLogger().severe("No se pudo crear datos.yml: " + e.getMessage());
            }
        }
        configDatos = YamlConfiguration.loadConfiguration(archivoDatos);
    }

    private void guardarArchivoDatos() {
        try {
            configDatos.save(archivoDatos);
        } catch (IOException e) {
            getLogger().severe("No se pudo guardar datos.yml: " + e.getMessage());
        }
    }

    private boolean esPrimeraVezEnModalidad(Player jugador, String grupoMundo) {
        String ruta = "jugadores." + jugador.getUniqueId();
        List<String> visitados = configDatos.getStringList(ruta);
        if (!visitados.contains(grupoMundo)) {
            visitados.add(grupoMundo);
            configDatos.set(ruta, visitados);
            guardarArchivoDatos();
            return true;
        }
        return false;
    }

    private void registrarComando(String nombre) {
        PluginCommand cmd = getCommand(nombre);
        if (cmd != null) {
            cmd.setExecutor(this);
        }
    }

    public String obtenerGrupoMundo(String nombreMundo) {
        String actual = nombreMundo.toLowerCase();
        Set<String> visitados = new HashSet<>();

        while (getConfig().contains("mundos-juntos." + actual)) {
            if (!visitados.add(actual)) {
                break;
            }
            String siguiente = getConfig().getString("mundos-juntos." + actual);
            if (siguiente == null || siguiente.isEmpty()) {
                break;
            }
            actual = siguiente.toLowerCase();
        }
        return actual;
    }

    public String obtenerNombreBonito(String nombreMundo) {
        String bonito = getConfig().getString("nombres-mundos." + nombreMundo.toLowerCase());
        return (bonito != null && !bonito.isEmpty()) ? bonito : nombreMundo;
    }

    public boolean mismoGrupo(Player p1, Player p2) {
        String g1 = obtenerGrupoMundo(p1.getWorld().getName());
        String g2 = obtenerGrupoMundo(p2.getWorld().getName());
        return g1.equals(g2);
    }

    public void actualizarTodaLaTablist() {
        for (Player p1 : Bukkit.getOnlinePlayers()) {
            for (Player p2 : Bukkit.getOnlinePlayers()) {
                if (p1.equals(p2)) continue;

                if (mismoGrupo(p1, p2)) {
                    p1.showPlayer(this, p2);
                } else {
                    p1.hidePlayer(this, p2);
                }
            }
        }
    }

    private Component formatearMensaje(String rutaConfig, String defecto, Player jugador) {
        String raw = getConfig().getString(rutaConfig, defecto);
        String nombreMundoBonito = obtenerNombreBonito(jugador.getWorld().getName());
        raw = raw.replace("%player%", jugador.getName())
                 .replace("%world%", nombreMundoBonito);
        return LegacyComponentSerializer.legacyAmpersand().deserialize(raw);
    }

    private void enviarAlGrupo(Player origen, Component mensaje) {
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (mismoGrupo(origen, online)) {
                online.sendMessage(mensaje);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void alEjecutarComando(PlayerCommandPreprocessEvent event) {
        Player emisor = event.getPlayer();
        if (emisor.hasPermission("facumundos.bypass")) {
            return;
        }

        String mensaje = event.getMessage().trim();
        if (!mensaje.startsWith("/")) return;

        String[] partes = mensaje.substring(1).split("\\s+");
        if (partes.length < 2) return;

        String comandoBase = partes[0].toLowerCase();
        if (comandoBase.contains(":")) {
            comandoBase = comandoBase.substring(comandoBase.indexOf(":") + 1);
        }

        if (!comandosBloqueados.contains(comandoBase)) {
            return;
        }

        for (int i = 1; i < partes.length; i++) {
            Player objetivo = Bukkit.getPlayerExact(partes[i]);
            if (objetivo != null && !objetivo.equals(emisor)) {
                if (!mismoGrupo(emisor, objetivo)) {
                    event.setCancelled(true);
                    Component msgError = formatearMensaje(
                            "mensajes.jugador-otro-mundo",
                            "&cEse jugador no se encuentra en tu misma modalidad o mundo.",
                            objetivo
                    );
                    emisor.sendMessage(msgError);
                    return;
                }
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
            enviarAlGrupo(victima, msgMuerte);
        }
    }

    @EventHandler
    public void alEntrar(PlayerJoinEvent event) {
        Player jugador = event.getPlayer();
        event.joinMessage(null);

        boolean primeraVezServidor = !jugador.hasPlayedBefore();
        String grupoActual = obtenerGrupoMundo(jugador.getWorld().getName());
        boolean primeraVezModalidad = esPrimeraVezEnModalidad(jugador, grupoActual);

        Bukkit.getScheduler().runTaskLater(this, () -> {
            actualizarTodaLaTablist();

            if (primeraVezServidor) {
                Component msgNuevoServer = formatearMensaje(
                        "mensajes.primera-vez-servidor",
                        "&e&l¡BIENVENIDO! &a%player% &7entró al servidor por primera vez",
                        jugador
                );
                enviarAlGrupo(jugador, msgNuevoServer);
            } else if (primeraVezModalidad) {
                Component msgNuevaModalidad = formatearMensaje(
                        "mensajes.primera-vez-modalidad",
                        "&b&l¡NUEVO! &e%player% &7entró por primera vez a &b%world%",
                        jugador
                );
                enviarAlGrupo(jugador, msgNuevaModalidad);
            } else {
                Component msgNormal = formatearMensaje(
                        "mensajes.entrar",
                        "&8[&a+&8] &e%player% &7ha entrado al servidor",
                        jugador
                );
                enviarAlGrupo(jugador, msgNormal);
            }
        }, 10L);
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent event) {
        Player jugador = event.getPlayer();
        event.quitMessage(null);

        Component msgLindo = formatearMensaje(
                "mensajes.salir",
                "&8[&c-&8] &e%player% &7ha salido del servidor",
                jugador
        );

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.equals(jugador) && mismoGrupo(jugador, online)) {
                online.sendMessage(msgLindo);
            }
        }
    }

    @EventHandler
    public void alCambiarMundo(PlayerChangedWorldEvent event) {
        Player jugador = event.getPlayer();
        String grupoAnterior = obtenerGrupoMundo(event.getFrom().getName());
        String grupoNuevo = obtenerGrupoMundo(jugador.getWorld().getName());

        Bukkit.getScheduler().runTaskLater(this, () -> {
            actualizarTodaLaTablist();

            if (!grupoAnterior.equals(grupoNuevo)) {
                if (esPrimeraVezEnModalidad(jugador, grupoNuevo)) {
                    Component msgNuevaModalidad = formatearMensaje(
                            "mensajes.primera-vez-modalidad",
                            "&b&l¡NUEVO! &e%player% &7entró por primera vez a &b%world%",
                            jugador
                    );
                    enviarAlGrupo(jugador, msgNuevaModalidad);
                }
            }
        }, 10L);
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
                cargarArchivoDatos();
                actualizarTodaLaTablist();
                sender.sendMessage(Component.text("Configuracion de FacuMundos recargada y tablist actualizada!", NamedTextColor.GREEN));
                return true;
            }
            sender.sendMessage(Component.text("Uso: /facumundos reload", NamedTextColor.RED));
            return true;
        }

        if (cmd.equals("jtmundo")) {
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
            actualizarTodaLaTablist();

            sender.sendMessage(Component.text("Los mundos '" + origen + "' y '" + destino + "' han sido juntados con exito.", NamedTextColor.GREEN));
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
            actualizarTodaLaTablist();

            sender.sendMessage(Component.text("El mundo '" + mundo + "' ahora vuelve a tener su propio chat y tablist separados.", NamedTextColor.GREEN));
            return true;
        }

        return false;
    }
}
