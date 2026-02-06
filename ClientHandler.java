import java.io.*;
import java.net.*;
import java.util.*;

// Maneja la comunicación con un cliente (versión funcional con mapa de comandos)
public class ClientHandler extends Thread {
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private ClientHandler opponent; // referencia al oponente cuando esté emparejado
    private String playerName;
    private int hp = 100; // estado simple del jugador en el servidor

    private GamePlayer player; // Agregado: referencia al jugador
    private long startTime; // Agregado: tiempo de inicio de la partida

    public ClientHandler(Socket socket) throws IOException {
        this.socket = socket;
        this.in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        this.out = new PrintWriter(socket.getOutputStream(), true);
        this.startTime = System.currentTimeMillis();
    }

    // Setter para el oponente
    public void setOpponent(ClientHandler opp) {
        this.opponent = opp;
    }

    // Getter para el nombre del jugador
    public String getPlayerName() {
        return playerName;
    }

    // Enviar mensaje al cliente
    public void sendMessage(String msg) {
        out.println(msg);
    }

    // Bucle principal del hilo: lee y procesa comandos del cliente
    @Override
    public void run() {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                System.out.println("Recibido: " + line);

                if (line.startsWith("NAME:")) {
                    playerName = line.substring(5);
                    sendMessage("WELCOME " + playerName);
                } else if (line.equals("ATTACK") && opponent != null) {
                    // Atacar al oponente: sincronizamos para evitar condiciones de carrera
                    synchronized (opponent) {
                        opponent.hp -= 20; // daño fijo
                        opponent.sendMessage("DAMAGE:20");
                        // Si el oponente muere, notificar a ambos
                        if (opponent.hp <= 0) {
                            sendMessage("YOU_WIN");
                            opponent.sendMessage("YOU_LOSE");
                        }
                    }

                }else if (line.equals("HEAL")) {
                    // Curarse a uno mismo
                    int before = hp;
                    hp = Math.min(100, hp + 10); // no pasar de 100
                    int healed = hp - before;

                    if (healed > 0) {
                        sendMessage("YOU_HEALED " + healed + " (HP:" + hp + ")");
                        if (opponent != null) {
                            opponent.sendMessage(playerName + " HEALED " + healed + " (HP:" + hp + ")");
                        }
                    } else {
                        sendMessage("HEAL_FAILED (HP al máximo)");
                    }
                } else if (line.equals("STATUS")) {
                    sendMessage("HP:" + hp);
                } else {
                    sendMessage("UNKNOWN_CMD");
                }
            }
        } catch (IOException e) {
            System.out.println("Error en handler: " + e.getMessage());
        } finally {
            try { socket.close(); } catch (IOException ignored) {}
        }
    }

    // Procesa una línea de comando del cliente usando un mapa de acciones
    private void processCommand(String line) {
        // Mapa de comandos básicos (ATTACK, HEAL, STATUS)
        Map<String, Runnable> commands = Map.of(
            "ATTACK", () -> Optional.ofNullable(opponent)
                                    .filter(o -> player != null && o.player != null)
                                    .ifPresent(this::doAttack),
            "HEAL",   () -> Optional.ofNullable(player).ifPresent(this::doHeal),
            "STATUS", () -> Optional.ofNullable(player).ifPresent(p ->
                        sendMessage("HP:" + p.getHp() + "/" + p.getMaxHp() +
                                    " | DAÑO:" + p.getDamage() +
                                    " | PERSONAJE:" + p.getCharacter()))
        );

        // Comandos con prefijo NAME: y CHARACTER: (se manejan primero)
        if (line.startsWith("NAME:")) {
            playerName = line.substring(5).trim();
            sendMessage("WELCOME " + playerName);
        } else if (line.startsWith("CHARACTER:")) {
            String character = line.substring(10).trim();
            player = new GamePlayer(playerName, character);
            sendMessage("CHARACTER_SELECTED " + character +
                " (HP:" + player.getMaxHp() + ", DAÑO:" + player.getDamage() + ")");
        } else {
            // Para los comandos exactos, buscar en el mapa y ejecutar o devolver UNKNOWN_CMD
            commands.entrySet().stream()
                .filter(e -> line.equalsIgnoreCase(e.getKey()))
                .findFirst()
                .map(Map.Entry::getValue)
                .ifPresentOrElse(Runnable::run, () -> sendMessage("UNKNOWN_CMD"));
        }
    }

    // Lógica del ataque: infligir daño, notificar y comprobar muerte
    private void doAttack(ClientHandler opp) {
        synchronized (opp) {
            opp.player.takeDamage(player.getDamage());

            // Log en servidor
            System.out.println("[SERVER] " + player.getName() + " (" + player.getCharacter() + ") atacó a "
                + opp.player.getName() + " (" + opp.player.getCharacter() + ") "
                + " | Daño: " + player.getDamage()
                + " | HP Oponente: " + opp.player.getHp());

            // Mensajes a clientes
            sendMessage("Has atacado a " + opp.player.getName() + " con " + player.getDamage() +
                " de daño. (HP oponente: " + opp.player.getHp() + ")");
            opp.sendMessage(player.getName() + " te atacó con " + player.getDamage() +
                " de daño. (Tu HP: " + opp.player.getHp() + ")");

            // Si el oponente murió, terminar match
            if (!opp.player.isAlive()) {
                endMatch(opp);
            }

            // Efecto del mago: daño por quemadura tras 7 segundos (se lanza un hilo aparte)
            if (player.getCharacter().equalsIgnoreCase("mago")) {
                new Thread(() -> {
                    try {
                        Thread.sleep(7000);
                        if (opp.player.isAlive()) {
                            opp.player.takeDamage(4);
                            opp.sendMessage("🔥 Te afectó la quemadura (-4 HP)");
                            sendMessage("🔥 Tu hechizo quemó a " + opp.player.getName() + " (-4 HP)");

                            if (!opp.player.isAlive()) {
                                sendMessage("🏆 GANASTE contra " + opp.player.getName());
                                opp.sendMessage("💀 PERDISTE contra " + player.getName());
                                GameServer.addMatchResult(new MatchResults(player.getName(), player.getDamage(),
                                    (int) ((System.currentTimeMillis() - startTime) / 1000)));
                            }
                        }
                    } catch (InterruptedException ignored) {}
                }).start();
            }

            // Efecto del vampiro: sanar una pequeña cantidad al atacar
            if (player.getCharacter().equalsIgnoreCase("vampiro")) {
                int before = player.getHp();
                player.heal(5);
                int healed = player.getHp() - before;
                if (healed > 0) {
                    sendMessage("🧛 Recuperaste +" + healed + " HP (HP actual: " + player.getHp() + ")");
                    System.out.println("[SERVER] " + player.getName() + " se curó +" + healed + " HP (HP actual: " + player.getHp() + ")");
                }
            }
        }
    }

    // Lógica de curación (HEAL), con restricción para vampiro
    private void doHeal(GamePlayer p) {
        if (p.getCharacter().equalsIgnoreCase("vampiro")) {
            sendMessage("HEAL_PROHIBIDO: El vampiro no puede usar HEAL.");
            return;
        }
        int before = p.getHp();
        p.heal(10);
        int healed = p.getHp() - before;
        if (healed > 0) {
            sendMessage("YOU_HEALED " + healed + " (HP:" + p.getHp() + ")");
            Optional.ofNullable(opponent)
                .map(o -> o.player)
                .ifPresent(op -> opponent.sendMessage(p.getName() + " HEALED " + healed + " (HP:" + p.getHp() + ")"));
        } else {
            sendMessage("HEAL_FAILED (HP al máximo)");
        }
    }

    // Finaliza la partida: notifica y registra resultado
    private void endMatch(ClientHandler opp) {
        sendMessage("🏆 GANASTE contra " + opp.player.getName());
        opp.sendMessage("💀 PERDISTE contra " + player.getName());
        int duration = (int) ((System.currentTimeMillis() - startTime) / 1000);
        GameServer.addMatchResult(new MatchResults(player.getName(), player.getDamage(), duration));
    }
}
