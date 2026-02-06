import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.*;

// Servidor simple que empareja a dos jugadores por batalla  
public class GameServer {
    // Lista concurrente para jugadores esperando
    private static final List<ClientHandler> waiting = new CopyOnWriteArrayList<>();
    // Resultados acumulados (lista concurrente)
    private static final List<MatchResults> resultados = new CopyOnWriteArrayList<>();

    public static void main(String[] args) {
        int port = 5000;
        // try-with-resources para cerrar el ServerSocket si ocurre una excepción
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Servidor iniciado en puerto " + port);

            // Bucle principal: aceptar nuevas conexiones indefinidamente
            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("Nuevo cliente conectado: " + clientSocket.getRemoteSocketAddress());

                // Crear y arrancar un handler por cada cliente
                ClientHandler handler = new ClientHandler(clientSocket);
                handler.start();

                // Intentar emparejar al handler recién creado
                emparejar(handler);
            }
        } catch (IOException e) {
            System.err.println("Error en servidor: " + e.getMessage());
        }
    }

    // Empareja dos jugadores si hay al menos dos en la lista 'waiting'
    private static void emparejar(ClientHandler handler) {
        waiting.add(handler);

        if (waiting.size() >= 2) {
            // Tomar los dos primeros y formar el par
            List<ClientHandler> par = waiting.stream()
                                             .limit(2)
                                             .collect(Collectors.toList());

            // Remover esos dos de la lista de espera
            waiting.removeAll(par);

            ClientHandler a = par.get(0);
            ClientHandler b = par.get(1);

            // Asignar oponentes mutuamente
            a.setOpponent(b);
            b.setOpponent(a);

            // Notificar el inicio del match. Si no hay nombre, se muestra "Jugador"
            a.sendMessage("MATCH_START contra " + Optional.ofNullable(b.getPlayerName()).orElse("Jugador"));
            b.sendMessage("MATCH_START contra " + Optional.ofNullable(a.getPlayerName()).orElse("Jugador"));
        }
    }

    // Registrar resultado de una partida (synchronized para serializar accesos)
    public static synchronized void addMatchResult(MatchResults result) {
        resultados.add(result);
        System.out.println(result);

        StatsProcessor stats = new StatsProcessor(resultados);

        // Mostrar estadísticas en consola
        Stream.of(
            "📊 Ranking actual: " + stats.getRanking(),
            "📊 Promedio daño: " + stats.getPromedioDaño(),
            "📊 Promedio duración: " + stats.getPromedioDuracion() + "s"
        ).forEach(System.out::println);
    }
}

